package com.example.social_network_application;

import com.example.social_network_application.Database.DataBaseConnection;
import com.example.social_network_application.Login.Ma_Hoa.SHA256Example;
import com.example.social_network_application.Rmi.Client.RmiAuthClient;
import com.example.social_network_application.Rmi.Client.RmiAuthClient.AuthResult;
import com.example.social_network_application.Rmi.Dto.AuthResponseDto;
import com.example.social_network_application.Rmi.Dto.UserInfoDto;
import com.example.social_network_application.Rmi.Security.RmiSerialFilter;
import com.example.social_network_application.Server.Repository.AuthRepository;
import com.example.social_network_application.Server.Rmi.AuthServiceImpl;
import com.example.social_network_application.Server.Rmi.RmiServer;
import com.example.social_network_application.Server.Rmi.SessionRegistry;
import com.example.social_network_application.Server.Service.AuthRateLimiter;
import com.example.social_network_application.Server.Service.MailService;
import com.example.social_network_application.Server.Service.MediaStorageService;
import com.example.social_network_application.Server.Service.OtpService;
import com.example.social_network_application.Util.Protocol;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InvalidClassException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class AuthRmiIntegrationTest {

    @TempDir
    Path tempUploadDir;

    private RmiServer rmiServer;
    private SessionRegistry sessionRegistry;
    private MediaStorageService storageService;
    private int rmiPort;
    private int maxUserIdBefore;
    private RmiAuthClient authClient;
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

        sessionRegistry = new SessionRegistry();
        storageService = new MediaStorageService(tempUploadDir);
        AuthRepository authRepo = new AuthRepository();
        AuthServiceImpl authService = new AuthServiceImpl(
                authRepo,
                new OtpService(),
                mockMailService,
                new AuthRateLimiter(),
                storageService,
                sessionRegistry
        );

        rmiServer = new RmiServer(0, 0, "127.0.0.1", sessionRegistry);
        rmiServer.setAuthService(authService);
        rmiServer.start();

        rmiPort = rmiServer.getRegistryPort();
        assertTrue(rmiPort > 0, "RMI Registry phải mở cổng hợp lệ.");
        authClient = new RmiAuthClient("127.0.0.1", rmiPort);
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

    private static String uniqueSuffix() {
        return String.valueOf(System.nanoTime());
    }

    private static byte[] samplePng() {
        return new byte[]{
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
                0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01
        };
    }

    @Test
    void registerCheckExistsLoginAndSessionToken() throws Exception {
        String suffix = uniqueSuffix();
        String username = "rmiauth_" + suffix;
        String email = "rmiauth_" + suffix + "@example.com";
        String rawPass = "Test@123";

        AuthResult preCheck = authClient.checkUserExists(username, email);
        assertTrue(preCheck.ok());
        assertFalse(preCheck.exists());

        AuthResult regRes = authClient.register(username, rawPass, email, "");
        assertTrue(regRes.ok(), "Đăng ký RMI hợp lệ phải thành công");
        assertNotNull(regRes.user());
        assertFalse(regRes.sessionToken().isBlank(), "Phải cấp sessionToken khi đăng ký");
        assertNotNull(sessionRegistry.validate(regRes.sessionToken()));

        try (Connection conn = DataBaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT password FROM users WHERE username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(SHA256Example.toSHA256(rawPass), rs.getString("password"));
            }
        }

        AuthResult dupRes = authClient.register(username, rawPass, email, "");
        assertFalse(dupRes.ok());
        assertEquals(Protocol.AUTH_USER_EXISTS, dupRes.code());

        AuthResult weakRes = authClient.register("weak_" + suffix, "abc", "weak_" + suffix + "@example.com", "");
        assertFalse(weakRes.ok());
        assertEquals(Protocol.AUTH_INVALID_INPUT, weakRes.code());

        AuthResult loginUser = authClient.login(username, rawPass);
        assertTrue(loginUser.ok());
        assertFalse(loginUser.sessionToken().isBlank());
        assertNotEquals(regRes.sessionToken(), loginUser.sessionToken());

        AuthResult loginEmail = authClient.login(email, rawPass);
        assertTrue(loginEmail.ok());

        AuthResult wrongPass = authClient.login(username, "Wrong@999");
        assertFalse(wrongPass.ok());
        assertEquals(Protocol.AUTH_INVALID_CREDENTIALS, wrongPass.code());

        AuthResult missingUser = authClient.login("missing_" + suffix, rawPass);
        assertFalse(missingUser.ok());
        assertEquals(Protocol.AUTH_INVALID_CREDENTIALS, missingUser.code());
    }

    @Test
    void registerWithAvatarStoresMediaAndCleansUpOnFailure() throws Exception {
        String suffix = uniqueSuffix();
        String username = "rmiav_" + suffix;
        String email = "rmiav_" + suffix + "@example.com";
        byte[] png = samplePng();

        AuthResult res = authClient.registerWithAvatar(username, "Test@123", email, "avatar.png", png);
        assertTrue(res.ok(), res.message());
        assertFalse(res.sessionToken().isBlank());
        String mediaId = res.user().avatarUrl();
        assertTrue(MediaStorageService.isValidMediaId(mediaId));
        assertArrayEquals(png, storageService.loadImage(mediaId));

        long countBeforeFail;
        try (Stream<Path> s = Files.list(tempUploadDir)) {
            countBeforeFail = s.count();
        }
        AuthResult dup = authClient.registerWithAvatar(username, "Test@123", email, "dup.png", png);
        assertFalse(dup.ok());
        try (Stream<Path> s = Files.list(tempUploadDir)) {
            assertEquals(countBeforeFail, s.count(), "Không được để lại file rác khi đăng ký lỗi");
        }
    }

    @Test
    void forgotPasswordOtpFlowEnforcesVerification() {
        String suffix = uniqueSuffix();
        String username = "rmiotp_" + suffix;
        String email = "rmiotp_" + suffix + "@example.com";
        assertTrue(authClient.register(username, "Old@1234", email, "").ok());

        AuthResult bypass = authClient.resetPassword(email, "New@1234");
        assertFalse(bypass.ok());

        AuthResult otpSent = authClient.sendOtp(username);
        assertTrue(otpSent.ok());
        assertEquals(email, otpSent.email());
        String otpCode = sentOtps.get(email.toLowerCase(Locale.ROOT));
        assertNotNull(otpCode);

        AuthResult wrongOtp = authClient.verifyOtp(email, "000000");
        assertFalse(wrongOtp.ok());
        assertEquals(Protocol.AUTH_INVALID_OTP, wrongOtp.code());

        AuthResult verifyOk = authClient.verifyOtp(email, otpCode);
        assertTrue(verifyOk.ok());

        AuthResult resetOk = authClient.resetPassword(email, "New@1234");
        assertTrue(resetOk.ok());

        assertFalse(authClient.login(username, "Old@1234").ok());
        assertTrue(authClient.login(username, "New@1234").ok());
    }

    @Test
    void rateLimiterBlocksAfterFiveFailedLogins() {
        String suffix = uniqueSuffix();
        String username = "rmirate_" + suffix;
        String email = "rmirate_" + suffix + "@example.com";
        assertTrue(authClient.register(username, "Test@123", email, "").ok());

        for (int i = 0; i < 5; i++) {
            AuthResult res = authClient.login(username, "Wrong@" + i);
            assertEquals(Protocol.AUTH_INVALID_CREDENTIALS, res.code());
        }
        AuthResult blocked = authClient.login(username, "Test@123");
        assertFalse(blocked.ok());
        assertEquals(Protocol.AUTH_RATE_LIMITED, blocked.code());
    }

    @Test
    void securityRejectsOversizedFieldsAndUntrustedSerializedClasses() throws Exception {
        String oversized = "a".repeat(2000);
        AuthResult res = authClient.login(oversized, "Test@123");
        assertFalse(res.ok());
        assertEquals(Protocol.AUTH_INVALID_INPUT, res.code());

        // Kiểm tra ObjectInputFilter cho phép DTO hợp lệ và chặn lớp ngoài whitelist
        AuthResponseDto allowedDto = new AuthResponseDto(
                true, Protocol.AUTH_OK, "", new UserInfoDto("1", "u", "e", ""), "tok", "e", false
        );
        byte[] dtoBytes;
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             ObjectOutputStream oos = new ObjectOutputStream(bos)) {
            oos.writeObject(allowedDto);
            dtoBytes = bos.toByteArray();
        }
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(dtoBytes))) {
            ois.setObjectInputFilter(RmiSerialFilter.authFilter());
            Object decoded = ois.readObject();
            assertEquals(allowedDto, decoded);
        }

        byte[] maliciousBytes;
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             ObjectOutputStream oos = new ObjectOutputStream(bos)) {
            oos.writeObject(new HashMap<>(Map.of("k", "v")));
            maliciousBytes = bos.toByteArray();
        }
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(maliciousBytes))) {
            ois.setObjectInputFilter(RmiSerialFilter.authFilter());
            assertThrows(InvalidClassException.class, ois::readObject);
        }
    }
}
