package com.example.social_network_application.Server.Repository;

import com.example.social_network_application.Database.DataBaseConnection;
import com.example.social_network_application.Rmi.Dto.NotificationDto;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public final class NotificationRepository {

    private NotificationRepository() {
    }

    private static int parsePositiveInt(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return -1;
        }
        try {
            int val = Integer.parseInt(raw.trim());
            return val > 0 ? val : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static NotificationDto createNotification(
            String userId,
            String actorId,
            String type,
            String referenceId,
            String message) throws SQLException {
        int uid = parsePositiveInt(userId);
        int aid = parsePositiveInt(actorId);
        if (uid <= 0 || aid <= 0 || uid == aid || type == null || type.isBlank() || message == null || message.isBlank()) {
            return null;
        }
        String insertSql = "INSERT INTO notifications (user_id, actor_id, type, reference_id, message, is_read, created_at) " +
                "VALUES (?, ?, ?, ?, ?, 0, NOW())";
        String selectSql = "SELECT n.id, n.actor_id, u.username, u.display_name, u.avatar_url, n.type, n.reference_id, n.message, n.is_read, n.created_at " +
                "FROM notifications n LEFT JOIN users u ON n.actor_id = u.id WHERE n.id = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow()) {
            int newId = -1;
            try (PreparedStatement stmt = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                stmt.setInt(1, uid);
                stmt.setInt(2, aid);
                stmt.setString(3, type.trim());
                if (referenceId != null && !referenceId.trim().isEmpty()) {
                    stmt.setString(4, referenceId.trim());
                } else {
                    stmt.setNull(4, Types.VARCHAR);
                }
                stmt.setString(5, message.trim());
                stmt.executeUpdate();
                try (ResultSet keys = stmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        newId = keys.getInt(1);
                    }
                }
            }
            if (newId > 0) {
                try (PreparedStatement stmt = conn.prepareStatement(selectSql)) {
                    stmt.setInt(1, newId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            return mapRow(rs);
                        }
                    }
                }
            }
        }
        return null;
    }

    public static List<NotificationDto> getNotificationsForUser(String userId, int limit) throws SQLException {
        int uid = parsePositiveInt(userId);
        if (uid <= 0) {
            return List.of();
        }
        String sql = "SELECT n.id, n.actor_id, u.username, u.display_name, u.avatar_url, n.type, n.reference_id, n.message, n.is_read, n.created_at " +
                "FROM notifications n LEFT JOIN users u ON n.actor_id = u.id " +
                "WHERE n.user_id = ? " +
                "ORDER BY n.created_at DESC, n.id DESC LIMIT ?";
        List<NotificationDto> list = new ArrayList<>();
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, uid);
            stmt.setInt(2, Math.max(1, limit));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public static boolean markAsRead(String notificationId, String userId) throws SQLException {
        int nid = parsePositiveInt(notificationId);
        int uid = parsePositiveInt(userId);
        if (nid <= 0 || uid <= 0) {
            return false;
        }
        String sql = "UPDATE notifications SET is_read = 1 WHERE id = ? AND user_id = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, nid);
            stmt.setInt(2, uid);
            return stmt.executeUpdate() > 0;
        }
    }

    public static void markAllAsRead(String userId) throws SQLException {
        int uid = parsePositiveInt(userId);
        if (uid <= 0) {
            return;
        }
        String sql = "UPDATE notifications SET is_read = 1 WHERE user_id = ? AND is_read = 0";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, uid);
            stmt.executeUpdate();
        }
    }

    private static NotificationDto mapRow(ResultSet rs) throws SQLException {
        String displayName = rs.getString("display_name");
        String username = rs.getString("username");
        String actorName = (displayName != null && !displayName.trim().isEmpty())
                ? displayName.trim()
                : (username != null && !username.trim().isEmpty() ? username : "Người dùng");
        String avatar = rs.getString("avatar_url");
        String refId = rs.getString("reference_id");
        String msg = rs.getString("message");
        Timestamp ts = rs.getTimestamp("created_at");
        return new NotificationDto(
                String.valueOf(rs.getInt("id")),
                String.valueOf(rs.getInt("actor_id")),
                actorName,
                avatar != null ? avatar : "",
                rs.getString("type") != null ? rs.getString("type") : "",
                refId != null ? refId : "",
                msg != null ? msg : "",
                rs.getBoolean("is_read"),
                ts != null ? ts.toString() : ""
        );
    }
}
