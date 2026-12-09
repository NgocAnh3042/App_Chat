package com.example.social_network_application.Server.Model;

public class Comment {
    private final String id;
    private final String postId;
    private final String userId;
    private final String username;
    private final String avatarUrl;
    private final String content;
    private final String createdAt;

    public Comment(String id, String postId, String userId, String username, String avatarUrl, String content, String createdAt) {
        this.id = id != null ? id : "";
        this.postId = postId != null ? postId : "";
        this.userId = userId != null ? userId : "";
        this.username = username != null ? username : "";
        this.avatarUrl = avatarUrl != null ? avatarUrl : "";
        this.content = content != null ? content : "";
        this.createdAt = createdAt != null ? createdAt : "";
    }

    public String getId() { return id; }
    public String getPostId() { return postId; }
    public String getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getAvatarUrl() { return avatarUrl; }
    public String getContent() { return content; }
    public String getCreatedAt() { return createdAt; }
}
