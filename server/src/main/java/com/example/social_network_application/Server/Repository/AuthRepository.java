package com.example.social_network_application.Server.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static com.example.social_network_application.Database.DataBaseConnection.getConnection;

public class AuthRepository {

    public record UserRecord(String id, String username, String email, String avatarUrl) {}

    public boolean existsByUsernameOrEmail(String username, String email) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE username = ? OR email = ?";
        try (Connection conn = requireConnection();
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
        try (Connection conn = requireConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, userId.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean insertUser(String username, String hashedPassword, String email, String avatarUrl) throws SQLException {
        String sql = "INSERT INTO users (username, password, email, avatar_url) VALUES (?, ?, ?, ?)";
        try (Connection conn = requireConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, username);
            stmt.setString(2, hashedPassword);
            stmt.setString(3, email);
            stmt.setString(4, avatarUrl != null ? avatarUrl : "");
            return stmt.executeUpdate() > 0;
        }
    }

    public UserRecord verifyLogin(String loginInput, String hashedPassword) throws SQLException {
        String sql = "SELECT id, username, email, avatar_url FROM users WHERE (username = ? OR email = ?) AND password = ?";
        try (Connection conn = requireConnection();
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
        try (Connection conn = requireConnection();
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
        try (Connection conn = requireConnection();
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
        try (Connection conn = requireConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, hashedPassword);
            stmt.setString(2, email);
            return stmt.executeUpdate() > 0;
        }
    }

    private static Connection requireConnection() throws SQLException {
        Connection conn = getConnection();
        if (conn == null) {
            throw new SQLException("Database connection unavailable");
        }
        return conn;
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
}
