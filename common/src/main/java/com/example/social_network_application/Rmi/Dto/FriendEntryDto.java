package com.example.social_network_application.Rmi.Dto;

import java.io.Serial;
import java.io.Serializable;

public record FriendEntryDto(
        String id,
        String name,
        String avatarUrl,
        boolean online) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
