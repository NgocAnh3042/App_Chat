package com.example.social_network_application.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Kiểm tra schema cơ sở dữ liệu WaveTalk khi Server khởi động để phát hiện sớm bảng, cột hoặc khóa chính còn thiếu.
 */
public final class DatabaseSchemaChecker {

    private static final Map<String, List<String>> REQUIRED_SCHEMA = new LinkedHashMap<>();

    static {
        REQUIRED_SCHEMA.put("users", List.of(
                "id", "username", "password", "email", "avatar_url",
                "display_name", "bio", "phone", "location",
                "show_email", "show_bio", "show_phone", "show_location"
        ));
        REQUIRED_SCHEMA.put("friends", List.of("id", "user_id", "friend_id", "status"));
        REQUIRED_SCHEMA.put("messages", List.of("id", "sender_id", "receiver_id", "content", "type", "file_name", "timestamp"));
        REQUIRED_SCHEMA.put("posts", List.of("id", "user_id", "content", "image_url", "created_at"));
        REQUIRED_SCHEMA.put("comments", List.of("id", "post_id", "user_id", "content", "is_hidden", "created_at"));
        REQUIRED_SCHEMA.put("notifications", List.of("id", "user_id", "actor_id", "type", "reference_id", "message", "is_read", "created_at"));
    }

    private DatabaseSchemaChecker() {
    }

    public static boolean verifyOnStartup() {
        try (Connection conn = DataBaseConnection.getConnectionOrThrow()) {
            String catalog = conn.getCatalog();
            List<String> missingTables = new ArrayList<>();
            List<String> missingColumns = new ArrayList<>();
            List<String> schemaWarnings = new ArrayList<>();

            for (Map.Entry<String, List<String>> entry : REQUIRED_SCHEMA.entrySet()) {
                String table = entry.getKey();
                if (!tableExists(conn, table)) {
                    missingTables.add(table);
                    continue;
                }
                for (String col : entry.getValue()) {
                    if (!columnExists(conn, table, col)) {
                        missingColumns.add(table + "." + col);
                    }
                }
                if (!isAutoIncrementId(conn, table)) {
                    schemaWarnings.add(table + ".id thiếu PRIMARY KEY / AUTO_INCREMENT");
                }
            }

            if (tableExists(conn, "friends") && !hasUniqueFriendsPair(conn)) {
                schemaWarnings.add("friends thiếu UNIQUE KEY (user_id, friend_id)");
            }

            if (missingTables.isEmpty() && missingColumns.isEmpty() && schemaWarnings.isEmpty()) {
                System.out.println("[DB SCHEMA] Cơ sở dữ liệu '" + (catalog != null ? catalog : "wavetalk") + "' đầy đủ 6 bảng, cột và ràng buộc yêu cầu.");
                return true;
            }

            if (!missingTables.isEmpty()) {
                System.err.println("[DB SCHEMA] CẢNH BÁO: Thiếu bảng trong database: " + String.join(", ", missingTables));
            }
            if (!missingColumns.isEmpty()) {
                System.err.println("[DB SCHEMA] CẢNH BÁO: Thiếu cột trong database: " + String.join(", ", missingColumns));
            }
            if (!schemaWarnings.isEmpty()) {
                System.err.println("[DB SCHEMA] CẢNH BÁO: Thiếu ràng buộc schema: " + String.join("; ", schemaWarnings));
            }
            System.err.println("[DB SCHEMA] Vui lòng chạy script database/init_wavetalk.sql (DB mới) hoặc database/migrate_wavetalk.sql (DB đang có dữ liệu).");
            return false;
        } catch (SQLException e) {
            System.err.println("[DB SCHEMA] CẢNH BÁO: Chưa kết nối được MySQL (" + DataBaseConnection.sanitizeJdbcUrl(DataBaseConnection.resolveUrl()) + "): " + e.getMessage());
            System.err.println("[DB SCHEMA] Hãy đảm bảo MySQL đang chạy và đã khởi tạo database bằng database/init_wavetalk.sql.");
            return false;
        }
    }

    private static boolean tableExists(Connection conn, String tableName) throws SQLException {
        String sql = "SELECT 1 FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = LOWER(?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, tableName);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static boolean columnExists(Connection conn, String tableName, String columnName) throws SQLException {
        String sql = "SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = LOWER(?) AND LOWER(COLUMN_NAME) = LOWER(?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, tableName);
            stmt.setString(2, columnName);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static boolean isAutoIncrementId(Connection conn, String tableName) throws SQLException {
        String sql = "SELECT EXTRA, COLUMN_KEY FROM information_schema.COLUMNS " +
                "WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = LOWER(?) AND LOWER(COLUMN_NAME) = 'id'";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, tableName);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                String extra = rs.getString("EXTRA");
                String key = rs.getString("COLUMN_KEY");
                boolean hasPk = key != null && key.toUpperCase(Locale.ROOT).contains("PRI");
                boolean hasAi = extra != null && extra.toLowerCase(Locale.ROOT).contains("auto_increment");
                return hasPk && hasAi;
            }
        }
    }

    private static boolean hasUniqueFriendsPair(Connection conn) throws SQLException {
        String sql = "SELECT 1 FROM information_schema.STATISTICS " +
                "WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = 'friends' AND NON_UNIQUE = 0 " +
                "GROUP BY INDEX_NAME " +
                "HAVING LOWER(GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX)) = 'user_id,friend_id'";
        try (PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            return rs.next();
        }
    }
}
