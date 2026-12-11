package com.example.social_network_application.Server.Repository;

import com.example.social_network_application.Database.DataBaseConnection;
import com.example.social_network_application.Rmi.Dto.UserProfileDto;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class AuthRepository {

    public record UserRecord(String id, String username, String email, String avatarUrl) {}

    public boolean existsByUsernameOrEmail(String username, String email) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE username = ? OR email = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, username);
            stmt.setString(2, email);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean existsById(String userId) throws SQLException {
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

    public boolean insertUser(String username, String hashedPassword, String email, String avatarUrl) throws SQLException {
        return insertUserAndReturn(username, hashedPassword, email, avatarUrl) != null;
    }

    public UserRecord insertUserAndReturn(String username, String hashedPassword, String email, String avatarUrl)
            throws SQLException {
        String cleanAvatar = avatarUrl != null ? avatarUrl : "";
        String sql = "INSERT INTO users (username, password, email, avatar_url) VALUES (?, ?, ?, ?)";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, username);
            stmt.setString(2, hashedPassword);
            stmt.setString(3, email);
            stmt.setString(4, cleanAvatar);
            int affected = stmt.executeUpdate();
            if (affected <= 0) {
                return null;
            }
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    String newId = String.valueOf(keys.getLong(1));
                    return new UserRecord(newId, username, email, cleanAvatar);
                }
            }
        }
        return findUserByUsernameOrEmail(username);
    }

    public UserRecord verifyLogin(String loginInput, String hashedPassword) throws SQLException {
        String sql = "SELECT id, username, email, avatar_url FROM users WHERE (username = ? OR email = ?) AND password = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, loginInput);
            stmt.setString(2, loginInput);
            stmt.setString(3, hashedPassword);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapUser(rs);
                }
            }
        }
        return null;
    }

    public UserRecord findUserByUsernameOrEmail(String input) throws SQLException {
        String sql = "SELECT id, username, email, avatar_url FROM users WHERE username = ? OR email = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, input);
            stmt.setString(2, input);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapUser(rs);
                }
            }
        }
        return null;
    }

    public String findEmailByUsernameOrEmail(String input) throws SQLException {
        String sql = "SELECT email FROM users WHERE username = ? OR email = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, input);
            stmt.setString(2, input);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    String email = rs.getString("email");
                    return email != null ? email : "";
                }
            }
        }
        return "";
    }

    public boolean updatePasswordByEmail(String email, String hashedPassword) throws SQLException {
        String sql = "UPDATE users SET password = ? WHERE email = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, hashedPassword);
            stmt.setString(2, email);
            return stmt.executeUpdate() > 0;
        }
    }

    public UserProfileDto getUserProfileById(String userId) throws SQLException {
        if (userId == null || userId.trim().isEmpty()) {
            return null;
        }
        String sql = "SELECT id, username, email, avatar_url, display_name, bio, phone, location, " +
                "show_email, show_bio, show_phone, show_location FROM users WHERE id = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, Integer.parseInt(userId.trim()));
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapProfile(rs);
                }
            }
        } catch (NumberFormatException ignored) {
        }
        return null;
    }

    public UserProfileDto updateUserProfile(
            String userId,
            String avatarUrl,
            String displayName,
            String bio,
            String phone,
            String location,
            boolean showEmail,
            boolean showBio,
            boolean showPhone,
            boolean showLocation) throws SQLException {
        if (userId == null || userId.trim().isEmpty()) {
            return null;
        }
        String sql = "UPDATE users SET avatar_url = ?, display_name = ?, bio = ?, phone = ?, location = ?, " +
                "show_email = ?, show_bio = ?, show_phone = ?, show_location = ? WHERE id = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, avatarUrl != null ? avatarUrl.trim() : "");
            stmt.setString(2, displayName != null ? displayName.trim() : "");
            stmt.setString(3, bio != null ? bio.trim() : "");
            stmt.setString(4, phone != null ? phone.trim() : "");
            stmt.setString(5, location != null ? location.trim() : "");
            stmt.setBoolean(6, showEmail);
            stmt.setBoolean(7, showBio);
            stmt.setBoolean(8, showPhone);
            stmt.setBoolean(9, showLocation);
            stmt.setInt(10, Integer.parseInt(userId.trim()));
            stmt.executeUpdate();
        } catch (NumberFormatException e) {
            return null;
        }
        return getUserProfileById(userId);
    }

    private static UserRecord mapUser(ResultSet rs) throws SQLException {
        String id = rs.getString("id");
        String username = rs.getString("username");
        String email = rs.getString("email");
        String avatarUrl = rs.getString("avatar_url");
        return new UserRecord(
                id != null ? id : "",
                username != null ? username : "",
                email != null ? email : "",
                avatarUrl != null ? avatarUrl : ""
        );
    }

    private static UserProfileDto mapProfile(ResultSet rs) throws SQLException {
        return new UserProfileDto(
                safe(rs.getString("id")),
                safe(rs.getString("username")),
                safe(rs.getString("email")),
                safe(rs.getString("avatar_url")),
                safe(rs.getString("display_name")),
                safe(rs.getString("bio")),
                safe(rs.getString("phone")),
                safe(rs.getString("location")),
                rs.getBoolean("show_email"),
                rs.getBoolean("show_bio"),
                rs.getBoolean("show_phone"),
                rs.getBoolean("show_location")
        );
    }

    private static String safe(String v) {
        return v != null ? v : "";
    }
}
