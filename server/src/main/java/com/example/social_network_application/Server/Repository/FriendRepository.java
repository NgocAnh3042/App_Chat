package com.example.social_network_application.Server.Repository;

import com.example.social_network_application.Server.Model.Client;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static com.example.social_network_application.Database.DataBaseConnection.getConnection;

public class FriendRepository {

    public static String getUsernameById(String userId) throws SQLException {
        String sql = "SELECT username FROM users WHERE id = ?";
        try (Connection conn = getConnection()) {
            if (conn == null) return "";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, userId);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        String username = rs.getString("username");
                        return username != null ? username : "";
                    }
                }
            }
        }
        return "";
    }

    public static String getAvatarUrlById(String userId) throws SQLException {
        String sql = "SELECT avatar_url FROM users WHERE id = ?";
        try (Connection conn = getConnection()) {
            if (conn == null) return "";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, userId);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        String avatarUrl = rs.getString("avatar_url");
                        return avatarUrl != null ? avatarUrl : "";
                    }
                }
            }
        }
        return "";
    }

    public static void addFriendRequest(String userId, String targetId) throws SQLException {
        if (userId == null || targetId == null || userId.equals(targetId)) return;
        String checkSql = "SELECT 1 FROM friends WHERE (user_id = ? AND friend_id = ?) OR (user_id = ? AND friend_id = ?)";
        String insertSql = "INSERT INTO friends (user_id, friend_id, status) VALUES (?, ?, 'pending')";
        try (Connection conn = getConnection()) {
            if (conn == null) return;
            try (PreparedStatement checkStmt = conn.prepareStatement(checkSql)) {
                checkStmt.setString(1, userId);
                checkStmt.setString(2, targetId);
                checkStmt.setString(3, targetId);
                checkStmt.setString(4, userId);
                try (ResultSet rs = checkStmt.executeQuery()) {
                    if (rs.next()) return;
                }
            }
            try (PreparedStatement stmt = conn.prepareStatement(insertSql)) {
                stmt.setString(1, userId);
                stmt.setString(2, targetId);
                stmt.executeUpdate();
            }
        }
    }

    public static void acceptFriendRequest(String userId, String requesterId) throws SQLException {
        String updateSql = "UPDATE friends SET status = 'accepted' WHERE user_id = ? AND friend_id = ?";
        String upsertReverseSql = "INSERT INTO friends (user_id, friend_id, status) VALUES (?, ?, 'accepted') " +
                "ON DUPLICATE KEY UPDATE status = 'accepted'";
        try (Connection conn = getConnection()) {
            if (conn == null) return;
            try (PreparedStatement stmt = conn.prepareStatement(updateSql)) {
                stmt.setString(1, requesterId);
                stmt.setString(2, userId);
                stmt.executeUpdate();
            }
            try (PreparedStatement stmt = conn.prepareStatement(upsertReverseSql)) {
                stmt.setString(1, userId);
                stmt.setString(2, requesterId);
                stmt.executeUpdate();
            }
        }
    }

    public static void rejectFriendRequest(String userId, String requesterId) throws SQLException {
        String sql = "DELETE FROM friends WHERE user_id = ? AND friend_id = ? AND status = 'pending'";
        try (Connection conn = getConnection()) {
            if (conn == null) return;
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, requesterId);
                stmt.setString(2, userId);
                stmt.executeUpdate();
            }
        }
    }

    public static List<Client> getFriendRequests(String userId) throws SQLException {
        List<Client> requests = new ArrayList<>();
        String sql = "SELECT u.id, u.username, u.avatar_url FROM friends f JOIN users u ON f.user_id = u.id WHERE f.friend_id = ? AND f.status = 'pending'";
        try (Connection conn = getConnection()) {
            if (conn == null) return requests;
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, userId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        requests.add(new Client(rs.getString("id"), rs.getString("username"), null, rs.getString("avatar_url")));
                    }
                }
            }
        }
        return requests;
    }

    public static List<Client> getFriends(String userId) throws SQLException {
        List<Client> friends = new ArrayList<>();
        String sql = "SELECT u.id, u.username, u.avatar_url FROM friends f JOIN users u ON f.friend_id = u.id WHERE f.user_id = ? AND f.status = 'accepted'";
        try (Connection conn = getConnection()) {
            if (conn == null) return friends;
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, userId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        friends.add(new Client(rs.getString("id"), rs.getString("username"), null, rs.getString("avatar_url")));
                    }
                }
            }
        }
        return friends;
    }

    public static List<Client> searchUsers(String query, String excludeUserId) throws SQLException {
        List<Client> results = new ArrayList<>();
        String sql = "SELECT u.id, u.username, u.avatar_url " +
                "FROM users u " +
                "WHERE u.username LIKE ? " +
                "  AND u.id != ? " +
                "  AND u.id NOT IN (" +
                "      SELECT friend_id FROM friends WHERE user_id = ? " +
                "      UNION " +
                "      SELECT user_id FROM friends WHERE friend_id = ?" +
                "  )";
        try (Connection conn = getConnection()) {
            if (conn == null) return results;
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, "%" + query + "%");
                stmt.setString(2, excludeUserId);
                stmt.setString(3, excludeUserId);
                stmt.setString(4, excludeUserId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        results.add(new Client(rs.getString("id"), rs.getString("username"), null, rs.getString("avatar_url")));
                    }
                }
            }
        }
        return results;
    }

    public static List<Client> getSuggestedFriends(String userId) throws SQLException {
        List<Client> suggestions = new ArrayList<>();
        String sql = "SELECT u.id, u.username, u.avatar_url " +
                "FROM users u " +
                "WHERE u.id != ? " +
                "  AND u.id NOT IN (" +
                "      SELECT friend_id FROM friends WHERE user_id = ? " +
                "      UNION " +
                "      SELECT user_id FROM friends WHERE friend_id = ?" +
                "  ) " +
                "ORDER BY u.id DESC " +
                "LIMIT 20";
        try (Connection conn = getConnection()) {
            if (conn == null) return suggestions;
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, userId);
                stmt.setString(2, userId);
                stmt.setString(3, userId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        suggestions.add(new Client(rs.getString("id"), rs.getString("username"), null, rs.getString("avatar_url")));
                    }
                }
            }
        }
        return suggestions;
    }

    public static void removeFriend(String userId, String friendId) throws SQLException {
        String sql = "DELETE FROM friends WHERE (user_id = ? AND friend_id = ?) OR (user_id = ? AND friend_id = ?)";
        try (Connection conn = getConnection()) {
            if (conn == null) return;
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, userId);
                stmt.setString(2, friendId);
                stmt.setString(3, friendId);
                stmt.setString(4, userId);
                stmt.executeUpdate();
            }
        }
    }
}
