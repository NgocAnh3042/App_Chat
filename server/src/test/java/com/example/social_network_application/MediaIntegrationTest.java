package com.example.social_network_application;

import com.example.social_network_application.Client.Network.MediaClient;
import com.example.social_network_application.Client.Network.MediaClient.DownloadResult;
import com.example.social_network_application.Client.Network.MediaClient.UploadResult;
import com.example.social_network_application.Database.DataBaseConnection;
import com.example.social_network_application.Login.Network.AuthClient;
import com.example.social_network_application.Login.Network.AuthClient.AuthResult;
import com.example.social_network_application.Server.Server;
import com.example.social_network_application.Server.Service.MailService;
import com.example.social_network_application.Server.Service.MediaStorageService;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class MediaIntegrationTest {

    @TempDir
    Path tempUploadsDir;

    private Server server;
    private Thread serverThread;
    private int port;
    private int maxUserIdBefore;
    private AuthClient authClient;
    private MediaClient mediaClient;

    private static byte[] samplePng() {
        return new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4, 5, 6};
    }

    private static byte[] sampleJpeg() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 0x4A, 0x46, 7, 8};
    }

    private static byte[] sampleGif() {
        return "GIF89a\u0001\u0000\u0001\u0000\u0000".getBytes(StandardCharsets.US_ASCII);
    }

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

        MailService mockMailService = (toEmail, otp) -> {
            // No-op in media tests
        };
        server = new Server(0, mockMailService, new MediaStorageService(tempUploadsDir));
        serverThread = new Thread(() -> {
            try {
                server.start();
            } catch (IOException ignored) {
                // Server stopped
            }
        });
        serverThread.setDaemon(true);
        serverThread.start();

        long deadline = System.currentTimeMillis() + 5000;
        while (server.getLocalPort() <= 0 && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        port = server.getLocalPort();
        assertTrue(port > 0, "Server phải mở cổng lắng nghe hợp lệ.");
        authClient = new AuthClient("127.0.0.1", port);
        mediaClient = new MediaClient("127.0.0.1", port);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (server != null) {
            server.stop();
        }
        if (serverThread != null) {
            serverThread.join(2000);
        }
        try (Connection conn = DataBaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE id > ?")) {
            ps.setInt(1, maxUserIdBefore);
            ps.executeUpdate();
        }
    }

    private static String uniqueSuffix() {
        return String.valueOf(System.nanoTime());
    }

    private long countUploadedFiles() throws IOException {
        if (!Files.exists(tempUploadsDir)) {
            return 0;
        }
        try (Stream<Path> s = Files.list(tempUploadsDir)) {
            return s.filter(Files::isRegularFile).count();
        }
    }

    @Test
    void uploadAndDownloadValidPngJpegGifMatchesBytes() {
        String suffix = uniqueSuffix();
        AuthResult reg = authClient.register("muser_" + suffix, "Test@123", "m_" + suffix + "@example.com", "");
        assertTrue(reg.ok());
        String userId = reg.user().id();

        byte[] png = samplePng();
        UploadResult upPng = mediaClient.uploadImageBytes(userId, "photo.png", png);
        assertTrue(upPng.ok());
        assertEquals(Protocol.MEDIA_OK, upPng.code());
        assertTrue(MediaStorageService.isValidMediaId(upPng.mediaId()));
        assertTrue(upPng.mediaId().endsWith(".png"));
        DownloadResult dlPng = mediaClient.downloadImage(upPng.mediaId());
        assertTrue(dlPng.ok());
        assertArrayEquals(png, dlPng.data());

        byte[] jpg = sampleJpeg();
        UploadResult upJpg = mediaClient.uploadImageBytes(userId, "avatar.jpeg", jpg);
        assertTrue(upJpg.ok());
        assertTrue(MediaStorageService.isValidMediaId(upJpg.mediaId()));
        assertTrue(upJpg.mediaId().endsWith(".jpeg"));
        DownloadResult dlJpg = mediaClient.downloadImage(upJpg.mediaId());
        assertTrue(dlJpg.ok());
        assertArrayEquals(jpg, dlJpg.data());

        byte[] gif = sampleGif();
        UploadResult upGif = mediaClient.uploadImageBytes(userId, "anim.gif", gif);
        assertTrue(upGif.ok());
        assertTrue(MediaStorageService.isValidMediaId(upGif.mediaId()));
        assertTrue(upGif.mediaId().endsWith(".gif"));
        DownloadResult dlGif = mediaClient.downloadImage(upGif.mediaId());
        assertTrue(dlGif.ok());
        assertArrayEquals(gif, dlGif.data());
    }

    @Test
    void uploadRejectsUnauthorizedOversizedInvalidExtensionAndBadMagicBytes() throws Exception {
        String suffix = uniqueSuffix();
        AuthResult reg = authClient.register("vuser_" + suffix, "Test@123", "v_" + suffix + "@example.com", "");
        assertTrue(reg.ok());
        String validUserId = reg.user().id();

        UploadResult unauth = mediaClient.uploadImageBytes("999999999", "a.png", samplePng());
        assertFalse(unauth.ok());
        assertFalse(unauth.connectionError());
        assertEquals(Protocol.MEDIA_UNAUTHORIZED, unauth.code());

        // Raw socket declaring > 5MB size: Server rejects immediately before reading body
        try (Socket s = new Socket("127.0.0.1", port)) {
            s.setSoTimeout(3000);
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            DataInputStream in = new DataInputStream(s.getInputStream());
            out.writeUTF(Protocol.MEDIA_PREFIX);
            out.writeUTF(Protocol.MEDIA_UPLOAD);
            out.writeUTF(validUserId);
            out.writeUTF("huge.png");
            out.writeLong(Constants.MAX_MEDIA_IMAGE_SIZE + 1);
            out.flush();

            assertFalse(in.readBoolean());
            assertEquals(Protocol.MEDIA_TOO_LARGE, in.readUTF());
            assertNotNull(in.readUTF());
        }

        UploadResult badExt = mediaClient.uploadImageBytes(validUserId, "doc.txt", samplePng());
        assertFalse(badExt.ok());
        assertEquals(Protocol.MEDIA_INVALID_TYPE, badExt.code());

        UploadResult badMagic = mediaClient.uploadImageBytes(validUserId, "fake.png", "plain-text".getBytes(StandardCharsets.UTF_8));
        assertFalse(badMagic.ok());
        assertEquals(Protocol.MEDIA_INVALID_TYPE, badMagic.code());
    }

    @Test
    void downloadRejectsTraversalAndMissingFile() {
        for (String malicious : new String[]{
                "../secret.png",
                "..\\secret.png",
                "sub/12345678-1234-1234-1234-123456789012.png"
        }) {
            DownloadResult res = mediaClient.downloadImage(malicious);
            assertFalse(res.ok());
            assertFalse(res.connectionError());
            assertEquals(Protocol.MEDIA_INVALID_NAME, res.code());
        }

        DownloadResult missing = mediaClient.downloadImage("12345678-1234-1234-1234-123456789012.png");
        assertFalse(missing.ok());
        assertFalse(missing.connectionError());
        assertEquals(Protocol.MEDIA_NOT_FOUND, missing.code());
    }

    @Test
    void registerWithAvatarSavesUuidAndRollsBackOnFailure() throws Exception {
        String suffix = uniqueSuffix();
        String username = "avuser_" + suffix;
        String email = "av_" + suffix + "@example.com";
        byte[] png = samplePng();

        // Weak password -> must fail and leave zero orphan files in uploads
        AuthResult weak = authClient.registerWithAvatar(username, "123", email, "avatar.png", png);
        assertFalse(weak.ok());
        assertEquals(Protocol.AUTH_INVALID_INPUT, weak.code());
        assertEquals(0L, countUploadedFiles());

        // Valid register with avatar -> saves UUID.png to DB and downloads matching bytes
        AuthResult ok = authClient.registerWithAvatar(username, "Test@123", email, "avatar.png", png);
        assertTrue(ok.ok());
        assertNotNull(ok.user());
        String mediaId = ok.user().avatarUrl();
        assertTrue(MediaStorageService.isValidMediaId(mediaId));
        assertEquals(1L, countUploadedFiles());

        try (Connection conn = DataBaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT avatar_url FROM users WHERE id = ?")) {
            ps.setString(1, ok.user().id());
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(mediaId, rs.getString("avatar_url"));
            }
        }

        DownloadResult dl = mediaClient.downloadImage(mediaId);
        assertTrue(dl.ok());
        assertArrayEquals(png, dl.data());

        // Duplicate username/email -> must fail and keep exactly 1 file in uploads
        AuthResult duplicate = authClient.registerWithAvatar(username, "Test@123", email, "avatar2.png", sampleJpeg());
        assertFalse(duplicate.ok());
        assertEquals(Protocol.AUTH_USER_EXISTS, duplicate.code());
        assertEquals(1L, countUploadedFiles());
    }

    @Test
    void mismatchedSizeAbruptDisconnectAndConcurrentChatDoNotBreakServer() throws Exception {
        String suffix = uniqueSuffix();
        String username = "suser_" + suffix;
        AuthResult reg = authClient.register(username, "Test@123", "s_" + suffix + "@example.com", "");
        assertTrue(reg.ok());
        String userId = reg.user().id();

        // 1. Truncated payload & abrupt close (declares 1000 bytes, sends 20 and closes)
        try (Socket s = new Socket("127.0.0.1", port)) {
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            out.writeUTF(Protocol.MEDIA_PREFIX);
            out.writeUTF(Protocol.MEDIA_UPLOAD);
            out.writeUTF(userId);
            out.writeUTF("cut.png");
            out.writeLong(1000L);
            out.write(new byte[20]);
            out.flush();
        }

        // 2. Abrupt disconnect immediately after MEDIA_PREFIX
        try (Socket s = new Socket("127.0.0.1", port)) {
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            out.writeUTF(Protocol.MEDIA_PREFIX);
            out.flush();
        }

        // 3. Trailing extra bytes beyond declared size -> reads exact size only
        byte[] png = samplePng();
        String extraUploadId;
        try (Socket s = new Socket("127.0.0.1", port)) {
            s.setSoTimeout(3000);
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            DataInputStream in = new DataInputStream(s.getInputStream());
            out.writeUTF(Protocol.MEDIA_PREFIX);
            out.writeUTF(Protocol.MEDIA_UPLOAD);
            out.writeUTF(userId);
            out.writeUTF("extra.png");
            out.writeLong(png.length);
            out.write(png);
            out.write(new byte[32]); // extra bytes
            out.flush();

            assertTrue(in.readBoolean());
            assertEquals(Protocol.MEDIA_OK, in.readUTF());
            in.readUTF();
            extraUploadId = in.readUTF();
        }
        DownloadResult verifiedExact = mediaClient.downloadImage(extraUploadId);
        assertTrue(verifiedExact.ok());
        assertArrayEquals(png, verifiedExact.data());

        // 4. Parallel chat client + media upload/download continue operating normally
        try (Socket chatSocket = new Socket("127.0.0.1", port)) {
            chatSocket.setSoTimeout(5000);
            DataOutputStream chatOut = new DataOutputStream(chatSocket.getOutputStream());
            DataInputStream chatIn = new DataInputStream(chatSocket.getInputStream());

            chatOut.writeUTF(userId);
            chatOut.writeUTF(username);
            chatOut.writeUTF(Protocol.GET_FRIENDS);
            chatOut.flush();

            UploadResult up = mediaClient.uploadImageBytes(userId, "concurrent.png", png);
            assertTrue(up.ok());
            DownloadResult dl = mediaClient.downloadImage(up.mediaId());
            assertTrue(dl.ok());
            assertArrayEquals(png, dl.data());

            boolean gotFriendList = false;
            for (int i = 0; i < 5; i++) {
                String pkt = chatIn.readUTF();
                if (Protocol.CLIENT_LIST.equals(pkt)) {
                    chatIn.readUTF();
                } else if (Protocol.FRIEND_STATUS.equals(pkt)) {
                    chatIn.readUTF();
                    chatIn.readBoolean();
                } else if (Protocol.FRIEND_LIST.equals(pkt)) {
                    int count = chatIn.readInt();
                    assertTrue(count >= 0);
                    gotFriendList = true;
                    break;
                }
            }
            assertTrue(gotFriendList, "Luồng chat phải hoạt động song song với luồng media.");

            chatOut.writeUTF(Protocol.DISCONNECT);
            chatOut.flush();
        }
    }

    @Test
    void rateLimitBlocksExcessiveUploadsAndDownloads() {
        String suffix = uniqueSuffix();
        AuthResult reg = authClient.register("rluser_" + suffix, "Test@123", "rl_" + suffix + "@example.com", "");
        assertTrue(reg.ok());
        String userId = reg.user().id();
        byte[] png = samplePng();

        UploadResult first = mediaClient.uploadImageBytes(userId, "seed.png", png);
        assertTrue(first.ok());
        String mediaId = first.mediaId();

        for (int i = 1; i < Constants.MEDIA_UPLOAD_RATE_LIMIT_PER_MIN; i++) {
            UploadResult res = mediaClient.uploadImageBytes(userId, "p" + i + ".png", png);
            assertTrue(res.ok(), "Upload #" + (i + 1) + " should succeed before hitting limit");
        }
        UploadResult blockedUpload = mediaClient.uploadImageBytes(userId, "over.png", png);
        assertFalse(blockedUpload.ok());
        assertFalse(blockedUpload.connectionError());
        assertEquals(Protocol.MEDIA_RATE_LIMITED, blockedUpload.code());

        for (int i = 0; i < Constants.MEDIA_DOWNLOAD_RATE_LIMIT_PER_MIN; i++) {
            DownloadResult res = mediaClient.downloadImage(mediaId);
            assertTrue(res.ok(), "Download #" + (i + 1) + " should succeed before hitting limit");
        }
        DownloadResult blockedDownload = mediaClient.downloadImage(mediaId);
        assertFalse(blockedDownload.ok());
        assertFalse(blockedDownload.connectionError());
        assertEquals(Protocol.MEDIA_RATE_LIMITED, blockedDownload.code());
    }
}
