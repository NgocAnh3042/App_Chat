package com.example.social_network_application.Server.Repository;

import com.example.social_network_application.Database.DataBaseConnection;
import com.example.social_network_application.Server.Model.Client;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class FriendRepository {

    public static String getUsernameById(String userId) throws SQLException {
        String sql = "SELECT username FROM users WHERE id = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    String username = rs.getString("username");
                    return username != null ? username : "";
                }
            }
        }
        return "";
    }

    public static String getAvatarUrlById(String userId) throws SQLException {
        String sql = "SELECT avatar_url FROM users WHERE id = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    String avatarUrl = rs.getString("avatar_url");
                    return avatarUrl != null ? avatarUrl : "";
                }
            }
        }
        return "";
    }

    public static boolean userExists(String userId) throws SQLException {
        if (userId == null || userId.trim().isEmpty()) {
            return false;
        }
        String sql = "SELECT 1 FROM users WHERE id = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, userId.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public static boolean addFriendRequest(String userId, String targetId) throws SQLException {
        if (userId == null || targetId == null || userId.trim().isEmpty() || targetId.trim().isEmpty()) {
            return false;
        }
        String uId = userId.trim();
        String tId = targetId.trim();
        if (uId.equals(tId)) {
            return false;
        }
        String userExistsSql = "SELECT 1 FROM users WHERE id = ?";
        String checkSql = "SELECT 1 FROM friends WHERE (user_id = ? AND friend_id = ?) OR (user_id = ? AND friend_id = ?)";
        String insertSql = "INSERT INTO friends (user_id, friend_id, status) VALUES (?, ?, 'pending')";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow()) {
            try (PreparedStatement userStmt = conn.prepareStatement(userExistsSql)) {
                userStmt.setString(1, tId);
                try (ResultSet rs = userStmt.executeQuery()) {
                    if (!rs.next()) {
                        return false;
                    }
                }
            }
            try (PreparedStatement checkStmt = conn.prepareStatement(checkSql)) {
                checkStmt.setString(1, uId);
                checkStmt.setString(2, tId);
                checkStmt.setString(3, tId);
                checkStmt.setString(4, uId);
                try (ResultSet rs = checkStmt.executeQuery()) {
                    if (rs.next()) {
                        return false;
                    }
                }
            }
            try (PreparedStatement stmt = conn.prepareStatement(insertSql)) {
                stmt.setString(1, uId);
                stmt.setString(2, tId);
                return stmt.executeUpdate() > 0;
            }
        }
    }

    /**
     * Chỉ chấp nhận khi tồn tại lời mời pending chiều requesterId -> userId.
     */
    public static boolean acceptFriendRequest(String userId, String requesterId) throws SQLException {
        if (userId == null || requesterId == null || userId.trim().isEmpty() || requesterId.trim().isEmpty()) {
            return false;
        }
        String uId = userId.trim();
        String rId = requesterId.trim();
        if (uId.equals(rId)) {
            return false;
        }
        String updateSql = "UPDATE friends SET status = 'accepted' WHERE user_id = ? AND friend_id = ? AND status = 'pending'";
        String upsertReverseSql = "INSERT INTO friends (user_id, friend_id, status) VALUES (?, ?, 'accepted') " +
                "ON DUPLICATE KEY UPDATE status = 'accepted'";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                int updated;
                try (PreparedStatement stmt = conn.prepareStatement(updateSql)) {
                    stmt.setString(1, rId);
                    stmt.setString(2, uId);
                    updated = stmt.executeUpdate();
                }
                if (updated <= 0) {
                    conn.rollback();
                    return false;
                }
                try (PreparedStatement stmt = conn.prepareStatement(upsertReverseSql)) {
                    stmt.setString(1, uId);
                    stmt.setString(2, rId);
                    stmt.executeUpdate();
                }
                conn.commit();
                return true;
            } catch (SQLException ex) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {
                }
                throw ex;
            } finally {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                }
            }
        }
    }

    public static boolean rejectFriendRequest(String userId, String requesterId) throws SQLException {
        if (userId == null || requesterId == null || userId.trim().isEmpty() || requesterId.trim().isEmpty()) {
            return false;
        }
        String sql = "DELETE FROM friends WHERE user_id = ? AND friend_id = ? AND status = 'pending'";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, requesterId.trim());
            stmt.setString(2, userId.trim());
            return stmt.executeUpdate() > 0;
        }
    }

    public static boolean cancelFriendRequest(String userId, String targetId) throws SQLException {
        if (userId == null || targetId == null || userId.trim().isEmpty() || targetId.trim().isEmpty()) {
            return false;
        }
        String sql = "DELETE FROM friends WHERE user_id = ? AND friend_id = ? AND status = 'pending'";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, userId.trim());
            stmt.setString(2, targetId.trim());
            return stmt.executeUpdate() > 0;
        }
    }

    public static List<Client> getFriendRequests(String userId) throws SQLException {
        List<Client> requests = new ArrayList<>();
        String sql = "SELECT u.id, u.username, u.avatar_url FROM friends f JOIN users u ON f.user_id = u.id " +
                "WHERE f.friend_id = ? AND f.status = 'pending' ORDER BY f.id DESC";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    requests.add(new Client(rs.getString("id"), rs.getString("username"), null, rs.getString("avatar_url")));
                }
            }
        }
        return requests;
    }

    public static List<Client> getSentFriendRequests(String userId) throws SQLException {
        List<Client> requests = new ArrayList<>();
        String sql = "SELECT u.id, u.username, u.avatar_url FROM friends f JOIN users u ON f.friend_id = u.id " +
                "WHERE f.user_id = ? AND f.status = 'pending' ORDER BY f.id DESC";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    requests.add(new Client(rs.getString("id"), rs.getString("username"), null, rs.getString("avatar_url")));
                }
            }
        }
        return requests;
    }

    public static List<Client> getFriends(String userId) throws SQLException {
        List<Client> friends = new ArrayList<>();
        String sql = "SELECT u.id, u.username, u.avatar_url FROM friends f JOIN users u ON f.friend_id = u.id " +
                "WHERE f.user_id = ? AND f.status = 'accepted' ORDER BY u.username ASC";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    friends.add(new Client(rs.getString("id"), rs.getString("username"), null, rs.getString("avatar_url")));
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
                "  ) " +
                "ORDER BY u.username ASC";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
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
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, userId);
            stmt.setString(2, userId);
            stmt.setString(3, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    suggestions.add(new Client(rs.getString("id"), rs.getString("username"), null, rs.getString("avatar_url")));
                }
            }
        }
        return suggestions;
    }

    public static boolean removeFriend(String userId, String friendId) throws SQLException {
        if (userId == null || friendId == null || userId.trim().isEmpty() || friendId.trim().isEmpty()) {
            return false;
        }
        String uId = userId.trim();
        String fId = friendId.trim();
        String sql = "DELETE FROM friends WHERE ((user_id = ? AND friend_id = ?) OR (user_id = ? AND friend_id = ?)) AND status = 'accepted'";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, uId);
            stmt.setString(2, fId);
            stmt.setString(3, fId);
            stmt.setString(4, uId);
            return stmt.executeUpdate() > 0;
        }
    }
}
