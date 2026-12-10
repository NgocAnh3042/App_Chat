package com.example.social_network_application.Rmi.Dto;

import java.io.Serial;
import java.io.Serializable;

public record HistoryMessageDto(
        String senderId,
        String msgType,
        byte[] content,
        String fileName) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
