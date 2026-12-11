package com.example.social_network_application.Server.Repository;

import com.example.social_network_application.Database.DataBaseConnection;
import com.example.social_network_application.Server.Model.Comment;
import com.example.social_network_application.Server.Model.Post;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class PostRepository {

    public record CommentMeta(String commentId, String postId, String commentAuthorId, String postAuthorId, boolean hidden) {}

    public enum ActionOutcome {
        OK,
        NOT_FOUND,
        FORBIDDEN,
        INVALID_INPUT
    }

    public record CommentActionResult(ActionOutcome outcome, CommentMeta meta) {}

    private static volatile boolean commentsTableChecked = false;

    private static void ensureCommentsTable(Connection conn) throws SQLException {
        if (commentsTableChecked) return;
        synchronized (PostRepository.class) {
            if (commentsTableChecked) return;
            String ddl = "CREATE TABLE IF NOT EXISTS comments (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY, " +
                    "post_id INT NOT NULL, " +
                    "user_id INT NOT NULL, " +
                    "content TEXT NOT NULL, " +
                    "is_hidden TINYINT(1) NOT NULL DEFAULT 0, " +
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

    private static String displayNameOrUsername(ResultSet rs) throws SQLException {
        String displayName = rs.getString("display_name");
        if (displayName != null && !displayName.trim().isEmpty()) {
            return displayName.trim();
        }
        String username = rs.getString("username");
        return username != null && !username.trim().isEmpty() ? username : "Người dùng";
    }

    public static List<Post> getAllPosts() throws SQLException {
        List<Post> posts = new ArrayList<>();
        String sql = "SELECT p.id AS post_id, p.user_id, u.username, u.display_name, u.avatar_url, p.content, p.image_url, p.created_at " +
                "FROM posts p LEFT JOIN users u ON p.user_id = u.id ORDER BY p.created_at DESC, p.id DESC";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow()) {
            ensureCommentsTable(conn);
            try (PreparedStatement statement = conn.prepareStatement(sql);
                 ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    String id = String.valueOf(rs.getInt("post_id"));
                    String authorId = String.valueOf(rs.getInt("user_id"));
                    String name = displayNameOrUsername(rs);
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
        }
        return posts;
    }

    public static List<Post> getAllPostsByUserId(String userId) throws SQLException {
        int uid = parsePositiveInt(userId);
        if (uid <= 0) {
            return List.of();
        }
        List<Post> posts = new ArrayList<>();
        String sql = "SELECT p.id AS post_id, p.user_id, u.username, u.display_name, u.avatar_url, p.content, p.image_url, p.created_at " +
                "FROM posts p LEFT JOIN users u ON p.user_id = u.id " +
                "WHERE p.user_id = ? " +
                "ORDER BY p.created_at DESC, p.id DESC";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow()) {
            ensureCommentsTable(conn);
            try (PreparedStatement statement = conn.prepareStatement(sql)) {
                statement.setInt(1, uid);
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        String id = String.valueOf(rs.getInt("post_id"));
                        String authorId = String.valueOf(rs.getInt("user_id"));
                        String name = displayNameOrUsername(rs);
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
            }
        }
        return posts;
    }

    public static String getPostAuthorId(String postId) throws SQLException {
        int pid = parsePositiveInt(postId);
        if (pid <= 0) {
            return null;
        }
        String sql = "SELECT user_id FROM posts WHERE id = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, pid);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return String.valueOf(rs.getInt("user_id"));
                }
            }
        }
        return null;
    }

    public static boolean addPost(String userId, String content, String imageUrl) throws SQLException {
        int uid = parsePositiveInt(userId);
        if (uid <= 0 || content == null || content.trim().isEmpty()) {
            return false;
        }
        String sql = "INSERT INTO posts (user_id, content, image_url, created_at) VALUES (?, ?, ?, NOW())";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement statement = conn.prepareStatement(sql)) {
            statement.setInt(1, uid);
            statement.setString(2, content.trim());
            if (imageUrl != null && !imageUrl.trim().isEmpty()) {
                statement.setString(3, imageUrl.trim());
            } else {
                statement.setNull(3, Types.VARCHAR);
            }
            return statement.executeUpdate() > 0;
        }
    }

    public static boolean updatePost(String postId, String userId, String newContent, String newImageUrl) throws SQLException {
        int pid = parsePositiveInt(postId);
        int uid = parsePositiveInt(userId);
        if (pid <= 0 || uid <= 0 || newContent == null || newContent.trim().isEmpty()) {
            return false;
        }
        String sql = "UPDATE posts SET content = ?, image_url = ? WHERE id = ? AND user_id = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, newContent.trim());
            if (newImageUrl != null && !newImageUrl.trim().isEmpty()) {
                stmt.setString(2, newImageUrl.trim());
            } else {
                stmt.setNull(2, Types.VARCHAR);
            }
            stmt.setInt(3, pid);
            stmt.setInt(4, uid);
            return stmt.executeUpdate() > 0;
        }
    }

    public static boolean deletePost(String postId, String userId) throws SQLException {
        int pid = parsePositiveInt(postId);
        int uid = parsePositiveInt(userId);
        if (pid <= 0 || uid <= 0) {
            return false;
        }
        String sql = "DELETE FROM posts WHERE id = ? AND user_id = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow()) {
            ensureCommentsTable(conn);
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, pid);
                stmt.setInt(2, uid);
                return stmt.executeUpdate() > 0;
            }
        }
    }

    public static List<Comment> getCommentsByPostId(String postId) throws SQLException {
        try (Connection conn = DataBaseConnection.getConnectionOrThrow()) {
            ensureCommentsTable(conn);
            return getCommentsByPostId(conn, postId);
        }
    }

    private static List<Comment> getCommentsByPostId(Connection conn, String postId) throws SQLException {
        int pid = parsePositiveInt(postId);
        if (pid <= 0) {
            return List.of();
        }
        List<Comment> comments = new ArrayList<>();
        String sql = "SELECT c.id, c.post_id, c.user_id, u.username, u.display_name, u.avatar_url, c.content, c.is_hidden, c.created_at " +
                "FROM comments c LEFT JOIN users u ON c.user_id = u.id " +
                "WHERE c.post_id = ? " +
                "ORDER BY c.created_at ASC, c.id ASC";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, pid);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("created_at");
                    comments.add(new Comment(
                            String.valueOf(rs.getInt("id")),
                            String.valueOf(rs.getInt("post_id")),
                            String.valueOf(rs.getInt("user_id")),
                            displayNameOrUsername(rs),
                            rs.getString("avatar_url") != null ? rs.getString("avatar_url") : "",
                            rs.getString("content") != null ? rs.getString("content") : "",
                            ts != null ? ts.toString() : "",
                            rs.getBoolean("is_hidden")
                    ));
                }
            }
        }
        return comments;
    }

    public static Comment addComment(String postId, String userId, String content) throws SQLException {
        int pid = parsePositiveInt(postId);
        int uid = parsePositiveInt(userId);
        if (pid <= 0 || uid <= 0 || content == null || content.trim().isEmpty()) {
            return null;
        }
        String insertSql = "INSERT INTO comments (post_id, user_id, content, is_hidden, created_at) VALUES (?, ?, ?, 0, NOW())";
        String selectSql = "SELECT c.id, c.post_id, c.user_id, u.username, u.display_name, u.avatar_url, c.content, c.is_hidden, c.created_at " +
                "FROM comments c LEFT JOIN users u ON c.user_id = u.id WHERE c.id = ?";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow()) {
            ensureCommentsTable(conn);
            int newId = -1;
            try (PreparedStatement stmt = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                stmt.setInt(1, pid);
                stmt.setInt(2, uid);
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
                                    displayNameOrUsername(rs),
                                    rs.getString("avatar_url") != null ? rs.getString("avatar_url") : "",
                                    rs.getString("content") != null ? rs.getString("content") : "",
                                    ts != null ? ts.toString() : "",
                                    rs.getBoolean("is_hidden")
                            );
                        }
                    }
                }
            }
        }
        return null;
    }

    public static CommentMeta getCommentMeta(Connection conn, String commentId) throws SQLException {
        int cid = parsePositiveInt(commentId);
        if (cid <= 0) {
            return null;
        }
        String sql = "SELECT c.id, c.post_id, c.user_id AS comment_user_id, p.user_id AS post_user_id, c.is_hidden " +
                "FROM comments c JOIN posts p ON c.post_id = p.id WHERE c.id = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, cid);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new CommentMeta(
                            String.valueOf(rs.getInt("id")),
                            String.valueOf(rs.getInt("post_id")),
                            String.valueOf(rs.getInt("comment_user_id")),
                            String.valueOf(rs.getInt("post_user_id")),
                            rs.getBoolean("is_hidden")
                    );
                }
            }
        }
        return null;
    }

    /**
     * Chỉ tác giả của bình luận mới được chỉnh sửa nội dung bình luận của mình.
     */
    public static CommentActionResult editComment(String commentId, String callerUserId, String newContent) throws SQLException {
        int cid = parsePositiveInt(commentId);
        int uid = parsePositiveInt(callerUserId);
        if (cid <= 0 || uid <= 0 || newContent == null || newContent.trim().isEmpty()) {
            return new CommentActionResult(ActionOutcome.INVALID_INPUT, null);
        }
        try (Connection conn = DataBaseConnection.getConnectionOrThrow()) {
            ensureCommentsTable(conn);
            CommentMeta meta = getCommentMeta(conn, commentId);
            if (meta == null) {
                return new CommentActionResult(ActionOutcome.NOT_FOUND, null);
            }
            if (!meta.commentAuthorId().equals(String.valueOf(uid))) {
                return new CommentActionResult(ActionOutcome.FORBIDDEN, meta);
            }
            String sql = "UPDATE comments SET content = ? WHERE id = ? AND user_id = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, newContent.trim());
                stmt.setInt(2, cid);
                stmt.setInt(3, uid);
                if (stmt.executeUpdate() > 0) {
                    return new CommentActionResult(ActionOutcome.OK, meta);
                }
            }
        }
        return new CommentActionResult(ActionOutcome.NOT_FOUND, null);
    }

    /**
     * Tác giả bình luận hoặc chủ bài viết mới có quyền xóa bình luận.
     */
    public static CommentActionResult deleteComment(String commentId, String callerUserId) throws SQLException {
        int cid = parsePositiveInt(commentId);
        int uid = parsePositiveInt(callerUserId);
        if (cid <= 0 || uid <= 0) {
            return new CommentActionResult(ActionOutcome.INVALID_INPUT, null);
        }
        try (Connection conn = DataBaseConnection.getConnectionOrThrow()) {
            ensureCommentsTable(conn);
            CommentMeta meta = getCommentMeta(conn, commentId);
            if (meta == null) {
                return new CommentActionResult(ActionOutcome.NOT_FOUND, null);
            }
            String callerStr = String.valueOf(uid);
            if (!callerStr.equals(meta.commentAuthorId()) && !callerStr.equals(meta.postAuthorId())) {
                return new CommentActionResult(ActionOutcome.FORBIDDEN, meta);
            }
            String sql = "DELETE FROM comments WHERE id = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, cid);
                if (stmt.executeUpdate() > 0) {
                    return new CommentActionResult(ActionOutcome.OK, meta);
                }
            }
        }
        return new CommentActionResult(ActionOutcome.NOT_FOUND, null);
    }

    /**
     * Chỉ chủ bài viết mới có quyền ẩn hoặc hiện bình luận trong bài viết của mình.
     */
    public static CommentActionResult setCommentHidden(String commentId, String callerUserId, boolean hidden) throws SQLException {
        int cid = parsePositiveInt(commentId);
        int uid = parsePositiveInt(callerUserId);
        if (cid <= 0 || uid <= 0) {
            return new CommentActionResult(ActionOutcome.INVALID_INPUT, null);
        }
        try (Connection conn = DataBaseConnection.getConnectionOrThrow()) {
            ensureCommentsTable(conn);
            CommentMeta meta = getCommentMeta(conn, commentId);
            if (meta == null) {
                return new CommentActionResult(ActionOutcome.NOT_FOUND, null);
            }
            if (!String.valueOf(uid).equals(meta.postAuthorId())) {
                return new CommentActionResult(ActionOutcome.FORBIDDEN, meta);
            }
            String sql = "UPDATE comments SET is_hidden = ? WHERE id = ?";
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setBoolean(1, hidden);
                stmt.setInt(2, cid);
                if (stmt.executeUpdate() > 0) {
                    CommentMeta updated = new CommentMeta(
                            meta.commentId(), meta.postId(), meta.commentAuthorId(), meta.postAuthorId(), hidden
                    );
                    return new CommentActionResult(ActionOutcome.OK, updated);
                }
            }
        }
        return new CommentActionResult(ActionOutcome.NOT_FOUND, null);
    }
}
