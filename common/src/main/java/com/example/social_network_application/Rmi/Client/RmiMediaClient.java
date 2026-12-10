package com.example.social_network_application.Rmi.Client;

import com.example.social_network_application.Client.Config.ServerConfig;
import com.example.social_network_application.Rmi.Api.MediaService;
import com.example.social_network_application.Rmi.Dto.MediaDownloadResponseDto;
import com.example.social_network_application.Rmi.Dto.MediaUploadResponseDto;
import com.example.social_network_application.Rmi.Security.TimeoutRMIClientSocketFactory;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * Client tải lên và tải xuống ảnh từ Server qua Java RMI.
 */
public class RmiMediaClient {

    public static final String CONNECTION_ERROR_MESSAGE =
            "Không thể kết nối tới server! Hãy chắc chắn Server đang chạy.";

    public record UploadResult(boolean ok, boolean connectionError, String code, String message, String mediaId) {}

    public record DownloadResult(boolean ok, boolean connectionError, String code, String message, byte[] data) {}

    private final String explicitHost;
    private final Integer explicitPort;

    public RmiMediaClient() {
        this.explicitHost = null;
        this.explicitPort = null;
    }

    public RmiMediaClient(String host, int rmiPort) {
        this.explicitHost = host;
        this.explicitPort = rmiPort;
    }

    private String resolveHost() {
        return explicitHost != null ? explicitHost : ServerConfig.getHost();
    }

    private int resolvePort() {
        return explicitPort != null ? explicitPort : ServerConfig.getRmiPort();
    }

    private MediaService lookupService(String host, int port) throws Exception {
        TimeoutRMIClientSocketFactory csf = new TimeoutRMIClientSocketFactory(
                Constants.RMI_CONNECT_TIMEOUT_MS, Constants.RMI_READ_TIMEOUT_MS
        );
        Registry registry = LocateRegistry.getRegistry(host, port, csf);
        return (MediaService) registry.lookup(Constants.RMI_MEDIA_SERVICE);
    }

    public UploadResult uploadImage(String sessionToken, File file) {
        if (file == null || !file.isFile()) {
            return new UploadResult(false, false, Protocol.MEDIA_INVALID_TYPE, "Không tìm thấy tệp ảnh hợp lệ.", "");
        }
        if (file.length() > Constants.MAX_MEDIA_IMAGE_SIZE) {
            return new UploadResult(false, false, Protocol.MEDIA_TOO_LARGE,
                    "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.", "");
        }
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            return uploadImageBytes(sessionToken, file.getName(), bytes);
        } catch (IOException e) {
            return new UploadResult(false, false, Protocol.MEDIA_ERROR, "Không thể đọc tệp ảnh.", "");
        }
    }

    public UploadResult uploadImageBytes(String sessionToken, String fileName, byte[] data) {
        if (data == null || data.length == 0) {
            return new UploadResult(false, false, Protocol.MEDIA_INVALID_TYPE, "Tệp ảnh không hợp lệ.", "");
        }
        if (data.length > Constants.MAX_MEDIA_IMAGE_SIZE) {
            return new UploadResult(false, false, Protocol.MEDIA_TOO_LARGE,
                    "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.", "");
        }
        String host = resolveHost();
        int port = resolvePort();
        try {
            MediaService service = lookupService(host, port);
            MediaUploadResponseDto dto = service.upload(safeStr(sessionToken), safeStr(fileName), data);
            return new UploadResult(dto.ok(), false, dto.code(), dto.message(), dto.mediaId());
        } catch (Exception e) {
            System.err.println("[RMI MEDIA CLIENT] Lỗi upload ảnh tới " + host + ":" + port + " (" + e.getMessage() + ")");
            return new UploadResult(false, true, Protocol.MEDIA_ERROR, CONNECTION_ERROR_MESSAGE, "");
        }
    }

    public DownloadResult downloadImage(String mediaId) {
        if (mediaId == null || mediaId.trim().isEmpty()) {
            return new DownloadResult(false, false, Protocol.MEDIA_INVALID_NAME, "Tên tệp ảnh không hợp lệ.", null);
        }
        String host = resolveHost();
        int port = resolvePort();
        try {
            MediaService service = lookupService(host, port);
            MediaDownloadResponseDto dto = service.download(mediaId.trim());
            if (!dto.ok()) {
                return new DownloadResult(false, false, dto.code(), dto.message(), null);
            }
            byte[] data = dto.data();
            if (data == null || data.length == 0 || data.length > Constants.MAX_MEDIA_IMAGE_SIZE) {
                return new DownloadResult(false, false, Protocol.MEDIA_TOO_LARGE, "Kích thước ảnh trả về không hợp lệ.", null);
            }
            return new DownloadResult(true, false, dto.code(), dto.message(), data);
        } catch (Exception e) {
            System.err.println("[RMI MEDIA CLIENT] Lỗi download ảnh từ " + host + ":" + port + " (" + e.getMessage() + ")");
            return new DownloadResult(false, true, Protocol.MEDIA_ERROR, CONNECTION_ERROR_MESSAGE, null);
        }
    }

    private static String safeStr(String value) {
        return value != null ? value : "";
    }
}
