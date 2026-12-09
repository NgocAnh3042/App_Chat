package com.example.social_network_application.Server.Model;

import java.util.ArrayList;
import java.util.List;

public class Post {
    private String id;
    private String userId;
    private String username;
    private String avatarUrl;
    private String content;
    private String imageUrl;
    private String createdAt;
    private List<Comment> comments = new ArrayList<>();

    public Post(String id, String username, String avatarUrl, String content, String imageUrl, String createdAt) {
        this(id, "", username, avatarUrl, content, imageUrl, createdAt);
    }

    public Post(String id, String userId, String username, String avatarUrl, String content, String imageUrl, String createdAt) {
        this.id = id;
        this.userId = userId;
        this.username = username;
        this.avatarUrl = avatarUrl;
        this.content = content;
        this.imageUrl = imageUrl;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getUserId() { return userId != null ? userId : ""; }
    public String getUsername() { return username; }
    public String getAvatarUrl() { return avatarUrl; }
    public String getContent() { return content; }
    public String getImageUrl() { return imageUrl; }
    public String getCreatedAt() { return createdAt; }
    public List<Comment> getComments() { return comments; }
    public void setComments(List<Comment> comments) {
        this.comments = comments != null ? comments : new ArrayList<>();
    }
}
