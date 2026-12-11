package com.example.social_network_application.Rmi.Dto;

import java.io.Serial;
import java.io.Serializable;

public record CommentDto(
        String id,
        String postId,
        String userId,
        String username,
        String avatarUrl,
        String content,
        String createdAt,
        boolean hidden) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public CommentDto(
            String id,
            String postId,
            String userId,
            String username,
            String avatarUrl,
            String content,
            String createdAt) {
        this(id, postId, userId, username, avatarUrl, content, createdAt, false);
    }
}
