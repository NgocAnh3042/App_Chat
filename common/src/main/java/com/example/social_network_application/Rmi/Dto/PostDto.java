package com.example.social_network_application.Rmi.Dto;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

public record PostDto(
        String postId,
        String authorId,
        String username,
        String avatarUrl,
        String content,
        String picture,
        String createdAt,
        List<CommentDto> comments) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public PostDto {
        comments = comments != null ? List.copyOf(comments) : List.of();
    }
}
