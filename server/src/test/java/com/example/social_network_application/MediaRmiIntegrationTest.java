package com.example.social_network_application;

import com.example.social_network_application.Database.DataBaseConnection;
import com.example.social_network_application.Rmi.Client.RmiAuthClient;
import com.example.social_network_application.Rmi.Client.RmiAuthClient.AuthResult;
import com.example.social_network_application.Rmi.Client.RmiMediaClient;
import com.example.social_network_application.Rmi.Client.RmiMediaClient.DownloadResult;
import com.example.social_network_application.Rmi.Client.RmiMediaClient.UploadResult;
import com.example.social_network_application.Server.Repository.AuthRepository;
import com.example.social_network_application.Server.Rmi.AuthServiceImpl;
import com.example.social_network_application.Server.Rmi.MediaServiceImpl;
import com.example.social_network_application.Server.Rmi.RmiServer;
import com.example.social_network_application.Server.Rmi.SessionRegistry;
import com.example.social_network_application.Server.Service.AuthRateLimiter;
import com.example.social_network_application.Server.Service.MailService;
import com.example.social_network_application.Server.Service.MediaStorageService;
import com.example.social_network_application.Server.Service.OtpService;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class MediaRmiIntegrationTest {

    @TempDir
    Path tempUploadDir;

    private RmiServer rmiServer;
    private int rmiPort;
    private int maxUserIdBefore;
    private RmiAuthClient authClient;
    private RmiMediaClient mediaClient;

    @BeforeEach
    void setUp() throws Exception {
        try (Connection conn = DataBaseConnection.getConnection();
             Statement st = conn != null ? conn.createStatement() : null) {
            assertNotNull(conn, "MySQL wavetalk phải đang chạy để chạy test tích hợp.");
            try (ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) FROM users")) {
                if (rs.next()) {
                    maxUserIdBefore = rs.getInt(1);
                }
            }
        }

        SessionRegistry sessionRegistry = new SessionRegistry();
        MediaStorageService storageService = new MediaStorageService(tempUploadDir);
        AuthRepository authRepo = new AuthRepository();
        MailService noopMail = (to, otp) -> {};

        rmiServer = new RmiServer(0, 0, "127.0.0.1", sessionRegistry);
        rmiServer.setAuthService(new AuthServiceImpl(
                authRepo, new OtpService(), noopMail, new AuthRateLimiter(), storageService, sessionRegistry
        ));
        rmiServer.setMediaService(new MediaServiceImpl(storageService, sessionRegistry));
        rmiServer.start();

        rmiPort = rmiServer.getRegistryPort();
        assertTrue(rmiPort > 0);
        authClient = new RmiAuthClient("127.0.0.1", rmiPort);
        mediaClient = new RmiMediaClient("127.0.0.1", rmiPort);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (rmiServer != null) {
            rmiServer.stop();
        }
        try (Connection conn = DataBaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE id > ?")) {
            ps.setInt(1, maxUserIdBefore);
            ps.executeUpdate();
        }
    }

    private String registerAndGetToken() {
        String suffix = String.valueOf(System.nanoTime());
        AuthResult reg = authClient.register(
                "rmimedia_" + suffix,
                "Test@123",
                "rmimedia_" + suffix + "@example.com",
                ""
        );
        assertTrue(reg.ok(), reg.message());
        assertFalse(reg.sessionToken().isBlank());
        return reg.sessionToken();
    }

    private static byte[] samplePng() {
        return new byte[]{
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
                0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01
        };
    }

    private static byte[] sampleJpeg() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
    }

    private static byte[] sampleGif() {
        return "GIF89a\u0001\u0000\u0001\u0000".getBytes(StandardCharsets.US_ASCII);
    }

    @Test
    void uploadAndDownloadRoundTripPngJpegGif() {
        String token = registerAndGetToken();

        byte[] png = samplePng();
        UploadResult upPng = mediaClient.uploadImageBytes(token, "photo.png", png);
        assertTrue(upPng.ok(), upPng.message());
        assertTrue(MediaStorageService.isValidMediaId(upPng.mediaId()));
        DownloadResult dlPng = mediaClient.downloadImage(upPng.mediaId());
        assertTrue(dlPng.ok());
        assertArrayEquals(png, dlPng.data());

        byte[] jpg = sampleJpeg();
        UploadResult upJpg = mediaClient.uploadImageBytes(token, "avatar.jpeg", jpg);
        assertTrue(upJpg.ok());
        DownloadResult dlJpg = mediaClient.downloadImage(upJpg.mediaId());
        assertTrue(dlJpg.ok());
        assertArrayEquals(jpg, dlJpg.data());

        byte[] gif = sampleGif();
        UploadResult upGif = mediaClient.uploadImageBytes(token, "anim.gif", gif);
        assertTrue(upGif.ok());
        DownloadResult dlGif = mediaClient.downloadImage(upGif.mediaId());
        assertTrue(dlGif.ok());
        assertArrayEquals(gif, dlGif.data());
    }

    @Test
    void rejectsInvalidSessionTokenTooLargeAndInvalidType() {
        UploadResult unauth = mediaClient.uploadImageBytes("fake-token-123", "a.png", samplePng());
        assertFalse(unauth.ok());
        assertEquals(Protocol.MEDIA_UNAUTHORIZED, unauth.code());

        String validToken = registerAndGetToken();

        byte[] tooLarge = new byte[(int) Constants.MAX_MEDIA_IMAGE_SIZE + 1];
        UploadResult clientBlocked = mediaClient.uploadImageBytes(validToken, "big.png", tooLarge);
        assertFalse(clientBlocked.ok());
        assertEquals(Protocol.MEDIA_TOO_LARGE, clientBlocked.code());

        UploadResult badExt = mediaClient.uploadImageBytes(validToken, "doc.txt", samplePng());
        assertFalse(badExt.ok());
        assertEquals(Protocol.MEDIA_INVALID_TYPE, badExt.code());

        UploadResult badMagic = mediaClient.uploadImageBytes(validToken, "fake.png", "plain-text".getBytes(StandardCharsets.UTF_8));
        assertFalse(badMagic.ok());
        assertEquals(Protocol.MEDIA_INVALID_TYPE, badMagic.code());
    }

    @Test
    void rejectsPathTraversalAndMissingMediaOnDownload() {
        for (String malicious : new String[]{"../secret.png", "..\\secret.png", "sub/a.png"}) {
            DownloadResult res = mediaClient.downloadImage(malicious);
            assertFalse(res.ok(), "Phải từ chối: " + malicious);
            assertEquals(Protocol.MEDIA_INVALID_NAME, res.code());
        }
        DownloadResult missing = mediaClient.downloadImage("12345678-1234-1234-1234-123456789012.png");
        assertFalse(missing.ok());
        assertEquals(Protocol.MEDIA_NOT_FOUND, missing.code());
    }

    @Test
    void registerWithAvatarAndDownloadViaMediaClient() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        byte[] png = samplePng();
        AuthResult regOk = authClient.registerWithAvatar(
                "rmiavm_" + suffix, "Test@123", "rmiavm_" + suffix + "@example.com", "avatar.png", png
        );
        assertTrue(regOk.ok(), regOk.message());
        DownloadResult dl = mediaClient.downloadImage(regOk.user().avatarUrl());
        assertTrue(dl.ok());
        assertArrayEquals(png, dl.data());

        long countBeforeFail;
        try (Stream<Path> s = Files.list(tempUploadDir)) {
            countBeforeFail = s.count();
        }
        AuthResult dup = authClient.registerWithAvatar(
                "rmiavm_" + suffix, "Test@123", "rmiavm_" + suffix + "@example.com", "dup.png", png
        );
        assertFalse(dup.ok());
        try (Stream<Path> s = Files.list(tempUploadDir)) {
            assertEquals(countBeforeFail, s.count());
        }
    }

    @Test
    void rateLimitsUploadAndDownloadByClientHost() {
        String token = registerAndGetToken();
        byte[] png = samplePng();

        UploadResult first = mediaClient.uploadImageBytes(token, "seed.png", png);
        assertTrue(first.ok());
        String mediaId = first.mediaId();

        for (int i = 1; i < Constants.MEDIA_UPLOAD_RATE_LIMIT_PER_MIN; i++) {
            UploadResult res = mediaClient.uploadImageBytes(token, "p" + i + ".png", png);
            assertTrue(res.ok(), "Upload #" + i + " phải được phép");
        }
        UploadResult blockedUpload = mediaClient.uploadImageBytes(token, "over.png", png);
        assertFalse(blockedUpload.ok());
        assertEquals(Protocol.MEDIA_RATE_LIMITED, blockedUpload.code());

        for (int i = 0; i < Constants.MEDIA_DOWNLOAD_RATE_LIMIT_PER_MIN; i++) {
            DownloadResult res = mediaClient.downloadImage(mediaId);
            assertTrue(res.ok(), "Download #" + i + " phải được phép");
        }
        DownloadResult blockedDownload = mediaClient.downloadImage(mediaId);
        assertFalse(blockedDownload.ok());
        assertEquals(Protocol.MEDIA_RATE_LIMITED, blockedDownload.code());
    }
}
