package com.example.social_network_application.Server.Rmi;

import com.example.social_network_application.Util.Constants;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.Properties;

/**
 * Đọc cấu hình RMI phía Server từ tham số JVM (-D) hoặc file server.properties.
 */
public final class RmiServerConfig {
    public static final String SERVER_CONFIG_FILE = "server.properties";
    public static final String SERVER_CONFIG_PROPERTY = "wavetalk.server.config";
    private static final int MAX_CWD_PARENT_LEVELS = 3;
    private static final int MAX_CODE_PARENT_LEVELS = 5;

    private RmiServerConfig() {
    }

    public static Path getCurrentWorkingDirectory() {
        return Path.of("").toAbsolutePath().normalize();
    }

    public static Path resolveCodeLocation() {
        try {
            CodeSource cs = RmiServerConfig.class.getProtectionDomain().getCodeSource();
            if (cs == null) {
                return null;
            }
            URL loc = cs.getLocation();
            if (loc == null) {
                return null;
            }
            return Path.of(loc.toURI()).toAbsolutePath().normalize();
        } catch (URISyntaxException | SecurityException | IllegalArgumentException e) {
            return null;
        }
    }

    public static Path resolveServerConfigFile() {
        return resolveServerConfigFile(
                System.getProperty(SERVER_CONFIG_PROPERTY),
                getCurrentWorkingDirectory(),
                resolveCodeLocation()
        );
    }

    public static Path resolveServerConfigFile(String explicitConfigPath, Path cwd, Path codeLocation) {
        Path cwdNorm = (cwd != null ? cwd : getCurrentWorkingDirectory()).toAbsolutePath().normalize();

        if (explicitConfigPath != null && !explicitConfigPath.trim().isEmpty()) {
            Path p = Path.of(explicitConfigPath.trim());
            if (!p.isAbsolute()) {
                p = cwdNorm.resolve(p);
            }
            p = p.toAbsolutePath().normalize();
            if (Files.isRegularFile(p)) {
                return p;
            }
        }

        Path inCwd = cwdNorm.resolve(SERVER_CONFIG_FILE);
        if (Files.isRegularFile(inCwd)) {
            return inCwd;
        }

        Path parent = cwdNorm.getParent();
        for (int i = 0; i < MAX_CWD_PARENT_LEVELS && parent != null; i++) {
            Path candidate = parent.resolve(SERVER_CONFIG_FILE);
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
            parent = parent.getParent();
        }

        Path codeStart = resolveCodeStartDirectory(codeLocation);
        if (codeStart != null) {
            Path cursor = codeStart;
            for (int i = 0; i <= MAX_CODE_PARENT_LEVELS && cursor != null; i++) {
                Path candidate = cursor.resolve(SERVER_CONFIG_FILE);
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
                cursor = cursor.getParent();
            }
        }
        return null;
    }

    public static Path resolveProjectRoot() {
        return resolveProjectRoot(getCurrentWorkingDirectory(), resolveCodeLocation());
    }

    public static Path resolveProjectRoot(Path cwd, Path codeLocation) {
        Path cwdNorm = (cwd != null ? cwd : getCurrentWorkingDirectory()).toAbsolutePath().normalize();

        Path cursor = cwdNorm;
        for (int i = 0; i <= MAX_CWD_PARENT_LEVELS && cursor != null; i++) {
            if (isProjectRootDir(cursor)) {
                return cursor;
            }
            cursor = cursor.getParent();
        }

        Path codeStart = resolveCodeStartDirectory(codeLocation);
        if (codeStart != null) {
            Path codeCursor = codeStart;
            for (int i = 0; i <= MAX_CODE_PARENT_LEVELS && codeCursor != null; i++) {
                if (isProjectRootDir(codeCursor)) {
                    return codeCursor;
                }
                codeCursor = codeCursor.getParent();
            }
        }
        return cwdNorm;
    }

    private static Path resolveCodeStartDirectory(Path codeLocation) {
        if (codeLocation == null) {
            return null;
        }
        Path norm = codeLocation.toAbsolutePath().normalize();
        if (Files.isDirectory(norm)) {
            return norm;
        }
        if (Files.isRegularFile(norm) || norm.getFileName() != null && norm.getFileName().toString().endsWith(".jar")) {
            return norm.getParent();
        }
        return norm;
    }

    private static boolean isProjectRootDir(Path dir) {
        return dir != null
                && Files.isRegularFile(dir.resolve("pom.xml"))
                && Files.isDirectory(dir.resolve("server"));
    }

    public static Properties loadProperties(Path configFile) {
        Properties props = new Properties();
        if (configFile != null && Files.isRegularFile(configFile)) {
            try (InputStream in = new FileInputStream(configFile.toFile())) {
                props.load(in);
            } catch (IOException ignored) {
            }
        }
        return props;
    }

    public static int getRegistryPort() {
        Integer sysPort = parseValidPort(System.getProperty("wavetalk.rmi.registry.port"));
        if (sysPort != null) {
            return sysPort;
        }
        Properties props = loadProperties();
        Integer propPort = parseValidPort(props.getProperty("rmi.registry.port"));
        return propPort != null ? propPort : Constants.RMI_REGISTRY_PORT;
    }

    public static int getExportPort() {
        Integer sysPort = parsePortAllowingZero(System.getProperty("wavetalk.rmi.export.port"));
        if (sysPort != null) {
            return sysPort;
        }
        Properties props = loadProperties();
        Integer propPort = parsePortAllowingZero(props.getProperty("rmi.export.port"));
        return propPort != null ? propPort : Constants.RMI_EXPORT_PORT;
    }

    public static String getConfiguredHostname() {
        Properties props = loadProperties();
        String raw = props.getProperty("rmi.hostname");
        return raw != null && !raw.trim().isEmpty() ? raw.trim() : null;
    }

    private static Properties loadProperties() {
        return loadProperties(resolveServerConfigFile());
    }

    private static Integer parseValidPort(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        try {
            int p = Integer.parseInt(raw.trim());
            return (p >= 1 && p <= 65535) ? p : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer parsePortAllowingZero(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        try {
            int p = Integer.parseInt(raw.trim());
            return (p >= 0 && p <= 65535) ? p : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
