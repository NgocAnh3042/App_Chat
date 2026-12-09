package com.example.social_network_application.Login.Sql;

import com.example.social_network_application.Client.Model.UserSession;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static com.example.social_network_application.Database.DataBaseConnection.getConnection;

public class Database {

    public static boolean existsByUsernameOrEmail(String username, String email) {
        String sql = "SELECT 1 FROM users WHERE username = ? OR email = ?";
        try (Connection conn = getConnection()) {
            if (conn == null) return false;
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, username);
                stmt.setString(2, email);
                try (ResultSet rs = stmt.executeQuery()) {
                    return rs.next();
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public static boolean add_Into(String username, String password, String email, String avatarUrl) {
        String sql = "INSERT INTO users (username, password, email, avatar_url) VALUES (?, ?, ?, ?)";
        try (Connection conn = getConnection()) {
            if (conn == null) return false;
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, username);
                stmt.setString(2, password);
                stmt.setString(3, email);
                stmt.setString(4, avatarUrl);
                return stmt.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public static void getIdAndAvatarUrl(String input) {
        UserSession session = UserSession.getInstance();
        String sql = "SELECT id, username, email, avatar_url FROM users WHERE username = ? OR email = ?";
        try (Connection conn = getConnection()) {
            if (conn == null) return;
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, input);
                stmt.setString(2, input);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        String id = rs.getString("id");
                        String username = rs.getString("username");
                        String email = rs.getString("email");
                        String avatarUrl = rs.getString("avatar_url");

                        session.setUserId(id);
                        session.setName(username);
                        session.setEmail(email);
                        session.setUrlAvatar(avatarUrl);

                        System.out.println("ID: " + id + ", Avatar URL: " + avatarUrl);
                    } else {
                        System.out.println("Không tìm thấy user với input: " + input);
                    }
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static boolean checkLogin(String input, String password) {
        String sql = "SELECT 1 FROM users WHERE (username = ? OR email = ?) AND password = ?";
        try (Connection conn = getConnection()) {
            if (conn == null) return false;
            try (PreparedStatement statement = conn.prepareStatement(sql)) {
                statement.setString(1, input);
                statement.setString(2, input);
                statement.setString(3, password);
                try (ResultSet rs = statement.executeQuery()) {
                    return rs.next();
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public static String getAvatarUrlById(String userId) {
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
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "";
    }

    public static String getEmailByUsername(String input) {
        String sql = "SELECT email FROM users WHERE username = ? OR email = ?";
        try (Connection conn = getConnection()) {
            if (conn == null) return "";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, input);
                stmt.setString(2, input);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        String email = rs.getString("email");
                        System.out.println("Email: " + email);
                        return email != null ? email : "";
                    } else {
                        System.out.println("Không tìm thấy user với input: " + input);
                    }
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "";
    }

    public static boolean updatePasswordByEmail(String email, String newPassword) {
        String sql = "UPDATE users SET password = ? WHERE email = ?";
        try (Connection conn = getConnection()) {
            if (conn == null) return false;
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, newPassword);
                stmt.setString(2, email);

                int rowsAffected = stmt.executeUpdate();
                if (rowsAffected > 0) {
                    System.out.println("Cập nhật mật khẩu thành công cho email: " + email);
                    return true;
                } else {
                    System.out.println("Không tìm thấy user với email: " + email);
                    return false;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}
