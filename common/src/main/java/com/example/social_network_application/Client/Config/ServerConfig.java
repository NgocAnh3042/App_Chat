package com.example.social_network_application.Client.Config;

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
 * Đọc địa chỉ host và port của Server theo thứ tự ưu tiên:
 * 1. Tham số JVM -Dwavetalk.host / -Dwavetalk.port / ...
 * 2. File client.properties tìm theo: -Dwavetalk.client.config -> CWD -> thư mục chứa jar/classes (và cha của nó)
 * 3. Giá trị mặc định Constants.DEFAULT_HOST / Constants.PORT
 */
public final class ServerConfig {
    private static final String CONFIG_FILE = "client.properties";
    public static final String CLIENT_CONFIG_PROPERTY = "wavetalk.client.config";

    private ServerConfig() {
    }

    public static String getHost() {
        String sysHost = System.getProperty("wavetalk.host");
        if (sysHost != null && !sysHost.trim().isEmpty()) {
            return sysHost.trim();
        }
        Properties props = loadProperties();
        String propHost = props.getProperty("host");
        if (propHost != null && !propHost.trim().isEmpty()) {
            return propHost.trim();
        }
        return Constants.DEFAULT_HOST;
    }

    public static int getPort() {
        Integer sysPort = parseValidPort(System.getProperty("wavetalk.port"));
        if (sysPort != null) {
            return sysPort;
        }
        Properties props = loadProperties();
        Integer propPort = parseValidPort(props.getProperty("port"));
        if (propPort != null) {
            return propPort;
        }
        return Constants.PORT;
    }

    public static int getRmiPort() {
        Integer sysPort = parseValidPort(System.getProperty("wavetalk.rmi.port"));
        if (sysPort != null) {
            return sysPort;
        }
        Properties props = loadProperties();
        Integer propPort = parseValidPort(props.getProperty("rmi.port"));
        if (propPort != null) {
            return propPort;
        }
        return Constants.RMI_REGISTRY_PORT;
    }

    public static int getClientCallbackPort() {
        Integer sysPort = parsePortAllowingZero(System.getProperty("wavetalk.client.callback.port"));
        if (sysPort != null) {
            return sysPort;
        }
        Properties props = loadProperties();
        Integer propPort = parsePortAllowingZero(props.getProperty("client.callback.port"));
        if (propPort != null) {
            return propPort;
        }
        return Constants.RMI_CLIENT_CALLBACK_PORT;
    }

    public static String getClientHostname() {
        String sysHost = System.getProperty("wavetalk.client.hostname");
        if (sysHost != null && !sysHost.trim().isEmpty()) {
            return sysHost.trim();
        }
        Properties props = loadProperties();
        String propHost = props.getProperty("client.hostname");
        if (propHost != null && !propHost.trim().isEmpty()) {
            return propHost.trim();
        }
        return null;
    }

    public static Path getCacheDir() {
        String sysDir = System.getProperty("wavetalk.cache.dir");
        if (sysDir != null && !sysDir.trim().isEmpty()) {
            return Path.of(sysDir.trim());
        }
        Properties props = loadProperties();
        String propDir = props.getProperty("cache.dir");
        if (propDir != null && !propDir.trim().isEmpty()) {
            return Path.of(propDir.trim());
        }
        String userHome = System.getProperty("user.home", ".");
        return Path.of(userHome, ".wavetalk", "cache");
    }

    public static Path resolveClientConfigFile() {
        return resolveClientConfigFile(
                System.getProperty(CLIENT_CONFIG_PROPERTY),
                Path.of("").toAbsolutePath().normalize(),
                resolveCodeLocation()
        );
    }

    public static Path resolveClientConfigFile(String explicitConfigPath, Path cwd, Path codeLocation) {
        Path cwdNorm = (cwd != null ? cwd : Path.of("").toAbsolutePath()).toAbsolutePath().normalize();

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

        Path inCwd = cwdNorm.resolve(CONFIG_FILE);
        if (Files.isRegularFile(inCwd)) {
            return inCwd;
        }

        Path codeDir = resolveCodeDir(codeLocation);
        if (codeDir != null) {
            Path inCodeDir = codeDir.resolve(CONFIG_FILE);
            if (Files.isRegularFile(inCodeDir)) {
                return inCodeDir;
            }
            Path parentDir = codeDir.getParent();
            if (parentDir != null) {
                Path inParentDir = parentDir.resolve(CONFIG_FILE);
                if (Files.isRegularFile(inParentDir)) {
                    return inParentDir;
                }
            }
        }
        return null;
    }

    private static Path resolveCodeLocation() {
        try {
            CodeSource cs = ServerConfig.class.getProtectionDomain().getCodeSource();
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

    private static Path resolveCodeDir(Path codeLocation) {
        if (codeLocation == null) {
            return null;
        }
        Path norm = codeLocation.toAbsolutePath().normalize();
        if (Files.isDirectory(norm)) {
            return norm;
        }
        if (Files.isRegularFile(norm) || (norm.getFileName() != null && norm.getFileName().toString().endsWith(".jar"))) {
            return norm.getParent();
        }
        return norm;
    }

    private static Properties loadProperties() {
        Properties props = new Properties();
        Path path = resolveClientConfigFile();
        if (path != null && Files.isRegularFile(path)) {
            try (InputStream in = new FileInputStream(path.toFile())) {
                props.load(in);
            } catch (IOException ignored) {
                // Bỏ qua nếu không đọc được file, dùng giá trị mặc định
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
