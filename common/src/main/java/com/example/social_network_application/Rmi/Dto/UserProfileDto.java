package com.example.social_network_application.Rmi.Dto;

import java.io.Serial;
import java.io.Serializable;

public record UserProfileDto(
        String userId,
        String username,
        String email,
        String avatarUrl,
        String displayName,
        String bio,
        String phone,
        String location,
        boolean showEmail,
        boolean showBio,
        boolean showPhone,
        boolean showLocation) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
