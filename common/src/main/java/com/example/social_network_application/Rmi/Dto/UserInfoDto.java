package com.example.social_network_application.Rmi.Dto;

import java.io.Serial;
import java.io.Serializable;

public record UserInfoDto(String id, String username, String email, String avatarUrl) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
