package com.example.social_network_application.Rmi.Dto;

import java.io.Serial;
import java.io.Serializable;

public record MediaUploadResponseDto(
        boolean ok,
        String code,
        String message,
        String mediaId) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
