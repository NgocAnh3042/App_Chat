package com.example.social_network_application;

import com.example.social_network_application.Database.DataBaseConnection;
import com.example.social_network_application.Login.Ma_Hoa.SHA256Example;
import com.example.social_network_application.Login.Network.AuthClient;
import com.example.social_network_application.Login.Network.AuthClient.AuthResult;
import com.example.social_network_application.Server.Server;
import com.example.social_network_application.Server.Service.MailService;
import com.example.social_network_application.Util.Protocol;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

class AuthIntegrationTest {

    private Server server;
    private Thread serverThread;
    private int port;
    private int maxUserIdBefore;
    private AuthClient authClient;
    private final Map<String, String> sentOtps = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() throws Exception {
        sentOtps.clear();
        try (Connection conn = DataBaseConnection.getConnection();
             Statement st = conn != null ? conn.createStatement() : null) {
            assertNotNull(conn, "MySQL wavetalk phải đang chạy để chạy test tích hợp.");
            try (ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) FROM users")) {
                if (rs.next()) {
                    maxUserIdBefore = rs.getInt(1);
                }
            }
        }

        MailService mockMailService = (toEmail, otp) ->
                sentOtps.put(toEmail.trim().toLowerCase(Locale.ROOT), otp);

        server = new Server(0, mockMailService);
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

    @Test
    void registerCheckExistsAndSha256HashInDb() throws Exception {
        String suffix = uniqueSuffix();
        String username = "authuser_" + suffix;
        String email = "authuser_" + suffix + "@example.com";
        String rawPass = "Test@123";
        String avatar = "C:/avatars/test_" + suffix + ".png";

        AuthResult preCheck = authClient.checkUserExists(username, email);
        assertTrue(preCheck.ok());
        assertFalse(preCheck.connectionError());
        assertFalse(preCheck.exists());

        AuthResult weakPassRes = authClient.register(username, "123", email, avatar);
        assertFalse(weakPassRes.ok());
        assertFalse(weakPassRes.connectionError());
        assertEquals(Protocol.AUTH_INVALID_INPUT, weakPassRes.code());

        AuthResult regRes = authClient.register(username, rawPass, email, avatar);
        assertTrue(regRes.ok());
        assertFalse(regRes.connectionError());
        assertEquals(Protocol.AUTH_OK, regRes.code());
        assertNotNull(regRes.user());
        assertFalse(regRes.user().id().isEmpty());
        assertEquals(username, regRes.user().username());
        assertEquals(email, regRes.user().email());
        assertEquals(avatar, regRes.user().avatarUrl());

        // Verify hash stored in DB matches legacy SHA256Example.toSHA256
        try (Connection conn = DataBaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT password FROM users WHERE id = ?")) {
            ps.setString(1, regRes.user().id());
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(SHA256Example.toSHA256(rawPass), rs.getString("password"));
            }
        }

        AuthResult postCheckByUsername = authClient.checkUserExists(username, "other_" + email);
        assertTrue(postCheckByUsername.ok());
        assertTrue(postCheckByUsername.exists());

        AuthResult postCheckByEmail = authClient.checkUserExists("other_" + username, email);
        assertTrue(postCheckByEmail.ok());
        assertTrue(postCheckByEmail.exists());

        AuthResult duplicateReg = authClient.register(username, rawPass, email, "");
        assertFalse(duplicateReg.ok());
        assertEquals(Protocol.AUTH_USER_EXISTS, duplicateReg.code());
    }

    @Test
    void loginByUsernameEmailAndInvalidCases() {
        String suffix = uniqueSuffix();
        String username = "loginuser_" + suffix;
        String email = "loginuser_" + suffix + "@example.com";
        String rawPass = "Login@123";

        AuthResult regRes = authClient.register(username, rawPass, email, "");
        assertTrue(regRes.ok());

        AuthResult byUsername = authClient.login(username, rawPass);
        assertTrue(byUsername.ok());
        assertEquals(Protocol.AUTH_OK, byUsername.code());
        assertNotNull(byUsername.user());
        assertEquals(username, byUsername.user().username());

        AuthResult byEmail = authClient.login(email, rawPass);
        assertTrue(byEmail.ok());
        assertEquals(Protocol.AUTH_OK, byEmail.code());
        assertNotNull(byEmail.user());
        assertEquals(regRes.user().id(), byEmail.user().id());

        AuthResult wrongPass = authClient.login(username, "WrongPass@1");
        assertFalse(wrongPass.ok());
        assertFalse(wrongPass.connectionError());
        assertEquals(Protocol.AUTH_INVALID_CREDENTIALS, wrongPass.code());

        AuthResult missingUser = authClient.login("nonexistent_" + suffix, rawPass);
        assertFalse(missingUser.ok());
        assertFalse(missingUser.connectionError());
        assertEquals(Protocol.AUTH_INVALID_CREDENTIALS, missingUser.code());
    }

    @Test
    void forgotPasswordOtpAndResetFlow() {
        String suffix = uniqueSuffix();
        String username = "otpuser_" + suffix;
        String email = "otpuser_" + suffix + "@example.com";
        String oldPass = "OldPass@1";
        String newPass = "NewPass@2";

        assertTrue(authClient.register(username, oldPass, email, "").ok());

        // Must reject reset before OTP verification
        AuthResult prematureReset = authClient.resetPassword(email, newPass);
        assertFalse(prematureReset.ok());
        assertEquals(Protocol.AUTH_INVALID_OTP, prematureReset.code());

        AuthResult unknownSend = authClient.sendOtp("missing_" + suffix);
        assertFalse(unknownSend.ok());
        assertEquals(Protocol.AUTH_USER_NOT_FOUND, unknownSend.code());

        AuthResult sendRes = authClient.sendOtp(username);
        assertTrue(sendRes.ok());
        assertEquals(Protocol.AUTH_OK, sendRes.code());
        assertEquals(email, sendRes.email());

        String capturedOtp = sentOtps.get(email.toLowerCase(Locale.ROOT));
        assertNotNull(capturedOtp);

        AuthResult wrongOtp = authClient.verifyOtp(email, "WRONG_OTP");
        assertFalse(wrongOtp.ok());
        assertEquals(Protocol.AUTH_INVALID_OTP, wrongOtp.code());

        AuthResult validOtp = authClient.verifyOtp(email, capturedOtp);
        assertTrue(validOtp.ok());
        assertEquals(Protocol.AUTH_OK, validOtp.code());

        AuthResult resetRes = authClient.resetPassword(email, newPass);
        assertTrue(resetRes.ok());
        assertEquals(Protocol.AUTH_OK, resetRes.code());

        assertFalse(authClient.login(username, oldPass).ok());
        assertTrue(authClient.login(username, newPass).ok());

        // OTP cannot be reused after password reset
        AuthResult reuseReset = authClient.resetPassword(email, "Another@3");
        assertFalse(reuseReset.ok());
        assertEquals(Protocol.AUTH_INVALID_OTP, reuseReset.code());
    }

    @Test
    void rateLimitBlocksAfterFiveConsecutiveFailures() {
        String suffix = uniqueSuffix();
        String username = "rateuser_" + suffix;
        String email = "rateuser_" + suffix + "@example.com";
        String rawPass = "Rate@123";

        assertTrue(authClient.register(username, rawPass, email, "").ok());

        for (int i = 0; i < 5; i++) {
            AuthResult fail = authClient.login(username, "Wrong@123");
            assertFalse(fail.ok());
            assertFalse(fail.connectionError());
            assertEquals(Protocol.AUTH_INVALID_CREDENTIALS, fail.code());
        }

        AuthResult blocked = authClient.login(username, rawPass);
        assertFalse(blocked.ok());
        assertFalse(blocked.connectionError());
        assertEquals(Protocol.AUTH_RATE_LIMITED, blocked.code());
    }

    @Test
    void malformedOversizedAndAbruptSocketDoNotCrashServerAndChatStillWorks() throws Exception {
        String suffix = uniqueSuffix();
        String username = "safeuser_" + suffix;
        String email = "safeuser_" + suffix + "@example.com";
        String rawPass = "Safe@123";

        AuthResult registered = authClient.register(username, rawPass, email, "");
        assertTrue(registered.ok());

        // 1. Unknown auth command
        try (Socket s = new Socket("127.0.0.1", port)) {
            s.setSoTimeout(3000);
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            DataInputStream in = new DataInputStream(s.getInputStream());
            out.writeUTF(Protocol.AUTH_PREFIX);
            out.writeUTF("AUTH_UNKNOWN_CMD");
            out.flush();

            assertFalse(in.readBoolean());
            assertEquals(Protocol.AUTH_INVALID_INPUT, in.readUTF());
            assertNotNull(in.readUTF());
        }

        // 2. Oversized auth field (> MAX_AUTH_FIELD_BYTES = 1024)
        try (Socket s = new Socket("127.0.0.1", port)) {
            s.setSoTimeout(3000);
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            DataInputStream in = new DataInputStream(s.getInputStream());
            out.writeUTF(Protocol.AUTH_PREFIX);
            out.writeUTF(Protocol.AUTH_LOGIN);
            out.writeShort(2000);
            out.write(new byte[2000]);
            out.flush();
            assertThrows(IOException.class, in::readBoolean);
        }

        // 3. Abrupt disconnect right after AUTH_PREFIX
        try (Socket s = new Socket("127.0.0.1", port)) {
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            out.writeUTF(Protocol.AUTH_PREFIX);
            out.flush();
        }

        // 4. Normal chat client connects alongside auth request without interference
        try (Socket chatSocket = new Socket("127.0.0.1", port)) {
            chatSocket.setSoTimeout(5000);
            DataOutputStream chatOut = new DataOutputStream(chatSocket.getOutputStream());
            DataInputStream chatIn = new DataInputStream(chatSocket.getInputStream());

            chatOut.writeUTF(registered.user().id());
            chatOut.writeUTF(username);
            chatOut.writeUTF(Protocol.GET_FRIENDS);
            chatOut.flush();

            AuthResult loginDuringChat = authClient.login(username, rawPass);
            assertTrue(loginDuringChat.ok());

            boolean gotFriendList = false;
            for (int i = 0; i < 5; i++) {
                String pktType = chatIn.readUTF();
                if (Protocol.CLIENT_LIST.equals(pktType)) {
                    chatIn.readUTF();
                } else if (Protocol.FRIEND_STATUS.equals(pktType)) {
                    chatIn.readUTF();
                    chatIn.readBoolean();
                } else if (Protocol.FRIEND_LIST.equals(pktType)) {
                    int count = chatIn.readInt();
                    assertTrue(count >= 0);
                    gotFriendList = true;
                    break;
                }
            }
            assertTrue(gotFriendList, "Luồng chat phải hoạt động bình thường song song với luồng auth.");

            chatOut.writeUTF(Protocol.DISCONNECT);
            chatOut.flush();
        }
    }
}
