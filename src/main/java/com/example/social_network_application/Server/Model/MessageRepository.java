package com.example.social_network_application.Server.Model;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

import static com.example.social_network_application.Database.DataBaseConnection.getConnection;

public class MessageRepository {
    private static volatile boolean fileNameColumnChecked = false;
    private static volatile boolean commentsTableChecked = false;

    private static void ensureCommentsTable(Connection conn) throws SQLException {
        if (commentsTableChecked) return;
        synchronized (MessageRepository.class) {
            if (commentsTableChecked) return;
            String ddl = "CREATE TABLE IF NOT EXISTS comments (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY, " +
                    "post_id INT NOT NULL, " +
                    "user_id INT NOT NULL, " +
                    "content TEXT NOT NULL, " +
                    "created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, " +
                    "INDEX idx_comments_post (post_id, created_at), " +
                    "CONSTRAINT fk_comments_post FOREIGN KEY (post_id) REFERENCES posts(id) ON DELETE CASCADE, " +
                    "CONSTRAINT fk_comments_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci";
            try (Statement st = conn.createStatement()) {
                st.executeUpdate(ddl);
            }
            commentsTableChecked = true;
        }
    }

    private static void ensureFileNameColumn(Connection conn) throws SQLException {
        if (fileNameColumnChecked) return;
        synchronized (MessageRepository.class) {
            if (fileNameColumnChecked) return;
            DatabaseMetaData md = conn.getMetaData();
            try (ResultSet rs = md.getColumns(conn.getCatalog(), null, "messages", "file_name")) {
                if (!rs.next()) {
                    try (Statement st = conn.createStatement()) {
                        st.executeUpdate("ALTER TABLE messages ADD COLUMN file_name VARCHAR(255) DEFAULT NULL");
                    }
                }
            }
            fileNameColumnChecked = true;
        }
    }

    public void saveMessage(Message message) throws SQLException {
        String query = "INSERT INTO messages (sender_id, receiver_id, content, type, file_name) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Không thể kết nối cơ sở dữ liệu.");
            ensureFileNameColumn(conn);
            try (PreparedStatement stmt = conn.prepareStatement(query)) {
                stmt.setString(1, message.getSenderId());
                stmt.setString(2, message.getReceiverId());
                stmt.setBytes(3, message.getContent());
                stmt.setString(4, message.getType());
                if (message.getFileName() != null && !message.getFileName().isEmpty()) {
                    stmt.setString(5, message.getFileName());
                } else {
                    stmt.setNull(5, Types.VARCHAR);
                }
                stmt.executeUpdate();
            }
        }
    }

    public List<Message> getMessages(String senderId, String receiverId) throws SQLException {
        String query = "SELECT m.sender_id, m.receiver_id, m.content, m.type, m.file_name, m.timestamp " +
                "FROM messages m " +
                "WHERE (m.sender_id = ? AND m.receiver_id = ?) " +
                "   OR (m.sender_id = ? AND m.receiver_id = ?) " +
                "ORDER BY m.timestamp ASC, m.id ASC";
        List<Message> messages = new ArrayList<>();
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Không thể kết nối cơ sở dữ liệu.");
            ensureFileNameColumn(conn);
            try (PreparedStatement stmt = conn.prepareStatement(query)) {
                stmt.setString(1, senderId);
                stmt.setString(2, receiverId);
                stmt.setString(3, receiverId);
                stmt.setString(4, senderId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        Message msg = new Message();
                        msg.setSenderId(rs.getString("sender_id"));
                        msg.setReceiverId(rs.getString("receiver_id"));
                        msg.setContent(rs.getBytes("content"));
                        msg.setType(rs.getString("type"));
                        msg.setFileName(rs.getString("file_name"));
                        msg.setTimestamp(rs.getTimestamp("timestamp"));
                        messages.add(msg);
                    }
                }
            }
        }
        return messages;
    }

    public static List<Post> getAllPosts() throws SQLException {
        List<Post> posts = new ArrayList<>();
        String sql = "SELECT p.id AS post_id, p.user_id, u.username, u.avatar_url, p.content, p.image_url, p.created_at " +
                "FROM posts p LEFT JOIN users u ON p.user_id = u.id ORDER BY p.created_at DESC, p.id DESC";
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Không thể kết nối cơ sở dữ liệu.");
            ensureCommentsTable(conn);
            try (PreparedStatement statement = conn.prepareStatement(sql);
                 ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    String id = String.valueOf(rs.getInt("post_id"));
                    String authorId = String.valueOf(rs.getInt("user_id"));
                    String name = rs.getString("username") != null ? rs.getString("username") : "Unknown User";
                    String avtUrl = rs.getString("avatar_url") != null ? rs.getString("avatar_url") : "";
                    String content = rs.getString("content") != null ? rs.getString("content") : "";
                    String imageUrl = rs.getString("image_url") != null ? rs.getString("image_url") : "";
                    Timestamp ts = rs.getTimestamp("created_at");
                    String thoiGian = ts != null ? ts.toString() : "";
                    Post post = new Post(id, authorId, name, avtUrl, content, imageUrl, thoiGian);
                    post.setComments(getCommentsByPostId(conn, id));
                    posts.add(post);
                }
                System.out.println("[SERVER] Truy xuất " + posts.size() + " bài viết từ SQL");
            }
        } catch (SQLException e) {
            System.err.println("Lỗi truy vấn cơ sở dữ liệu: " + e.getMessage());
            throw e;
        }
        return posts;
    }

    public static List<Post> getAllPostsByUserId(String userId) throws SQLException {
        List<Post> posts = new ArrayList<>();
        String sql = "SELECT p.id AS post_id, p.user_id, u.username, u.avatar_url, p.content, p.image_url, p.created_at " +
                "FROM posts p LEFT JOIN users u ON p.user_id = u.id " +
                "WHERE p.user_id = ? " +
                "ORDER BY p.created_at DESC, p.id DESC";
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Không thể kết nối cơ sở dữ liệu.");
            ensureCommentsTable(conn);
            try (PreparedStatement statement = conn.prepareStatement(sql)) {
                statement.setInt(1, Integer.parseInt(userId));
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        String id = String.valueOf(rs.getInt("post_id"));
                        String authorId = String.valueOf(rs.getInt("user_id"));
                        String name = rs.getString("username") != null ? rs.getString("username") : "Unknown User";
                        String avtUrl = rs.getString("avatar_url") != null ? rs.getString("avatar_url") : "";
                        String content = rs.getString("content") != null ? rs.getString("content") : "";
                        String imageUrl = rs.getString("image_url") != null ? rs.getString("image_url") : "";
                        Timestamp ts = rs.getTimestamp("created_at");
                        String thoiGian = ts != null ? ts.toString() : "";
                        Post post = new Post(id, authorId, name, avtUrl, content, imageUrl, thoiGian);
                        post.setComments(getCommentsByPostId(conn, id));
                        posts.add(post);
                    }
                }
                System.out.println("[SERVER] Truy xuất " + posts.size() + " bài viết của user_id = " + userId);
            }
        } catch (SQLException e) {
            System.err.println("Lỗi truy vấn cơ sở dữ liệu: " + e.getMessage());
            throw e;
        }
        return posts;
    }

    public static boolean updatePost(String postId, String userId, String newContent, String newImageUrl) throws SQLException {
        if (postId == null || userId == null || newContent == null || newContent.trim().isEmpty()) {
            return false;
        }
        String sql = "UPDATE posts SET content = ?, image_url = ? WHERE id = ? AND user_id = ?";
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Không thể kết nối cơ sở dữ liệu.");
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, newContent.trim());
                if (newImageUrl != null && !newImageUrl.trim().isEmpty()) {
                    stmt.setString(2, newImageUrl.trim());
                } else {
                    stmt.setNull(2, Types.VARCHAR);
                }
                stmt.setInt(3, Integer.parseInt(postId.trim()));
                stmt.setInt(4, Integer.parseInt(userId.trim()));
                return stmt.executeUpdate() > 0;
            }
        }
    }

    public static boolean deletePost(String postId, String userId) throws SQLException {
        if (postId == null || userId == null) {
            return false;
        }
        String sql = "DELETE FROM posts WHERE id = ? AND user_id = ?";
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Không thể kết nối cơ sở dữ liệu.");
            ensureCommentsTable(conn);
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, Integer.parseInt(postId.trim()));
                stmt.setInt(2, Integer.parseInt(userId.trim()));
                return stmt.executeUpdate() > 0;
            }
        }
    }

    public static List<Comment> getCommentsByPostId(String postId) throws SQLException {
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Không thể kết nối cơ sở dữ liệu.");
            ensureCommentsTable(conn);
            return getCommentsByPostId(conn, postId);
        }
    }

    private static List<Comment> getCommentsByPostId(Connection conn, String postId) throws SQLException {
        List<Comment> comments = new ArrayList<>();
        String sql = "SELECT c.id, c.post_id, c.user_id, u.username, u.avatar_url, c.content, c.created_at " +
                "FROM comments c LEFT JOIN users u ON c.user_id = u.id " +
                "WHERE c.post_id = ? " +
                "ORDER BY c.created_at ASC, c.id ASC";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, Integer.parseInt(postId));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("created_at");
                    comments.add(new Comment(
                            String.valueOf(rs.getInt("id")),
                            String.valueOf(rs.getInt("post_id")),
                            String.valueOf(rs.getInt("user_id")),
                            rs.getString("username") != null ? rs.getString("username") : "Unknown User",
                            rs.getString("avatar_url") != null ? rs.getString("avatar_url") : "",
                            rs.getString("content") != null ? rs.getString("content") : "",
                            ts != null ? ts.toString() : ""
                    ));
                }
            }
        }
        return comments;
    }

    public static Comment addComment(String postId, String userId, String content) throws SQLException {
        if (postId == null || postId.trim().isEmpty() || userId == null || content == null || content.trim().isEmpty()) {
            return null;
        }
        String insertSql = "INSERT INTO comments (post_id, user_id, content, created_at) VALUES (?, ?, ?, NOW())";
        String selectSql = "SELECT c.id, c.post_id, c.user_id, u.username, u.avatar_url, c.content, c.created_at " +
                "FROM comments c LEFT JOIN users u ON c.user_id = u.id WHERE c.id = ?";
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Không thể kết nối cơ sở dữ liệu.");
            ensureCommentsTable(conn);
            int newId = -1;
            try (PreparedStatement stmt = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                stmt.setInt(1, Integer.parseInt(postId.trim()));
                stmt.setInt(2, Integer.parseInt(userId.trim()));
                stmt.setString(3, content.trim());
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
                            Timestamp ts = rs.getTimestamp("created_at");
                            return new Comment(
                                    String.valueOf(rs.getInt("id")),
                                    String.valueOf(rs.getInt("post_id")),
                                    String.valueOf(rs.getInt("user_id")),
                                    rs.getString("username") != null ? rs.getString("username") : "Unknown User",
                                    rs.getString("avatar_url") != null ? rs.getString("avatar_url") : "",
                                    rs.getString("content") != null ? rs.getString("content") : "",
                                    ts != null ? ts.toString() : ""
                            );
                        }
                    }
                }
            }
        }
        return null;
    }

    public static void addPost(String userId, String content, String imageUrl) {
        String sql = "INSERT INTO posts (user_id, content, image_url, created_at) VALUES (?, ?, ?, NOW())";
        try (Connection conn = getConnection()) {
            if (conn == null) return;
            try (PreparedStatement statement = conn.prepareStatement(sql)) {
                statement.setString(1, userId);
                statement.setString(2, content);
                if (imageUrl != null && !imageUrl.trim().isEmpty()) {
                    statement.setString(3, imageUrl);
                } else {
                    statement.setNull(3, Types.VARCHAR);
                }
                int rowsAffected = statement.executeUpdate();
                if (rowsAffected > 0) {
                    System.out.println("Đã thêm bài viết thành công cho user_id: " + userId);
                } else {
                    System.err.println("Không có hàng nào được thêm vào bảng posts.");
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi khi thêm bài viết vào cơ sở dữ liệu: " + e.getMessage());
        }
    }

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
