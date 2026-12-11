package com.example.social_network_application.Rmi.Dto;

import java.io.Serial;
import java.io.Serializable;

public record NotificationDto(
        String id,
        String actorId,
        String actorName,
        String actorAvatarUrl,
        String type,
        String referenceId,
        String message,
        boolean read,
        String createdAt) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
