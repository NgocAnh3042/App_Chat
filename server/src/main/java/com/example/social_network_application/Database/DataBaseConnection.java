package com.example.social_network_application.Database;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Cung cấp kết nối JDBC tới MySQL cho module Server.
 * Thứ tự đọc cấu hình: JVM property (-Dwavetalk.db.*) -> biến môi trường (WAVETALK_DB_*) -> server.properties -> mặc định localhost.
 */
public class DataBaseConnection {

    private static final String DEFAULT_URL = "jdbc:mysql://localhost:3306/wavetalk?useUnicode=true&characterEncoding=UTF-8";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "";
    private static final String SERVER_CONFIG_FILE = "server.properties";

    public DataBaseConnection() {
    }

    public static Connection getConnection() {
        try {
            return getConnectionOrThrow();
        } catch (SQLException e) {
            System.err.println("[DB] Không thể kết nối MySQL (" + sanitizeJdbcUrl(resolveUrl()) + "): " + e.getMessage());
            return null;
        }
    }

    public static Connection getConnectionOrThrow() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("Không tìm thấy driver MySQL JDBC.", e);
        }
        String url = resolveUrl();
        String user = resolveUser();
        String password = resolvePassword();
        return DriverManager.getConnection(url, user, password);
    }

    public static String resolveUrl() {
        String sys = System.getProperty("wavetalk.db.url");
        if (hasText(sys)) {
            return sys.trim();
        }
        String env = System.getenv("WAVETALK_DB_URL");
        if (hasText(env)) {
            return env.trim();
        }
        Properties props = loadProperties();
        String prop = props.getProperty("db.url");
        return hasText(prop) ? prop.trim() : DEFAULT_URL;
    }

    private static String resolveUser() {
        String sys = System.getProperty("wavetalk.db.user");
        if (hasText(sys)) {
            return sys.trim();
        }
        String env = System.getenv("WAVETALK_DB_USER");
        if (hasText(env)) {
            return env.trim();
        }
        Properties props = loadProperties();
        String prop = props.getProperty("db.user");
        return hasText(prop) ? prop.trim() : DEFAULT_USER;
    }

    private static String resolvePassword() {
        String sys = System.getProperty("wavetalk.db.password");
        if (sys != null) {
            return sys;
        }
        String env = System.getenv("WAVETALK_DB_PASSWORD");
        if (env != null) {
            return env;
        }
        Properties props = loadProperties();
        if (props.containsKey("db.password")) {
            String prop = props.getProperty("db.password");
            return prop != null ? prop : "";
        }
        return DEFAULT_PASSWORD;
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

    private static boolean hasText(String s) {
        return s != null && !s.trim().isEmpty();
    }

    public static String sanitizeJdbcUrl(String url) {
        if (url == null) {
            return "";
        }
        int queryIdx = url.indexOf('?');
        return queryIdx >= 0 ? url.substring(0, queryIdx) : url;
    }
}
