package com.example.social_network_application.Server.Rmi;

import com.example.social_network_application.Util.Constants;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Đọc cấu hình RMI phía Server từ tham số JVM (-D) hoặc file server.properties.
 */
public final class RmiServerConfig {
    private static final String SERVER_CONFIG_FILE = "server.properties";

    private RmiServerConfig() {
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
        Properties props = new Properties();
        Path cfg = Path.of(SERVER_CONFIG_FILE);
        if (Files.isRegularFile(cfg)) {
            try (InputStream in = new FileInputStream(cfg.toFile())) {
                props.load(in);
            } catch (IOException ignored) {
            }
        }
        return props;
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
