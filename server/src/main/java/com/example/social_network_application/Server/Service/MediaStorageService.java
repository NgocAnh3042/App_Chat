package com.example.social_network_application.Server.Service;

import com.example.social_network_application.Server.Rmi.RmiServerConfig;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Lưu trữ và đọc ảnh phía Server trong thư mục uploads/.
 * Sinh tên ngẫu nhiên UUID, kiểm tra đuôi tệp, magic bytes và chống path traversal.
 */
public class MediaStorageService {

    public record StrayUploadWarning(Path directory, long mediaFileCount) {}

    public static class MediaValidationException extends IOException {
        private final String code;

        public MediaValidationException(String code, String message) {
            super(message);
            this.code = code;
        }

        public String getCode() {
            return code;
        }
    }

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("png", "jpg", "jpeg", "gif");
    private static final Pattern MEDIA_ID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.(png|jpg|jpeg|gif)$"
    );

    private final Path uploadDir;

    public MediaStorageService() {
        this(resolveConfiguredUploadDir());
    }

    public MediaStorageService(Path uploadDir) {
        this.uploadDir = uploadDir.toAbsolutePath().normalize();
    }

    public static Path resolveConfiguredUploadDir() {
        return resolveConfiguredUploadDir(
                System.getProperty("wavetalk.uploads.dir"),
                System.getProperty(RmiServerConfig.SERVER_CONFIG_PROPERTY),
                RmiServerConfig.getCurrentWorkingDirectory(),
                RmiServerConfig.resolveCodeLocation()
        );
    }

    public static Path resolveConfiguredUploadDir(
            String sysUploadsDir,
            String sysServerConfigPath,
            Path cwd,
            Path codeLocation) {
        Path cwdNorm = (cwd != null ? cwd : RmiServerConfig.getCurrentWorkingDirectory()).toAbsolutePath().normalize();

        if (sysUploadsDir != null && !sysUploadsDir.trim().isEmpty()) {
            Path p = Path.of(sysUploadsDir.trim());
            if (!p.isAbsolute()) {
                p = cwdNorm.resolve(p);
            }
            return p.toAbsolutePath().normalize();
        }

        Path configFile = RmiServerConfig.resolveServerConfigFile(sysServerConfigPath, cwdNorm, codeLocation);
        if (configFile != null) {
            Properties props = RmiServerConfig.loadProperties(configFile);
            String propDir = props.getProperty("uploads.dir");
            Path configDir = configFile.getParent();
            if (propDir != null && !propDir.trim().isEmpty()) {
                Path configured = Path.of(propDir.trim());
                if (configured.isAbsolute()) {
                    return configured.normalize();
                }
                return (configDir != null ? configDir : cwdNorm).resolve(configured).toAbsolutePath().normalize();
            }
            return (configDir != null ? configDir : cwdNorm).resolve("uploads").toAbsolutePath().normalize();
        }

        Path projectRoot = RmiServerConfig.resolveProjectRoot(cwdNorm, codeLocation);
        return projectRoot.resolve("uploads").toAbsolutePath().normalize();
    }

    public static List<StrayUploadWarning> findStrayUploadDirs(Path selectedUploadDir, Path cwd) {
        List<StrayUploadWarning> warnings = new ArrayList<>();
        if (selectedUploadDir == null) {
            return warnings;
        }
        Path selectedNorm = selectedUploadDir.toAbsolutePath().normalize();
        Path cwdNorm = (cwd != null ? cwd : RmiServerConfig.getCurrentWorkingDirectory()).toAbsolutePath().normalize();

        Set<Path> candidates = new LinkedHashSet<>();
        candidates.add(cwdNorm.resolve("uploads").toAbsolutePath().normalize());
        Path parent = cwdNorm.getParent();
        if (parent != null) {
            candidates.add(parent.resolve("uploads").toAbsolutePath().normalize());
        }

        for (Path candidate : candidates) {
            if (isSameDirectory(selectedNorm, candidate) || !Files.isDirectory(candidate)) {
                continue;
            }
            try (Stream<Path> files = Files.list(candidate)) {
                long count = files
                        .filter(Files::isRegularFile)
                        .filter(p -> p.getFileName() != null && isValidMediaId(p.getFileName().toString()))
                        .count();
                if (count > 0) {
                    warnings.add(new StrayUploadWarning(candidate, count));
                }
            } catch (IOException ignored) {
            }
        }
        return warnings;
    }

    private static boolean isSameDirectory(Path a, Path b) {
        if (a.equals(b)) {
            return true;
        }
        try {
            if (Files.exists(a) && Files.exists(b)) {
                return Files.isSameFile(a, b);
            }
        } catch (IOException ignored) {
        }
        return false;
    }

    public Path getUploadDir() {
        return uploadDir;
    }

    public static boolean isValidMediaId(String mediaId) {
        return mediaId != null && MEDIA_ID_PATTERN.matcher(mediaId).matches();
    }

    public static String extractAllowedExtension(String originalFileName) {
        if (originalFileName == null) {
            return null;
        }
        String sanitized = originalFileName.trim();
        int slash = Math.max(sanitized.lastIndexOf('/'), sanitized.lastIndexOf('\\'));
        if (slash >= 0) {
            sanitized = sanitized.substring(slash + 1);
        }
        int dot = sanitized.lastIndexOf('.');
        if (dot <= 0 || dot == sanitized.length() - 1) {
            return null;
        }
        String ext = sanitized.substring(dot + 1).toLowerCase(Locale.ROOT);
        return ALLOWED_EXTENSIONS.contains(ext) ? ext : null;
    }

    public static boolean matchesMagicBytes(String ext, byte[] data) {
        if (ext == null || data == null) {
            return false;
        }
        return switch (ext) {
            case "png" -> data.length >= 8
                    && (data[0] & 0xFF) == 0x89
                    && data[1] == 0x50
                    && data[2] == 0x4E
                    && data[3] == 0x47
                    && data[4] == 0x0D
                    && data[5] == 0x0A
                    && data[6] == 0x1A
                    && data[7] == 0x0A;
            case "jpg", "jpeg" -> data.length >= 3
                    && (data[0] & 0xFF) == 0xFF
                    && (data[1] & 0xFF) == 0xD8
                    && (data[2] & 0xFF) == 0xFF;
            case "gif" -> {
                if (data.length < 6) yield false;
                String header = new String(data, 0, 6, StandardCharsets.US_ASCII);
                yield "GIF87a".equals(header) || "GIF89a".equals(header);
            }
            default -> false;
        };
    }

    public String saveImage(String originalFileName, byte[] data) throws IOException {
        if (data == null || data.length == 0) {
            throw new MediaValidationException(Protocol.MEDIA_INVALID_TYPE, "Tệp ảnh không hợp lệ.");
        }
        if (data.length > Constants.MAX_MEDIA_IMAGE_SIZE) {
            throw new MediaValidationException(Protocol.MEDIA_TOO_LARGE, "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.");
        }
        String ext = extractAllowedExtension(originalFileName);
        if (ext == null) {
            throw new MediaValidationException(
                    Protocol.MEDIA_INVALID_TYPE,
                    "Định dạng ảnh không hợp lệ (chỉ hỗ trợ PNG, JPG, JPEG, GIF)."
            );
        }
        if (!matchesMagicBytes(ext, data)) {
            throw new MediaValidationException(
                    Protocol.MEDIA_INVALID_TYPE,
                    "Nội dung tệp không khớp định dạng ảnh hợp lệ."
            );
        }

        Files.createDirectories(uploadDir);
        String mediaId = UUID.randomUUID() + "." + ext;
        Path target = uploadDir.resolve(mediaId).normalize();
        if (!target.startsWith(uploadDir)) {
            throw new MediaValidationException(Protocol.MEDIA_INVALID_NAME, "Đường dẫn lưu tệp không hợp lệ.");
        }
        Files.write(target, data);
        return mediaId;
    }

    public byte[] loadImage(String mediaId) throws IOException {
        if (!isValidMediaId(mediaId)) {
            throw new MediaValidationException(Protocol.MEDIA_INVALID_NAME, "Tên tệp ảnh không hợp lệ.");
        }
        Path target = uploadDir.resolve(mediaId).normalize();
        if (!target.startsWith(uploadDir)) {
            throw new MediaValidationException(Protocol.MEDIA_INVALID_NAME, "Tên tệp ảnh không hợp lệ.");
        }
        if (!Files.isRegularFile(target)) {
            return null;
        }
        if (Files.size(target) > Constants.MAX_MEDIA_IMAGE_SIZE) {
            throw new MediaValidationException(Protocol.MEDIA_TOO_LARGE, "Ảnh vượt quá giới hạn kích thước.");
        }
        return Files.readAllBytes(target);
    }

    public void deleteQuietly(String mediaId) {
        if (!isValidMediaId(mediaId)) {
            return;
        }
        try {
            Path target = uploadDir.resolve(mediaId).normalize();
            if (target.startsWith(uploadDir)) {
                Files.deleteIfExists(target);
            }
        } catch (IOException ignored) {
        }
    }
}
