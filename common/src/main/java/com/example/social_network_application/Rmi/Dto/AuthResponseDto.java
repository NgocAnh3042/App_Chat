package com.example.social_network_application.Rmi.Dto;

import java.io.Serial;
import java.io.Serializable;

public record AuthResponseDto(
        boolean ok,
        String code,
        String message,
        UserInfoDto user,
        String sessionToken,
        String email,
        boolean exists) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
