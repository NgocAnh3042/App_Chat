package com.example.social_network_application;

import com.example.social_network_application.Database.DataBaseConnection;
import com.example.social_network_application.Rmi.Client.ChatRmiClient;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.FriendEntry;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.HistoryMessage;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.PacketListener;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.PostPayload;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.UserSummary;
import com.example.social_network_application.Rmi.Client.RmiAuthClient;
import com.example.social_network_application.Rmi.Client.RmiAuthClient.AuthResult;
import com.example.social_network_application.Rmi.Client.RmiMediaClient;
import com.example.social_network_application.Rmi.Client.RmiMediaClient.DownloadResult;
import com.example.social_network_application.Rmi.Client.RmiMediaClient.UploadResult;
import com.example.social_network_application.Server.Repository.AuthRepository;
import com.example.social_network_application.Server.Rmi.AuthServiceImpl;
import com.example.social_network_application.Server.Rmi.ChatServiceImpl;
import com.example.social_network_application.Server.Rmi.MediaServiceImpl;
import com.example.social_network_application.Server.Rmi.RmiServer;
import com.example.social_network_application.Server.Rmi.SessionRegistry;
import com.example.social_network_application.Server.Service.AuthRateLimiter;
import com.example.social_network_application.Server.Service.MediaStorageService;
import com.example.social_network_application.Server.Service.OtpService;
import com.example.social_network_application.Util.Protocol;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class PostMediaRmiIntegrationTest {

    @TempDir
    Path uploadDirA;

    @TempDir
    Path uploadDirB;

    private RmiServer rmiServer;
    private int rmiPort;
    private int maxUserIdBefore;
    private int maxPostIdBefore;
    private final List<ChatRmiClient> openedClients = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        openedClients.clear();
        try (Connection conn = DataBaseConnection.getConnection();
             Statement st = conn != null ? conn.createStatement() : null) {
            assertNotNull(conn, "MySQL wavetalk phải đang chạy để chạy test tích hợp.");
            try (ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) FROM users")) {
                if (rs.next()) maxUserIdBefore = rs.getInt(1);
            }
            try (ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) FROM posts")) {
                if (rs.next()) maxPostIdBefore = rs.getInt(1);
            }
        }
        startServerWithUploadDir(uploadDirA);
    }

    @AfterEach
    void tearDown() throws Exception {
        for (ChatRmiClient client : openedClients) {
            client.disconnect();
        }
        openedClients.clear();
        if (rmiServer != null) {
            rmiServer.stop();
        }
        try (Connection conn = DataBaseConnection.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM posts WHERE id > ?")) {
                ps.setInt(1, maxPostIdBefore);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE id > ?")) {
                ps.setInt(1, maxUserIdBefore);
                ps.executeUpdate();
            }
        }
    }

    private void startServerWithUploadDir(Path uploadDir) throws Exception {
        SessionRegistry sessionRegistry = new SessionRegistry();
        MediaStorageService storageService = new MediaStorageService(uploadDir);
        rmiServer = new RmiServer(0, 0, "127.0.0.1", sessionRegistry);
        rmiServer.setAuthService(new AuthServiceImpl(
                new AuthRepository(), new OtpService(), (to, otp) -> {}, new AuthRateLimiter(), storageService, sessionRegistry
        ));
        rmiServer.setMediaService(new MediaServiceImpl(storageService, sessionRegistry));
        ChatServiceImpl chatServiceImpl = new ChatServiceImpl(sessionRegistry);
        rmiServer.setChatService(chatServiceImpl, chatServiceImpl::shutdown);
        rmiServer.start();
        rmiPort = rmiServer.getRegistryPort();
        assertTrue(rmiPort > 0);
    }

    private static byte[] samplePng() {
        return new byte[]{
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
                0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01
        };
    }

    private AuthResult registerUser(String prefix) {
        RmiAuthClient authClient = new RmiAuthClient("127.0.0.1", rmiPort);
        String suffix = prefix + "_" + System.nanoTime();
        AuthResult res = authClient.register(suffix, "Test@123", suffix + "@example.com", "");
        assertTrue(res.ok(), res.message());
        return res;
    }

    private FeedRecordingListener connectChat(String token) {
        FeedRecordingListener listener = new FeedRecordingListener();
        ChatRmiClient client = new ChatRmiClient(listener);
        assertTrue(client.connect("127.0.0.1", rmiPort, token));
        openedClients.add(client);
        listener.client = client;
        return listener;
    }

    @Test
    void twoSessionsUploadPostAndDownloadPostImageBytesMatch() throws Exception {
        AuthResult sessionA = registerUser("reproA");
        AuthResult sessionB = registerUser("reproB");

        FeedRecordingListener peerA = connectChat(sessionA.sessionToken());
        FeedRecordingListener peerB = connectChat(sessionB.sessionToken());

        RmiMediaClient mediaClientA = new RmiMediaClient("127.0.0.1", rmiPort);
        byte[] originalBytes = samplePng();
        UploadResult up = mediaClientA.uploadImageBytes(sessionA.sessionToken(), "post.png", originalBytes);
        assertTrue(up.ok(), "Upload thất bại: " + up.code() + " - " + up.message());
        assertTrue(MediaStorageService.isValidMediaId(up.mediaId()), "mediaId không hợp lệ: " + up.mediaId());

        String postContent = "Bai viet co anh RMI " + System.nanoTime();
        peerA.client.sendPost(
                sessionA.user().id(),
                sessionA.user().username(),
                sessionA.user().avatarUrl(),
                postContent,
                up.mediaId(),
                "now"
        );
        List<PostPayload> profilePosts = peerA.profilePosts.poll(5, TimeUnit.SECONDS);
        assertNotNull(profilePosts);
        assertTrue(profilePosts.stream().anyMatch(p -> postContent.equals(p.content()) && up.mediaId().equals(p.picture())));

        peerB.client.sendCommand(Protocol.GET_POST);
        List<PostPayload> feed = peerB.feedPosts.poll(5, TimeUnit.SECONDS);
        assertNotNull(feed);
        PostPayload target = feed.stream()
                .filter(p -> postContent.equals(p.content()))
                .findFirst()
                .orElse(null);
        assertNotNull(target, "Phiên B không nhận được bài viết qua getAllPosts");
        assertEquals(up.mediaId(), target.picture());

        RmiMediaClient mediaClientB = new RmiMediaClient("127.0.0.1", rmiPort);
        DownloadResult dl = mediaClientB.downloadImage(target.picture());
        assertTrue(dl.ok(), "Download thất bại: " + dl.code() + " - " + dl.message());
        assertArrayEquals(originalBytes, dl.data());
    }

    @Test
    void downloadReturnsNotFoundWhenServerRunsWithDifferentUploadsDir() throws Exception {
        AuthResult sessionA = registerUser("cwdA");
        AuthResult sessionB = registerUser("cwdB");

        FeedRecordingListener peerA = connectChat(sessionA.sessionToken());
        RmiMediaClient mediaClientA = new RmiMediaClient("127.0.0.1", rmiPort);
        byte[] originalBytes = samplePng();
        UploadResult up = mediaClientA.uploadImageBytes(sessionA.sessionToken(), "post.png", originalBytes);
        assertTrue(up.ok(), up.message());

        String postContent = "Bai viet lech uploads dir " + System.nanoTime();
        peerA.client.sendPost(
                sessionA.user().id(),
                sessionA.user().username(),
                sessionA.user().avatarUrl(),
                postContent,
                up.mediaId(),
                "now"
        );
        assertNotNull(peerA.profilePosts.poll(5, TimeUnit.SECONDS));

        for (ChatRmiClient c : openedClients) {
            c.disconnect();
        }
        openedClients.clear();
        rmiServer.stop();

        // Khởi chạy lại Server với thư mục uploads khác (mô phỏng chạy Server từ CWD khác)
        startServerWithUploadDir(uploadDirB);
        RmiAuthClient authClient2 = new RmiAuthClient("127.0.0.1", rmiPort);
        AuthResult loginB2 = authClient2.login(sessionB.user().username(), "Test@123");
        assertTrue(loginB2.ok(), loginB2.message());

        FeedRecordingListener peerB = connectChat(loginB2.sessionToken());
        peerB.client.sendCommand(Protocol.GET_POST);
        List<PostPayload> feed = peerB.feedPosts.poll(5, TimeUnit.SECONDS);
        assertNotNull(feed);
        PostPayload target = feed.stream()
                .filter(p -> postContent.equals(p.content()))
                .findFirst()
                .orElse(null);
        assertNotNull(target);
        assertEquals(up.mediaId(), target.picture());

        RmiMediaClient mediaClientB2 = new RmiMediaClient("127.0.0.1", rmiPort);
        DownloadResult dl = mediaClientB2.downloadImage(target.picture());
        assertFalse(dl.ok());
        assertEquals(Protocol.MEDIA_NOT_FOUND, dl.code());
    }

    private static final class FeedRecordingListener implements PacketListener {
        ChatRmiClient client;
        final BlockingQueue<List<PostPayload>> feedPosts = new LinkedBlockingQueue<>();
        final BlockingQueue<List<PostPayload>> profilePosts = new LinkedBlockingQueue<>();

        @Override public void onFeedPosts(List<PostPayload> posts) { feedPosts.offer(posts); }
        @Override public void onProfilePosts(List<PostPayload> posts) { profilePosts.offer(posts); }
        @Override public void onPostEdited(String postId, String newContent, String newImageUrl) {}
        @Override public void onPostDeleted(String postId) {}
        @Override public void onNewComment(String postId, String commentId, String userId, String username, String avatarUrl, String content, String createdAt) {}
        @Override public void onFriendList(List<FriendEntry> friends) {}
        @Override public void onFriendStatus(String friendId, boolean isOnline) {}
        @Override public void onFriendAccepted(String friendId, String friendName) {}
        @Override public void onFriendRemoved(String friendId, String friendName) {}
        @Override public void onSearchResults(List<UserSummary> users) {}
        @Override public void onSuggestedFriends(List<UserSummary> users) {}
        @Override public void onNewFriendRequest(String requesterId, String requesterName, String requesterAvatar) {}
        @Override public void onFriendRequests(List<UserSummary> requests) {}
        @Override public void onPrivateText(String senderId, String senderName, String msg) {}
        @Override public void onMessageHistory(String partnerId, List<HistoryMessage> messages, boolean error) {}
        @Override public void onPrivateImage(String senderId, String senderName, String imageName, byte[] imageData) {}
        @Override public void onPublicImage(String senderName, String imageName, byte[] imageData) {}
        @Override public void onPrivateFile(String senderId, String senderName, String fileName, byte[] fileData) {}
        @Override public void onPublicFile(String senderName, String fileName, byte[] fileData) {}
        @Override public void onPrivateVoice(String senderId, String senderName, String voiceName, byte[] voiceData) {}
        @Override public void onPublicVoice(String senderName, String voiceName, byte[] voiceData) {}
        @Override public void onPublicText(String senderId, String content) {}
        @Override public void onPublicEmoji(String senderName, String emoji) {}
        @Override public void onServerError(String errMsg) {}
        @Override public void onConnectionLost() {}
    }
}
