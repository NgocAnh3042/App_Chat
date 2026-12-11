package com.example.social_network_application.Server.Model;

import com.example.social_network_application.Server.Repository.ChatMessageRepository;
import com.example.social_network_application.Server.Repository.FriendRepository;
import com.example.social_network_application.Server.Repository.PostRepository;

import java.sql.SQLException;
import java.util.List;

/**
 * Facade giữ nguyên toàn bộ public API cũ, ủy quyền sang các repository theo domain.
 */
public class MessageRepository {
    private final ChatMessageRepository chatMessageRepository = new ChatMessageRepository();

    public void saveMessage(Message message) throws SQLException {
        chatMessageRepository.saveMessage(message);
    }

    public List<Message> getMessages(String senderId, String receiverId) throws SQLException {
        return chatMessageRepository.getMessages(senderId, receiverId);
    }

    public static List<Post> getAllPosts() throws SQLException {
        return PostRepository.getAllPosts();
    }

    public static List<Post> getAllPostsByUserId(String userId) throws SQLException {
        return PostRepository.getAllPostsByUserId(userId);
    }

    public static boolean updatePost(String postId, String userId, String newContent, String newImageUrl) throws SQLException {
        return PostRepository.updatePost(postId, userId, newContent, newImageUrl);
    }

    public static boolean deletePost(String postId, String userId) throws SQLException {
        return PostRepository.deletePost(postId, userId);
    }

    public static List<Comment> getCommentsByPostId(String postId) throws SQLException {
        return PostRepository.getCommentsByPostId(postId);
    }

    public static Comment addComment(String postId, String userId, String content) throws SQLException {
        return PostRepository.addComment(postId, userId, content);
    }

    public static boolean addPost(String userId, String content, String imageUrl) throws SQLException {
        return PostRepository.addPost(userId, content, imageUrl);
    }

    public static String getUsernameById(String userId) throws SQLException {
        return FriendRepository.getUsernameById(userId);
    }

    public static String getAvatarUrlById(String userId) throws SQLException {
        return FriendRepository.getAvatarUrlById(userId);
    }

    public static boolean addFriendRequest(String userId, String targetId) throws SQLException {
        return FriendRepository.addFriendRequest(userId, targetId);
    }

    public static boolean acceptFriendRequest(String userId, String requesterId) throws SQLException {
        return FriendRepository.acceptFriendRequest(userId, requesterId);
    }

    public static boolean rejectFriendRequest(String userId, String requesterId) throws SQLException {
        return FriendRepository.rejectFriendRequest(userId, requesterId);
    }

    public static boolean cancelFriendRequest(String userId, String targetId) throws SQLException {
        return FriendRepository.cancelFriendRequest(userId, targetId);
    }

    public static List<Client> getFriendRequests(String userId) throws SQLException {
        return FriendRepository.getFriendRequests(userId);
    }

    public static List<Client> getSentFriendRequests(String userId) throws SQLException {
        return FriendRepository.getSentFriendRequests(userId);
    }

    public static List<Client> getFriends(String userId) throws SQLException {
        return FriendRepository.getFriends(userId);
    }

    public static List<Client> searchUsers(String query, String excludeUserId) throws SQLException {
        return FriendRepository.searchUsers(query, excludeUserId);
    }

    public static List<Client> getSuggestedFriends(String userId) throws SQLException {
        return FriendRepository.getSuggestedFriends(userId);
    }

    public static boolean removeFriend(String userId, String friendId) throws SQLException {
        return FriendRepository.removeFriend(userId, friendId);
    }
}
