package com.example.social_network_application.Util;

public class Constants {
    public static final String DEFAULT_HOST = "localhost";
    public static final int PORT = 1234;
    public static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB

    public static final double HOME_POST_IMAGE_WIDTH = 640.0;
    public static final double PROFILE_POST_IMAGE_WIDTH = 320.0;

    public static final int DEFAULT_AUDIO_SAMPLE_RATE = 44100;
    public static final int DEFAULT_AUDIO_SAMPLE_BITS = 16;
    public static final int DEFAULT_AUDIO_CHANNELS = 1;

    // Cấu hình xác thực & bảo vệ socket
    public static final int AUTH_CONNECT_TIMEOUT_MS = 5_000;
    public static final int AUTH_READ_TIMEOUT_MS = 10_000;
    public static final int AUTH_MAIL_READ_TIMEOUT_MS = 20_000;
    public static final int AUTH_SERVER_SOCKET_TIMEOUT_MS = 10_000;
    public static final int MAX_AUTH_FIELD_BYTES = 1024;
    public static final int MAX_AUTH_AVATAR_BYTES = 2048;
    public static final long OTP_EXPIRY_MILLIS = 5 * 60 * 1000L;
    public static final int AUTH_RATE_LIMIT_MAX_FAILURES = 5;
    public static final long AUTH_RATE_LIMIT_WINDOW_MS = 60_000L;
    public static final long AUTH_RATE_LIMIT_BLOCK_MS = 60_000L;

    // Cấu hình media (ảnh avatar & bài viết lưu trên Server)
    public static final long MAX_MEDIA_IMAGE_SIZE = 5 * 1024 * 1024L; // 5MB
    public static final int MEDIA_CONNECT_TIMEOUT_MS = 5_000;
    public static final int MEDIA_READ_TIMEOUT_MS = 15_000;
    public static final int MEDIA_SERVER_SOCKET_TIMEOUT_MS = 15_000;
    public static final int MAX_CONCURRENT_MEDIA_REQUESTS = 16;
    public static final int MEDIA_UPLOAD_RATE_LIMIT_PER_MIN = 30;
    public static final int MEDIA_DOWNLOAD_RATE_LIMIT_PER_MIN = 180;

    // Cấu hình Java RMI
    public static final int RMI_REGISTRY_PORT = 1099;
    public static final int RMI_EXPORT_PORT = 1100;
    public static final int RMI_CLIENT_CALLBACK_PORT = 0;
    public static final int RMI_CONNECT_TIMEOUT_MS = 5_000;
    public static final int RMI_READ_TIMEOUT_MS = 15_000;
    public static final int RMI_AUTH_MAIL_TIMEOUT_MS = 25_000;
    public static final long RMI_HEARTBEAT_INTERVAL_MS = 20_000L;
    public static final long RMI_SESSION_STALE_MS = 65_000L;
    public static final String RMI_AUTH_SERVICE = "WaveTalkAuthService";
    public static final String RMI_MEDIA_SERVICE = "WaveTalkMediaService";
    public static final String RMI_CHAT_SERVICE = "WaveTalkChatService";
}
