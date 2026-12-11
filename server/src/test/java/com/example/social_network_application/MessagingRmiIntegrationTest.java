package com.example.social_network_application;

import com.example.social_network_application.Database.DataBaseConnection;
import com.example.social_network_application.Rmi.Api.ChatService;
import com.example.social_network_application.Rmi.Api.ClientCallback;
import com.example.social_network_application.Rmi.Client.ChatRmiClient;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.FriendEntry;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.HistoryMessage;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.NotificationItem;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.PacketListener;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.PostPayload;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.UserSummary;
import com.example.social_network_application.Rmi.Client.RmiAuthClient;
import com.example.social_network_application.Rmi.Client.RmiAuthClient.AuthResult;
import com.example.social_network_application.Rmi.Dto.CommentDto;
import com.example.social_network_application.Rmi.Dto.NotificationDto;
import com.example.social_network_application.Rmi.Dto.UserProfileDto;
import com.example.social_network_application.Rmi.Security.RmiSerialFilter;
import com.example.social_network_application.Rmi.Security.TimeoutRMIClientSocketFactory;
import com.example.social_network_application.Server.Repository.AuthRepository;
import com.example.social_network_application.Server.Rmi.AuthServiceImpl;
import com.example.social_network_application.Server.Rmi.ChatServiceImpl;
import com.example.social_network_application.Server.Rmi.RmiServer;
import com.example.social_network_application.Server.Rmi.SessionRegistry;
import com.example.social_network_application.Server.Service.AuthRateLimiter;
import com.example.social_network_application.Server.Service.MediaStorageService;
import com.example.social_network_application.Server.Service.OtpService;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InvalidClassException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class MessagingRmiIntegrationTest {

    @TempDir
    Path tempUploadDir;

    private RmiServer rmiServer;
    private ChatServiceImpl chatServiceImpl;
    private SessionRegistry sessionRegistry;
    private int rmiPort;
    private int maxUserIdBefore;
    private int maxMessageIdBefore;
    private int maxPostIdBefore;
    private RmiAuthClient authClient;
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
            try (ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) FROM messages")) {
                if (rs.next()) maxMessageIdBefore = rs.getInt(1);
            }
            try (ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) FROM posts")) {
                if (rs.next()) maxPostIdBefore = rs.getInt(1);
            }
        }

        sessionRegistry = new SessionRegistry();
        MediaStorageService storage = new MediaStorageService(tempUploadDir);
        rmiServer = new RmiServer(0, 0, "127.0.0.1", sessionRegistry);
        rmiServer.setAuthService(new AuthServiceImpl(
                new AuthRepository(), new OtpService(), (to, otp) -> {}, new AuthRateLimiter(), storage, sessionRegistry
        ));
        chatServiceImpl = new ChatServiceImpl(sessionRegistry);
        rmiServer.setChatService(chatServiceImpl, chatServiceImpl::shutdown);
        rmiServer.start();

        rmiPort = rmiServer.getRegistryPort();
        assertTrue(rmiPort > 0);
        authClient = new RmiAuthClient("127.0.0.1", rmiPort);
    }

    @AfterEach
    void tearDown() throws Exception {
        for (ChatRmiClient client : openedClients) {
            client.disconnect();
        }
        if (rmiServer != null) {
            rmiServer.stop();
        }
        try (Connection conn = DataBaseConnection.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM messages WHERE id > ?")) {
                ps.setInt(1, maxMessageIdBefore);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM posts WHERE id > ?")) {
                ps.setInt(1, maxPostIdBefore);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM notifications WHERE user_id > ? OR actor_id > ?")) {
                ps.setInt(1, maxUserIdBefore);
                ps.setInt(2, maxUserIdBefore);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE id > ?")) {
                ps.setInt(1, maxUserIdBefore);
                ps.executeUpdate();
            }
        }
    }

    private AuthResult createUser(String prefix) {
        String s = prefix + "_" + System.nanoTime();
        AuthResult reg = authClient.register(s, "Test@123", s + "@example.com", "");
        assertTrue(reg.ok(), reg.message());
        return reg;
    }

    private TestPeer connectPeer(String sessionToken) {
        RecordingListener listener = new RecordingListener();
        ChatRmiClient client = new ChatRmiClient(listener);
        assertTrue(client.connect("127.0.0.1", rmiPort, sessionToken), "Client phải kết nối RMI thành công");
        openedClients.add(client);
        return new TestPeer(client, listener);
    }

    private record TestPeer(ChatRmiClient client, RecordingListener listener) {}

    private static final class RecordingListener implements PacketListener {
        final BlockingQueue<String> privateTexts = new LinkedBlockingQueue<>();
        final BlockingQueue<String> privateMedias = new LinkedBlockingQueue<>();
        final BlockingQueue<String> publicTexts = new LinkedBlockingQueue<>();
        final BlockingQueue<String> publicMedias = new LinkedBlockingQueue<>();
        final BlockingQueue<String> publicEmojis = new LinkedBlockingQueue<>();
        final BlockingQueue<List<HistoryMessage>> historyResults = new LinkedBlockingQueue<>();
        final BlockingQueue<List<PostPayload>> feedPosts = new LinkedBlockingQueue<>();
        final BlockingQueue<List<PostPayload>> profilePosts = new LinkedBlockingQueue<>();
        final BlockingQueue<String> editedPosts = new LinkedBlockingQueue<>();
        final BlockingQueue<String> deletedPosts = new LinkedBlockingQueue<>();
        final BlockingQueue<String> newComments = new LinkedBlockingQueue<>();
        final BlockingQueue<String> newCommentIds = new LinkedBlockingQueue<>();
        final BlockingQueue<String> editedComments = new LinkedBlockingQueue<>();
        final BlockingQueue<String> deletedComments = new LinkedBlockingQueue<>();
        final BlockingQueue<String> hiddenCommentEvents = new LinkedBlockingQueue<>();
        final BlockingQueue<List<NotificationItem>> notificationLists = new LinkedBlockingQueue<>();
        final BlockingQueue<NotificationItem> newNotifications = new LinkedBlockingQueue<>();
        final BlockingQueue<UserProfileDto> loadedProfiles = new LinkedBlockingQueue<>();
        final BlockingQueue<String> friendStatuses = new LinkedBlockingQueue<>();
        final BlockingQueue<String> friendRequestsReceived = new LinkedBlockingQueue<>();
        final BlockingQueue<String> friendAcceptedEvents = new LinkedBlockingQueue<>();
        final BlockingQueue<String> friendRemovedEvents = new LinkedBlockingQueue<>();
        final BlockingQueue<List<FriendEntry>> friendLists = new LinkedBlockingQueue<>();
        final BlockingQueue<List<UserSummary>> searchResults = new LinkedBlockingQueue<>();
        final BlockingQueue<List<UserSummary>> suggestedFriends = new LinkedBlockingQueue<>();
        final BlockingQueue<List<UserSummary>> friendRequestLists = new LinkedBlockingQueue<>();
        final BlockingQueue<List<UserSummary>> sentFriendRequestLists = new LinkedBlockingQueue<>();
        final BlockingQueue<String> serverErrors = new LinkedBlockingQueue<>();

        @Override public void onFeedPosts(List<PostPayload> posts) { feedPosts.offer(posts); }
        @Override public void onProfilePosts(List<PostPayload> posts) { profilePosts.offer(posts); }
        @Override public void onPostEdited(String postId, String newContent, String newImageUrl) {
            editedPosts.offer(postId + "|" + newContent + "|" + newImageUrl);
        }
        @Override public void onPostDeleted(String postId) { deletedPosts.offer(postId); }
        @Override public void onNewComment(String postId, String commentId, String userId, String username, String avatarUrl, String content, String createdAt) {
            newCommentIds.offer(commentId);
            newComments.offer(postId + "|" + username + "|" + content);
        }
        @Override public void onCommentEdited(String postId, String commentId, String newContent) {
            editedComments.offer(postId + "|" + commentId + "|" + newContent);
        }
        @Override public void onCommentDeleted(String postId, String commentId) {
            deletedComments.offer(postId + "|" + commentId);
        }
        @Override public void onCommentHiddenChanged(String postId, String commentId, boolean hidden) {
            hiddenCommentEvents.offer(postId + "|" + commentId + "|" + hidden);
        }
        @Override public void onNotifications(List<NotificationItem> items) { notificationLists.offer(items); }
        @Override public void onNewNotification(NotificationItem item) { newNotifications.offer(item); }
        @Override public void onProfileLoaded(UserProfileDto profile) { loadedProfiles.offer(profile); }
        @Override public void onFriendList(List<FriendEntry> friends) { friendLists.offer(friends); }
        @Override public void onFriendStatus(String friendId, boolean isOnline) {
            friendStatuses.offer(friendId + ":" + isOnline);
        }
        @Override public void onFriendAccepted(String friendId, String friendName) {
            friendAcceptedEvents.offer(friendId + ":" + friendName);
        }
        @Override public void onFriendRemoved(String friendId, String friendName) {
            friendRemovedEvents.offer(friendId + ":" + friendName);
        }
        @Override public void onSearchResults(List<UserSummary> users) { searchResults.offer(users); }
        @Override public void onSuggestedFriends(List<UserSummary> users) { suggestedFriends.offer(users); }
        @Override public void onNewFriendRequest(String requesterId, String requesterName, String requesterAvatar) {
            friendRequestsReceived.offer(requesterId + ":" + requesterName);
        }
        @Override public void onFriendRequests(List<UserSummary> requests) { friendRequestLists.offer(requests); }
        @Override public void onSentFriendRequests(List<UserSummary> requests) { sentFriendRequestLists.offer(requests); }
        @Override public void onPrivateText(String senderId, String senderName, String msg) {
            privateTexts.offer(senderId + "|" + senderName + "|" + msg);
        }
        @Override public void onMessageHistory(String partnerId, List<HistoryMessage> messages, boolean error) {
            assertFalse(error);
            historyResults.offer(messages);
        }
        @Override public void onPrivateImage(String senderId, String senderName, String imageName, byte[] imageData) {
            privateMedias.offer("IMAGE|" + imageName + "|" + imageData.length);
        }
        @Override public void onPublicImage(String senderName, String imageName, byte[] imageData) {
            publicMedias.offer("TONG_IMAGE|" + senderName + "|" + imageName + "|" + imageData.length);
        }
        @Override public void onPrivateFile(String senderId, String senderName, String fileName, byte[] fileData) {
            privateMedias.offer("FILE|" + fileName + "|" + fileData.length);
        }
        @Override public void onPublicFile(String senderName, String fileName, byte[] fileData) {
            publicMedias.offer("TONG_FILE|" + senderName + "|" + fileName + "|" + fileData.length);
        }
        @Override public void onPrivateVoice(String senderId, String senderName, String voiceName, byte[] voiceData) {
            privateMedias.offer("VOICE|" + voiceName + "|" + voiceData.length);
        }
        @Override public void onPublicVoice(String senderName, String voiceName, byte[] voiceData) {
            publicMedias.offer("TONG_VOICE|" + senderName + "|" + voiceName + "|" + voiceData.length);
        }
        @Override public void onPublicText(String senderId, String content) { publicTexts.offer(content); }
        @Override public void onPublicEmoji(String senderName, String emoji) {
            publicEmojis.offer(senderName + "|" + emoji);
        }
        @Override public void onServerError(String errMsg) { serverErrors.offer(errMsg); }
        @Override public void onConnectionLost() {}
    }

    @Test
    void privateAndPublicMessagingPlusHistoryRoundTrip() throws Exception {
        AuthResult aliceAuth = createUser("rmialice");
        AuthResult bobAuth = createUser("rmibob");
        String aliceId = aliceAuth.user().id();
        String bobId = bobAuth.user().id();

        TestPeer alice = connectPeer(aliceAuth.sessionToken());
        TestPeer bob = connectPeer(bobAuth.sessionToken());

        // Bỏ qua thông báo tham gia chat công khai
        alice.listener.publicTexts.clear();

        alice.client.sendCommand(Protocol.MESSAGE, bobId, "Xin chao qua RMI!");
        String received = bob.listener.privateTexts.poll(5, TimeUnit.SECONDS);
        assertEquals(aliceId + "|" + aliceAuth.user().username() + "|Xin chao qua RMI!", received);

        byte[] sampleBytes = "binary-payload-123".getBytes(StandardCharsets.UTF_8);
        alice.client.sendMedia(false, null, Protocol.IMAGE, bobId, "pic.png", sampleBytes);
        alice.client.sendMedia(false, null, Protocol.FILE, bobId, "doc.txt", sampleBytes);
        alice.client.sendMedia(false, null, Protocol.VOICE, bobId, "v.wav", sampleBytes);

        assertEquals("IMAGE|pic.png|" + sampleBytes.length, bob.listener.privateMedias.poll(5, TimeUnit.SECONDS));
        assertEquals("FILE|doc.txt|" + sampleBytes.length, bob.listener.privateMedias.poll(5, TimeUnit.SECONDS));
        assertEquals("VOICE|v.wav|" + sampleBytes.length, bob.listener.privateMedias.poll(5, TimeUnit.SECONDS));

        bob.client.sendCommand(Protocol.GET_MESSAGES, aliceId);
        List<HistoryMessage> history = bob.listener.historyResults.poll(5, TimeUnit.SECONDS);
        assertNotNull(history);
        assertEquals(4, history.size());
        assertEquals(Protocol.MESSAGE, history.get(0).msgType());
        assertEquals("Xin chao qua RMI!", new String(history.get(0).content(), StandardCharsets.UTF_8));
        assertEquals(Protocol.IMAGE, history.get(1).msgType());
        assertEquals(Protocol.FILE, history.get(2).msgType());
        assertEquals(Protocol.VOICE, history.get(3).msgType());

        alice.client.sendCommand(Protocol.TONG, "Hello Room");
        assertEquals(aliceAuth.user().username() + ": Hello Room", bob.listener.publicTexts.poll(5, TimeUnit.SECONDS));

        alice.client.sendCommand(Protocol.TONG_EMOJI, ":wave:");
        assertEquals(aliceAuth.user().username() + "|:wave:", bob.listener.publicEmojis.poll(5, TimeUnit.SECONDS));

        alice.client.sendMedia(true, Protocol.TONG_IMAGE, null, null, "room.png", sampleBytes);
        assertEquals("TONG_IMAGE|" + aliceAuth.user().username() + "|room.png|" + sampleBytes.length,
                bob.listener.publicMedias.poll(5, TimeUnit.SECONDS));
    }

    @Test
    void multiDeviceLoginDeliversToAllSessionsAndTracksOfflineOnLastDisconnect() throws Exception {
        AuthResult userA = createUser("rmimultiA");
        AuthResult userB = createUser("rmimultiB");

        // Kết bạn trước qua 2 phiên tạm hoặc session A1 & B
        AuthResult loginA1 = authClient.login(userA.user().username(), "Test@123");
        AuthResult loginA2 = authClient.login(userA.user().username(), "Test@123");
        assertTrue(loginA1.ok() && loginA2.ok());
        assertNotEquals(loginA1.sessionToken(), loginA2.sessionToken());

        TestPeer peerB = connectPeer(userB.sessionToken());
        TestPeer peerA1 = connectPeer(loginA1.sessionToken());
        TestPeer peerA2 = connectPeer(loginA2.sessionToken());

        peerB.client.sendCommand(Protocol.ADD_FRIEND, userA.user().id());
        assertNotNull(peerA1.listener.friendRequestsReceived.poll(5, TimeUnit.SECONDS));
        peerA1.client.sendCommand(Protocol.ACCEPT_FRIEND, userB.user().id());
        assertNotNull(peerB.listener.friendAcceptedEvents.poll(5, TimeUnit.SECONDS));
        peerB.listener.friendStatuses.clear();

        // User B nhắn -> cả 2 thiết bị A1 và A2 phải nhận được
        peerB.client.sendCommand(Protocol.MESSAGE, userA.user().id(), "Da thiet bi");
        assertTrue(peerA1.listener.privateTexts.poll(5, TimeUnit.SECONDS).endsWith("|Da thiet bi"));
        assertTrue(peerA2.listener.privateTexts.poll(5, TimeUnit.SECONDS).endsWith("|Da thiet bi"));

        // Đóng 1 thiết bị A1 -> User A vẫn còn A2 nên KHÔNG báo offline
        peerA1.client.disconnect();
        assertNull(peerB.listener.friendStatuses.poll(400, TimeUnit.MILLISECONDS));
        assertTrue(sessionRegistry.isUserOnline(userA.user().id()));

        // Đóng thiết bị cuối A2 -> bạn B nhận onFriendStatus(false)
        peerA2.client.disconnect();
        assertEquals(userA.user().id() + ":false", peerB.listener.friendStatuses.poll(5, TimeUnit.SECONDS));
        assertFalse(sessionRegistry.isUserOnline(userA.user().id()));
    }

    @Test
    void friendsAndPostsCrudWithRealtimeCallbacks() throws Exception {
        AuthResult aliceAuth = createUser("rmisocA");
        AuthResult bobAuth = createUser("rmisocB");
        String aliceId = aliceAuth.user().id();
        String bobId = bobAuth.user().id();

        TestPeer alice = connectPeer(aliceAuth.sessionToken());
        TestPeer bob = connectPeer(bobAuth.sessionToken());

        // Search + Friend flow
        alice.client.sendCommand(Protocol.SEARCH_USERS, bobAuth.user().username());
        List<UserSummary> search = alice.listener.searchResults.poll(5, TimeUnit.SECONDS);
        assertNotNull(search);
        assertTrue(search.stream().anyMatch(u -> u.id().equals(bobId)));

        alice.client.sendCommand(Protocol.ADD_FRIEND, bobId);
        assertEquals(aliceId + ":" + aliceAuth.user().username(),
                bob.listener.friendRequestsReceived.poll(5, TimeUnit.SECONDS));

        // Kiểm tra lời mời đã gửi + thu hồi + chặn acceptFriend trái phép
        alice.client.sendCommand(Protocol.GET_SENT_FRIEND_REQUESTS);
        List<UserSummary> sentReqs = alice.listener.sentFriendRequestLists.poll(5, TimeUnit.SECONDS);
        assertNotNull(sentReqs);
        assertTrue(sentReqs.stream().anyMatch(u -> u.id().equals(bobId)));

        alice.client.sendCommand(Protocol.CANCEL_FRIEND_REQUEST, bobId);
        List<UserSummary> afterCancelReqs = bob.listener.friendRequestLists.poll(5, TimeUnit.SECONDS);
        assertNotNull(afterCancelReqs);
        assertTrue(afterCancelReqs.stream().noneMatch(u -> u.id().equals(aliceId)));
        assertThrows(java.io.IOException.class, () -> bob.client.sendCommand(Protocol.ACCEPT_FRIEND, aliceId));
        assertTrue(bob.client.isConnected());

        // Gửi lại lời mời và chấp nhận
        alice.client.sendCommand(Protocol.ADD_FRIEND, bobId);
        assertEquals(aliceId + ":" + aliceAuth.user().username(),
                bob.listener.friendRequestsReceived.poll(5, TimeUnit.SECONDS));

        bob.client.sendCommand(Protocol.GET_FRIEND_REQUESTS);
        List<UserSummary> reqs = bob.listener.friendRequestLists.poll(5, TimeUnit.SECONDS);
        assertNotNull(reqs);
        assertTrue(reqs.stream().anyMatch(u -> u.id().equals(aliceId)));

        bob.client.sendCommand(Protocol.ACCEPT_FRIEND, aliceId);
        assertNotNull(alice.listener.friendAcceptedEvents.poll(5, TimeUnit.SECONDS));

        bob.client.sendCommand(Protocol.GET_FRIENDS);
        List<FriendEntry> friends = bob.listener.friendLists.poll(5, TimeUnit.SECONDS);
        assertNotNull(friends);
        assertTrue(friends.stream().anyMatch(f -> f.id().equals(aliceId) && f.online()));

        // Posts + Comments + Edit + Delete broadcast
        alice.client.sendPost(aliceId, aliceAuth.user().username(), "", "RMI Post 1", "", "now");
        List<PostPayload> ownPosts = alice.listener.profilePosts.poll(5, TimeUnit.SECONDS);
        assertNotNull(ownPosts);
        assertFalse(ownPosts.isEmpty());
        String postId = ownPosts.get(0).postId();

        bob.client.sendCommand(Protocol.GET_POST);
        List<PostPayload> feed = bob.listener.feedPosts.poll(5, TimeUnit.SECONDS);
        assertNotNull(feed);
        assertTrue(feed.stream().anyMatch(p -> p.postId().equals(postId)));

        bob.client.sendCommand(Protocol.ADD_COMMENT, postId, "Hay qua");
        assertEquals(postId + "|" + bobAuth.user().username() + "|Hay qua",
                alice.listener.newComments.poll(5, TimeUnit.SECONDS));

        // Kiểm tra phân quyền server: Bob không thể sửa hoặc xóa bài viết của Alice
        assertThrows(java.io.IOException.class,
                () -> bob.client.sendCommand(Protocol.EDIT_POST, postId, "Hack edit", ""));
        assertThrows(java.io.IOException.class,
                () -> bob.client.sendCommand(Protocol.DELETE_POST, postId));
        assertTrue(bob.client.isConnected());

        alice.client.sendCommand(Protocol.EDIT_POST, postId, "RMI Post Edited", "");
        assertEquals(postId + "|RMI Post Edited|", bob.listener.editedPosts.poll(5, TimeUnit.SECONDS));

        alice.client.sendCommand(Protocol.DELETE_POST, postId);
        assertEquals(postId, bob.listener.deletedPosts.poll(5, TimeUnit.SECONDS));

        // Remove friend
        alice.client.sendCommand(Protocol.REMOVE_FRIEND, bobId);
        assertEquals(aliceId + ":" + aliceAuth.user().username(),
                bob.listener.friendRemovedEvents.poll(5, TimeUnit.SECONDS));
    }

    @Test
    void commentPermissionsNotificationsAndProfileUpdateEndToEnd() throws Exception {
        AuthResult aliceAuth = createUser("rmiprmA");
        AuthResult bobAuth = createUser("rmiprmB");
        AuthResult charlieAuth = createUser("rmiprmC");
        String aliceId = aliceAuth.user().id();
        String bobId = bobAuth.user().id();

        TestPeer alice = connectPeer(aliceAuth.sessionToken());
        TestPeer bob = connectPeer(bobAuth.sessionToken());
        TestPeer charlie = connectPeer(charlieAuth.sessionToken());

        // Alice đăng bài
        alice.client.sendPost(aliceId, aliceAuth.user().username(), "", "Post phan quyen", "", "now");
        List<PostPayload> ownPosts = alice.listener.profilePosts.poll(5, TimeUnit.SECONDS);
        assertNotNull(ownPosts);
        assertFalse(ownPosts.isEmpty());
        String postId = ownPosts.get(0).postId();

        alice.listener.newNotifications.clear();
        alice.listener.newCommentIds.clear();

        // Bob bình luận -> Alice nhận bình luận realtime + thông báo mới
        bob.client.sendCommand(Protocol.ADD_COMMENT, postId, "Binh luan ban dau");
        String commentId1 = alice.listener.newCommentIds.poll(5, TimeUnit.SECONDS);
        assertNotNull(commentId1);
        assertFalse(commentId1.isBlank());

        NotificationItem commentNotif = alice.listener.newNotifications.poll(5, TimeUnit.SECONDS);
        assertNotNull(commentNotif);
        assertEquals(Protocol.NOTIF_POST_COMMENT, commentNotif.type());
        assertEquals(bobId, commentNotif.actorId());
        assertEquals(postId, commentNotif.referenceId());
        assertFalse(commentNotif.read());

        alice.client.sendCommand(Protocol.GET_NOTIFICATIONS);
        List<NotificationItem> aliceNotifs = alice.listener.notificationLists.poll(5, TimeUnit.SECONDS);
        assertNotNull(aliceNotifs);
        assertTrue(aliceNotifs.stream().anyMatch(n -> n.id().equals(commentNotif.id()) && !n.read()));

        alice.client.sendCommand(Protocol.MARK_NOTIFICATION_READ, commentNotif.id());
        alice.client.sendCommand(Protocol.GET_NOTIFICATIONS);
        List<NotificationItem> aliceNotifsAfterRead = alice.listener.notificationLists.poll(5, TimeUnit.SECONDS);
        assertNotNull(aliceNotifsAfterRead);
        assertTrue(aliceNotifsAfterRead.stream().anyMatch(n -> n.id().equals(commentNotif.id()) && n.read()));

        // Phân quyền sửa/ẩn/xóa bình luận trên server
        assertThrows(java.io.IOException.class, () -> alice.client.editComment(commentId1, "Chu bai sua cmt"));
        assertThrows(java.io.IOException.class, () -> bob.client.setCommentHidden(commentId1, true));
        assertThrows(java.io.IOException.class, () -> charlie.client.editComment(commentId1, "Nguoi la sua"));
        assertThrows(java.io.IOException.class, () -> charlie.client.setCommentHidden(commentId1, true));
        assertThrows(java.io.IOException.class, () -> charlie.client.deleteComment(commentId1));
        assertTrue(alice.client.isConnected());
        assertTrue(bob.client.isConnected());
        assertTrue(charlie.client.isConnected());

        // Người bình luận chỉnh sửa bình luận của chính mình
        bob.client.editComment(commentId1, "Binh luan da chinh sua");
        assertEquals(postId + "|" + commentId1 + "|Binh luan da chinh sua",
                alice.listener.editedComments.poll(5, TimeUnit.SECONDS));

        // Chủ bài viết ẩn và hiện lại bình luận + Bob nhận thông báo khi bị ẩn
        bob.listener.newNotifications.clear();
        alice.client.setCommentHidden(commentId1, true);
        assertEquals(postId + "|" + commentId1 + "|true",
                bob.listener.hiddenCommentEvents.poll(5, TimeUnit.SECONDS));
        NotificationItem hiddenNotif = bob.listener.newNotifications.poll(5, TimeUnit.SECONDS);
        assertNotNull(hiddenNotif);
        assertEquals(Protocol.NOTIF_COMMENT_HIDDEN, hiddenNotif.type());

        alice.client.sendCommand(Protocol.GET_POST);
        List<PostPayload> postsWhileHidden = alice.listener.feedPosts.poll(5, TimeUnit.SECONDS);
        assertNotNull(postsWhileHidden);
        PostPayload targetPost = postsWhileHidden.stream().filter(p -> p.postId().equals(postId)).findFirst().orElseThrow();
        assertTrue(targetPost.comments().stream().anyMatch(c -> c.id().equals(commentId1) && c.hidden()));

        alice.client.setCommentHidden(commentId1, false);
        assertEquals(postId + "|" + commentId1 + "|false",
                bob.listener.hiddenCommentEvents.poll(5, TimeUnit.SECONDS));

        // Chủ bài viết xóa bình luận của người khác -> Bob nhận realtime delete + thông báo
        bob.listener.newNotifications.clear();
        alice.client.deleteComment(commentId1);
        assertEquals(postId + "|" + commentId1, bob.listener.deletedComments.poll(5, TimeUnit.SECONDS));
        NotificationItem deletedNotif = bob.listener.newNotifications.poll(5, TimeUnit.SECONDS);
        assertNotNull(deletedNotif);
        assertEquals(Protocol.NOTIF_COMMENT_DELETED, deletedNotif.type());

        bob.client.sendCommand(Protocol.MARK_ALL_NOTIFICATIONS_READ);
        bob.client.sendCommand(Protocol.GET_NOTIFICATIONS);
        List<NotificationItem> bobNotifsRead = bob.listener.notificationLists.poll(5, TimeUnit.SECONDS);
        assertNotNull(bobNotifsRead);
        assertTrue(bobNotifsRead.stream().allMatch(NotificationItem::read));

        // Người bình luận xóa chính bình luận của bản thân
        alice.listener.newCommentIds.clear();
        bob.client.sendCommand(Protocol.ADD_COMMENT, postId, "Se tu xoa");
        String commentId2 = alice.listener.newCommentIds.poll(5, TimeUnit.SECONDS);
        assertNotNull(commentId2);
        bob.client.deleteComment(commentId2);
        assertEquals(postId + "|" + commentId2, alice.listener.deletedComments.poll(5, TimeUnit.SECONDS));

        // Cập nhật hồ sơ cá nhân & tùy chọn hiển thị
        UserProfileDto currentProfile = alice.client.getMyProfile();
        assertNotNull(currentProfile);
        UserProfileDto updated = alice.client.updateMyProfile(new UserProfileDto(
                aliceId,
                aliceAuth.user().username(),
                aliceAuth.user().email(),
                "",
                "Alice Ten Moi",
                "Lap trinh JavaFX",
                "0909123456",
                "Ha Noi",
                false,
                true,
                true,
                false
        ));
        assertNotNull(updated);
        assertEquals("Alice Ten Moi", updated.displayName());
        assertFalse(updated.showEmail());
        assertTrue(updated.showBio());
        assertTrue(updated.showPhone());
        assertFalse(updated.showLocation());

        UserProfileDto reloaded = alice.client.getMyProfile();
        assertEquals("Alice Ten Moi", reloaded.displayName());
        assertEquals("Lap trinh JavaFX", reloaded.bio());
        assertEquals("0909123456", reloaded.phone());
        assertEquals("Ha Noi", reloaded.location());
        assertFalse(reloaded.showEmail());
        assertTrue(reloaded.showBio());
        assertTrue(reloaded.showPhone());
        assertFalse(reloaded.showLocation());
    }

    @Test
    void brokenCallbackIsCleanedUpWithoutBlockingOtherClients() throws Exception {
        AuthResult aliceAuth = createUser("rmideadA");
        AuthResult bobAuth = createUser("rmideadB");
        String deadToken = aliceAuth.sessionToken();

        // Export 1 callback rồi đột ngột unexport mà không gọi disconnect()
        RecordingListener deadListener = new RecordingListener();
        ClientCallback rawDeadImpl = new DeadTestCallback(deadListener);
        ClientCallback deadStub = (ClientCallback) UnicastRemoteObject.exportObject(
                rawDeadImpl, 0,
                new TimeoutRMIClientSocketFactory(Constants.RMI_CONNECT_TIMEOUT_MS, Constants.RMI_READ_TIMEOUT_MS),
                null,
                RmiSerialFilter.callbackFilter()
        );
        Registry reg = LocateRegistry.getRegistry("127.0.0.1", rmiPort,
                new TimeoutRMIClientSocketFactory(Constants.RMI_CONNECT_TIMEOUT_MS, Constants.RMI_READ_TIMEOUT_MS));
        ChatService svc = (ChatService) reg.lookup(Constants.RMI_CHAT_SERVICE);
        assertTrue(svc.registerSession(deadToken, deadStub));

        TestPeer bob = connectPeer(bobAuth.sessionToken());
        bob.listener.publicTexts.clear();

        // Tắt nóng callback của Alice
        UnicastRemoteObject.unexportObject(rawDeadImpl, true);

        // Bob nhắn công khai -> Server cố đẩy sang Alice, gặp RemoteException và gỡ session chết sạch sẽ
        bob.client.sendCommand(Protocol.TONG, "Ping room");

        long deadline = System.currentTimeMillis() + 5000;
        while (sessionRegistry.validate(deadToken) != null && System.currentTimeMillis() < deadline) {
            Thread.sleep(30);
        }
        assertNull(sessionRegistry.validate(deadToken), "Phiên có callback hỏng phải bị gỡ bỏ");
        assertFalse(sessionRegistry.isUserOnline(aliceAuth.user().id()));
    }

    @Test
    void rejectsInvalidSessionTokenOversizedPayloadAndUntrustedObjects() throws Exception {
        AuthResult aliceAuth = createUser("rmisec");
        TestPeer alice = connectPeer(aliceAuth.sessionToken());

        Registry reg = LocateRegistry.getRegistry("127.0.0.1", rmiPort,
                new TimeoutRMIClientSocketFactory(Constants.RMI_CONNECT_TIMEOUT_MS, Constants.RMI_READ_TIMEOUT_MS));
        ChatService svc = (ChatService) reg.lookup(Constants.RMI_CHAT_SERVICE);

        assertThrows(RemoteException.class, () -> svc.sendPublicText("invalid-token-xyz", "hack"));
        assertFalse(svc.registerSession("invalid-token-xyz", null));

        byte[] over10Mb = new byte[(int) Constants.MAX_FILE_SIZE + 1];
        assertThrows(RemoteException.class, () -> svc.sendPublicFile(aliceAuth.sessionToken(), "huge.bin", over10Mb));
        String err = alice.listener.serverErrors.poll(5, TimeUnit.SECONDS);
        assertNotNull(err);
        assertTrue(err.contains("10MB"));

        // Kiểm tra ObjectInputFilter chatFilter cho phép DTO + ClientCallback proxy, chặn HashMap
        byte[] maliciousBytes;
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             ObjectOutputStream oos = new ObjectOutputStream(bos)) {
            oos.writeObject(new HashMap<>(Map.of("x", "y")));
            maliciousBytes = bos.toByteArray();
        }
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(maliciousBytes))) {
            ois.setObjectInputFilter(RmiSerialFilter.chatFilter());
            assertThrows(InvalidClassException.class, ois::readObject);
        }
    }

    private static final class DeadTestCallback implements ClientCallback {
        private final RecordingListener l;
        DeadTestCallback(RecordingListener l) { this.l = l; }
        @Override public void ping() {}
        @Override public void onPostEdited(String postId, String newContent, String newImageUrl) {}
        @Override public void onPostDeleted(String postId) {}
        @Override public void onNewComment(CommentDto comment) {}
        @Override public void onCommentEdited(String postId, String commentId, String newContent) {}
        @Override public void onCommentDeleted(String postId, String commentId) {}
        @Override public void onCommentHiddenChanged(String postId, String commentId, boolean hidden) {}
        @Override public void onNewNotification(NotificationDto notification) {}
        @Override public void onFriendList(List<com.example.social_network_application.Rmi.Dto.FriendEntryDto> friends) {}
        @Override public void onFriendStatus(String friendId, boolean isOnline) {}
        @Override public void onFriendAccepted(String friendId, String friendName) {}
        @Override public void onFriendRemoved(String friendId, String friendName) {}
        @Override public void onSuggestedFriends(List<com.example.social_network_application.Rmi.Dto.UserSummaryDto> users) {}
        @Override public void onNewFriendRequest(String requesterId, String requesterName, String requesterAvatar) {}
        @Override public void onFriendRequests(List<com.example.social_network_application.Rmi.Dto.UserSummaryDto> requests) {}
        @Override public void onPrivateText(String senderId, String senderName, String msg) { l.onPrivateText(senderId, senderName, msg); }
        @Override public void onPrivateImage(String senderId, String senderName, String imageName, byte[] imageData) {}
        @Override public void onPublicImage(String senderName, String imageName, byte[] imageData) {}
        @Override public void onPrivateFile(String senderId, String senderName, String fileName, byte[] fileData) {}
        @Override public void onPublicFile(String senderName, String fileName, byte[] fileData) {}
        @Override public void onPrivateVoice(String senderId, String senderName, String voiceName, byte[] voiceData) {}
        @Override public void onPublicVoice(String senderName, String voiceName, byte[] voiceData) {}
        @Override public void onPublicText(String senderId, String content) { l.onPublicText(senderId, content); }
        @Override public void onPublicEmoji(String senderName, String emoji) {}
        @Override public void onServerError(String errMsg) {}
    }
}
