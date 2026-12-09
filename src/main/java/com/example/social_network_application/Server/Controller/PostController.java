package com.example.social_network_application.Server.Controller;

import com.example.social_network_application.Server.Model.Client;
import com.example.social_network_application.Server.Model.Comment;
import com.example.social_network_application.Server.Model.Post;
import com.example.social_network_application.Server.Repository.PostRepository;
import com.example.social_network_application.Util.Protocol;

import java.io.DataOutputStream;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class PostController {
    private final MessageController messageController;

    public PostController(MessageController messageController) {
        this.messageController = messageController;
    }

    private static String safeStr(String value) {
        return value != null ? value : "";
    }

    private void sendError(Client client, String errorMessage) {
        try {
            synchronized (client.getSendLock()) {
                DataOutputStream out = client.getOutputStream();
                out.writeUTF(Protocol.ERROR);
                out.writeUTF(safeStr(errorMessage));
                out.flush();
            }
        } catch (IOException e) {
            System.err.println("[MÁY CHỦ] Lỗi gửi thông báo ERROR: " + e.getMessage());
        }
    }

    private void sendPostList(Client client, String responseType, List<Post> posts) throws IOException {
        synchronized (client.getSendLock()) {
            DataOutputStream out = client.getOutputStream();
            out.writeUTF(responseType);
            out.writeInt(posts.size());
            for (Post post : posts) {
                out.writeUTF(safeStr(post.getId()));
                out.writeUTF(safeStr(post.getUserId()));
                out.writeUTF(safeStr(post.getUsername()));
                out.writeUTF(safeStr(post.getAvatarUrl()));
                out.writeUTF(safeStr(post.getContent()));
                out.writeUTF(safeStr(post.getImageUrl()));
                out.writeUTF(safeStr(post.getCreatedAt()));
                List<Comment> comments = post.getComments();
                out.writeInt(comments.size());
                for (Comment c : comments) {
                    out.writeUTF(safeStr(c.getId()));
                    out.writeUTF(safeStr(c.getUsername()));
                    out.writeUTF(safeStr(c.getAvatarUrl()));
                    out.writeUTF(safeStr(c.getContent()));
                    out.writeUTF(safeStr(c.getCreatedAt()));
                }
            }
            out.flush();
        }
    }

    public void handleGetAllPosts(Client client) {
        try {
            List<Post> posts = PostRepository.getAllPosts();
            sendPostList(client, Protocol.POST, posts);
        } catch (SQLException e) {
            sendError(client, "Lỗi truy vấn bài viết: " + e.getMessage());
            e.printStackTrace();
        } catch (IOException e) {
            System.err.println("[MÁY CHỦ] Lỗi gửi bài viết: " + e.getMessage());
        }
    }

    public void handleGetUserPosts(Client client, String userId) {
        try {
            List<Post> posts = PostRepository.getAllPostsByUserId(userId);
            sendPostList(client, Protocol.POST_TCN, posts);
        } catch (SQLException e) {
            sendError(client, "Lỗi truy vấn bài viết: " + e.getMessage());
            e.printStackTrace();
        } catch (IOException e) {
            System.err.println("[MÁY CHỦ] Lỗi gửi bài viết: " + e.getMessage());
        }
    }

    public void handleAddPost(String userId, String content, String imageUrl) {
        PostRepository.addPost(userId, content, imageUrl);
    }

    public void handleAddComment(Client client, String postId, String commentContent) {
        try {
            Comment saved = PostRepository.addComment(postId, client.getId(), commentContent);
            if (saved != null) {
                messageController.handleBroadcastComment(saved);
            }
        } catch (SQLException e) {
            sendError(client, "Lỗi lưu bình luận: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public void handleEditPost(Client client, String postId, String newContent, String newImageUrl) {
        try {
            if (PostRepository.updatePost(postId, client.getId(), newContent, newImageUrl)) {
                messageController.handleBroadcastPostEdited(postId, newContent, newImageUrl);
            }
        } catch (SQLException e) {
            sendError(client, "Lỗi cập nhật bài viết: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public void handleDeletePost(Client client, String postId) {
        try {
            if (PostRepository.deletePost(postId, client.getId())) {
                messageController.handleBroadcastPostDeleted(postId);
            }
        } catch (SQLException e) {
            sendError(client, "Lỗi xóa bài viết: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
