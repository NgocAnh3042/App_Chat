package com.example.social_network_application.Rmi.Client;

import com.example.social_network_application.Client.Config.ServerConfig;
import com.example.social_network_application.Rmi.Api.ChatService;
import com.example.social_network_application.Rmi.Api.ClientCallback;
import com.example.social_network_application.Rmi.Dto.CommentDto;
import com.example.social_network_application.Rmi.Dto.FriendEntryDto;
import com.example.social_network_application.Rmi.Dto.HistoryMessageDto;
import com.example.social_network_application.Rmi.Dto.NotificationDto;
import com.example.social_network_application.Rmi.Dto.PostDto;
import com.example.social_network_application.Rmi.Dto.UserProfileDto;
import com.example.social_network_application.Rmi.Dto.UserSummaryDto;
import com.example.social_network_application.Rmi.Security.RmiNetworkUtil;
import com.example.social_network_application.Rmi.Security.RmiSerialFilter;
import com.example.social_network_application.Rmi.Security.TimeoutRMIClientSocketFactory;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;

import java.io.EOFException;
import java.io.IOException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.rmi.ConnectException;
import java.rmi.ConnectIOException;
import java.rmi.MarshalException;
import java.rmi.NoSuchObjectException;
import java.rmi.RemoteException;
import java.rmi.ServerException;
import java.rmi.StubNotFoundException;
import java.rmi.UnknownHostException;
import java.rmi.UnmarshalException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Client giao tiếp Chat, Bài viết, Bình luận, Thông báo, Hồ sơ, Bạn bè và Callback realtime qua Java RMI.
 */
public class ChatRmiClient {

    public record CommentPayload(
            String id,
            String userId,
            String username,
            String avatarUrl,
            String content,
            String createdAt,
            boolean hidden) {}

    public record PostPayload(
            String postId,
            String authorId,
            String username,
            String avatarUrl,
            String content,
            String picture,
            String createdAt,
            List<CommentPayload> comments) {}

    public record FriendEntry(String id, String name, String avatarUrl, boolean online) {}

    public record UserSummary(String id, String name, String avatarUrl) {}

    public record HistoryMessage(String senderId, String msgType, byte[] content, String fileName) {}

    public record NotificationItem(
            String id,
            String actorId,
            String actorName,
            String actorAvatarUrl,
            String type,
            String referenceId,
            String message,
            boolean read,
            String createdAt) {}

    public interface PacketListener {
        void onFeedPosts(List<PostPayload> posts);
        void onProfilePosts(List<PostPayload> posts);
        void onPostEdited(String postId, String newContent, String newImageUrl);
        void onPostDeleted(String postId);
        void onNewComment(String postId, String commentId, String userId, String username, String avatarUrl, String content, String createdAt);
        default void onCommentEdited(String postId, String commentId, String newContent) {}
        default void onCommentDeleted(String postId, String commentId) {}
        default void onCommentHiddenChanged(String postId, String commentId, boolean hidden) {}
        default void onNotifications(List<NotificationItem> notifications) {}
        default void onNewNotification(NotificationItem notification) {}
        default void onProfileLoaded(UserProfileDto profile) {}
        void onFriendList(List<FriendEntry> friends);
        void onFriendStatus(String friendId, boolean isOnline);
        void onFriendAccepted(String friendId, String friendName);
        void onFriendRemoved(String friendId, String friendName);
        void onSearchResults(List<UserSummary> users);
        void onSuggestedFriends(List<UserSummary> users);
        void onNewFriendRequest(String requesterId, String requesterName, String requesterAvatar);
        void onFriendRequests(List<UserSummary> requests);
        default void onSentFriendRequests(List<UserSummary> requests) {}
        void onPrivateText(String senderId, String senderName, String msg);
        void onMessageHistory(String partnerId, List<HistoryMessage> messages, boolean error);
        void onPrivateImage(String senderId, String senderName, String imageName, byte[] imageData);
        void onPublicImage(String senderName, String imageName, byte[] imageData);
        void onPrivateFile(String senderId, String senderName, String fileName, byte[] fileData);
        void onPublicFile(String senderName, String fileName, byte[] fileData);
        void onPrivateVoice(String senderId, String senderName, String voiceName, byte[] voiceData);
        void onPublicVoice(String senderName, String voiceName, byte[] voiceData);
        void onPublicText(String senderId, String content);
        void onPublicEmoji(String senderName, String emoji);
        void onServerError(String errMsg);
        default void onQueryError(String command, String errorMessage) {
            onServerError(errorMessage);
        }
        void onConnectionLost();
    }

    private final PacketListener listener;
    private volatile ChatService chatService;
    private volatile String sessionToken;
    private volatile ClientCallbackImpl callbackImpl;
    private ScheduledExecutorService heartbeatExecutor;
    private ExecutorService queryExecutor;
    private final AtomicBoolean connected = new AtomicBoolean(false);
    private final AtomicBoolean disconnectNotified = new AtomicBoolean(false);

    public ChatRmiClient(PacketListener listener) {
        this.listener = listener;
    }

    public boolean connect(String host, int rmiPort, String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            System.err.println("[RMI CLIENT] Thiếu sessionToken khi kết nối chat.");
            return false;
        }
        try {
            RmiNetworkUtil.configureClientHostname(host, rmiPort);
            TimeoutRMIClientSocketFactory csf = new TimeoutRMIClientSocketFactory(
                    Constants.RMI_CONNECT_TIMEOUT_MS, Constants.RMI_READ_TIMEOUT_MS
            );
            Registry registry = LocateRegistry.getRegistry(host, rmiPort, csf);
            this.chatService = (ChatService) registry.lookup(Constants.RMI_CHAT_SERVICE);
            this.sessionToken = sessionToken;

            this.callbackImpl = new ClientCallbackImpl();
            int cbPort = ServerConfig.getClientCallbackPort();
            ClientCallback callbackStub = (ClientCallback) UnicastRemoteObject.exportObject(
                    callbackImpl,
                    cbPort,
                    csf,
                    null,
                    RmiSerialFilter.callbackFilter()
            );

            boolean registered = chatService.registerSession(sessionToken, callbackStub);
            if (!registered) {
                unexportCallbackQuietly();
                System.err.println("[RMI CLIENT] Đăng ký phiên RMI bị từ chối.");
                return false;
            }

            this.connected.set(true);
            this.disconnectNotified.set(false);
            this.queryExecutor = Executors.newCachedThreadPool(r -> {
                Thread t = new Thread(r, "rmi-client-worker");
                t.setDaemon(true);
                return t;
            });
            this.heartbeatExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "rmi-client-heartbeat");
                t.setDaemon(true);
                return t;
            });
            this.heartbeatExecutor.scheduleAtFixedRate(
                    this::sendHeartbeat,
                    Constants.RMI_HEARTBEAT_INTERVAL_MS,
                    Constants.RMI_HEARTBEAT_INTERVAL_MS,
                    TimeUnit.MILLISECONDS
            );
            return true;
        } catch (Exception e) {
            unexportCallbackQuietly();
            System.err.println("[RMI CLIENT] Không thể kết nối tới RMI server " + host + ":" + rmiPort + ": " + e.getMessage());
            return false;
        }
    }

    public void sendInitialHandshake() {
        if (!isConnected() || queryExecutor == null) {
            return;
        }
        queryExecutor.submit(() -> {
            try {
                listener.onProfileLoaded(chatService.getMyProfile(sessionToken));
                listener.onFriendList(mapFriends(chatService.getFriends(sessionToken)));
                listener.onFriendRequests(mapUserSummaries(chatService.getFriendRequests(sessionToken)));
                listener.onSentFriendRequests(mapUserSummaries(chatService.getSentFriendRequests(sessionToken)));
                listener.onSuggestedFriends(mapUserSummaries(chatService.getSuggestedFriends(sessionToken)));
                listener.onNotifications(mapNotifications(chatService.getNotifications(sessionToken)));
            } catch (Exception e) {
                if (isTransportOrSessionFailure(e)) {
                    handleRemoteFailure(e);
                } else {
                    listener.onQueryError("INITIAL_HANDSHAKE", extractCleanMessage(e));
                }
            }
        });
    }

    public boolean isConnected() {
        return connected.get() && chatService != null && sessionToken != null;
    }

    public void sendCommand(String... parts) throws IOException {
        if (!isConnected()) {
            throw new IOException("Mất kết nối với máy chủ.");
        }
        if (parts == null || parts.length == 0) {
            return;
        }
        String cmd = parts[0];
        try {
            switch (cmd) {
                case Protocol.GET_POST -> runQueryAsync(cmd, () -> {
                    List<PostDto> posts = chatService.getAllPosts(sessionToken);
                    listener.onFeedPosts(mapPosts(posts));
                });
                case Protocol.POST_TCN -> runQueryAsync(cmd, () -> {
                    List<PostDto> posts = chatService.getUserPosts(sessionToken);
                    listener.onProfilePosts(mapPosts(posts));
                });
                case Protocol.ADD_COMMENT -> chatService.addComment(sessionToken, arg(parts, 1), arg(parts, 2));
                case Protocol.EDIT_COMMENT -> chatService.editComment(sessionToken, arg(parts, 1), arg(parts, 2));
                case Protocol.DELETE_COMMENT -> chatService.deleteComment(sessionToken, arg(parts, 1));
                case Protocol.HIDE_COMMENT -> chatService.setCommentHidden(sessionToken, arg(parts, 1), Boolean.parseBoolean(arg(parts, 2)));
                case Protocol.EDIT_POST -> chatService.editPost(sessionToken, arg(parts, 1), arg(parts, 2), arg(parts, 3));
                case Protocol.DELETE_POST -> chatService.deletePost(sessionToken, arg(parts, 1));
                case Protocol.MESSAGE -> chatService.sendPrivateText(sessionToken, arg(parts, 1), arg(parts, 2));
                case Protocol.TONG -> chatService.sendPublicText(sessionToken, arg(parts, 1));
                case Protocol.TONG_EMOJI -> chatService.sendPublicEmoji(sessionToken, arg(parts, 1));
                case Protocol.GET_MESSAGES -> {
                    String partnerId = arg(parts, 1);
                    runQueryAsync(cmd, () -> {
                        try {
                            List<HistoryMessageDto> history = chatService.getMessages(sessionToken, partnerId);
                            listener.onMessageHistory(partnerId, mapHistory(history), false);
                        } catch (Exception ex) {
                            if (isTransportOrSessionFailure(ex)) {
                                handleRemoteFailure(ex);
                            }
                            listener.onMessageHistory(partnerId, List.of(), true);
                        }
                    });
                }
                case Protocol.GET_FRIENDS -> runQueryAsync(cmd, () ->
                        listener.onFriendList(mapFriends(chatService.getFriends(sessionToken))));
                case Protocol.GET_FRIEND_REQUESTS -> runQueryAsync(cmd, () ->
                        listener.onFriendRequests(mapUserSummaries(chatService.getFriendRequests(sessionToken))));
                case Protocol.GET_SENT_FRIEND_REQUESTS -> runQueryAsync(cmd, () ->
                        listener.onSentFriendRequests(mapUserSummaries(chatService.getSentFriendRequests(sessionToken))));
                case Protocol.GET_SUGGESTED_FRIENDS -> runQueryAsync(cmd, () ->
                        listener.onSuggestedFriends(mapUserSummaries(chatService.getSuggestedFriends(sessionToken))));
                case Protocol.SEARCH_USERS -> {
                    String query = arg(parts, 1);
                    runQueryAsync(cmd, () ->
                            listener.onSearchResults(mapUserSummaries(chatService.searchUsers(sessionToken, query))));
                }
                case Protocol.ADD_FRIEND -> chatService.addFriend(sessionToken, arg(parts, 1));
                case Protocol.ACCEPT_FRIEND -> chatService.acceptFriend(sessionToken, arg(parts, 1));
                case Protocol.REJECT_FRIEND -> chatService.rejectFriend(sessionToken, arg(parts, 1));
                case Protocol.CANCEL_FRIEND_REQUEST -> chatService.cancelFriendRequest(sessionToken, arg(parts, 1));
                case Protocol.REMOVE_FRIEND -> chatService.removeFriend(sessionToken, arg(parts, 1));
                case Protocol.GET_NOTIFICATIONS -> runQueryAsync(cmd, () ->
                        listener.onNotifications(mapNotifications(chatService.getNotifications(sessionToken))));
                case Protocol.MARK_NOTIFICATION_READ -> chatService.markNotificationRead(sessionToken, arg(parts, 1));
                case Protocol.MARK_ALL_NOTIFICATIONS_READ -> chatService.markAllNotificationsRead(sessionToken);
                case Protocol.GET_PROFILE -> runQueryAsync(cmd, () ->
                        listener.onProfileLoaded(chatService.getMyProfile(sessionToken)));
                case Protocol.GET_CLIENTS -> chatService.getOnlineClients(sessionToken);
                default -> System.err.println("[RMI CLIENT] Lệnh chưa hỗ trợ: " + cmd);
            }
        } catch (RemoteException e) {
            String cleanMsg = extractCleanMessage(e);
            if (isTransportOrSessionFailure(e)) {
                handleRemoteFailure(e);
            }
            throw new IOException(cleanMsg, e);
        }
    }

    public void editComment(String commentId, String newContent) throws IOException {
        sendCommand(Protocol.EDIT_COMMENT, commentId, newContent);
    }

    public void deleteComment(String commentId) throws IOException {
        sendCommand(Protocol.DELETE_COMMENT, commentId);
    }

    public void setCommentHidden(String commentId, boolean hidden) throws IOException {
        sendCommand(Protocol.HIDE_COMMENT, commentId, String.valueOf(hidden));
    }

    public UserProfileDto getMyProfile() throws IOException {
        if (!isConnected()) {
            throw new IOException("Mất kết nối với máy chủ.");
        }
        try {
            return chatService.getMyProfile(sessionToken);
        } catch (RemoteException e) {
            String cleanMsg = extractCleanMessage(e);
            if (isTransportOrSessionFailure(e)) {
                handleRemoteFailure(e);
            }
            throw new IOException(cleanMsg, e);
        }
    }

    public UserProfileDto updateMyProfile(UserProfileDto profileUpdate) throws IOException {
        if (!isConnected()) {
            throw new IOException("Mất kết nối với máy chủ.");
        }
        try {
            UserProfileDto updated = chatService.updateMyProfile(sessionToken, profileUpdate);
            listener.onProfileLoaded(updated);
            return updated;
        } catch (RemoteException e) {
            String cleanMsg = extractCleanMessage(e);
            if (isTransportOrSessionFailure(e)) {
                handleRemoteFailure(e);
            }
            throw new IOException(cleanMsg, e);
        }
    }

    public void sendMedia(boolean sendPublic, String publicCommand, String privateCommand,
                          String targetId, String fileName, byte[] data) throws IOException {
        if (!isConnected()) {
            throw new IOException("Mất kết nối với máy chủ.");
        }
        try {
            if (sendPublic) {
                switch (publicCommand) {
                    case Protocol.TONG_FILE -> chatService.sendPublicFile(sessionToken, fileName, data);
                    case Protocol.TONG_IMAGE -> chatService.sendPublicImage(sessionToken, fileName, data);
                    case Protocol.TONG_VOICE -> chatService.sendPublicVoice(sessionToken, fileName, data);
                    default -> throw new IOException("Lệnh media công khai không hợp lệ: " + publicCommand);
                }
            } else {
                switch (privateCommand) {
                    case Protocol.FILE -> chatService.sendPrivateFile(sessionToken, targetId, fileName, data);
                    case Protocol.IMAGE -> chatService.sendPrivateImage(sessionToken, targetId, fileName, data);
                    case Protocol.VOICE -> chatService.sendPrivateVoice(sessionToken, targetId, fileName, data);
                    default -> throw new IOException("Lệnh media riêng tư không hợp lệ: " + privateCommand);
                }
            }
        } catch (RemoteException e) {
            String cleanMsg = extractCleanMessage(e);
            if (isTransportOrSessionFailure(e)) {
                handleRemoteFailure(e);
            }
            throw new IOException(cleanMsg, e);
        }
    }

    public void sendPost(String idUser, String nameUser, String avatarUrl, String content, String picture, String time)
            throws IOException {
        if (!isConnected()) {
            throw new IOException("Mất kết nối với máy chủ.");
        }
        try {
            chatService.addPost(sessionToken, content, picture);
            List<PostDto> userPosts = chatService.getUserPosts(sessionToken);
            listener.onProfilePosts(mapPosts(userPosts));
            List<PostDto> feedPosts = chatService.getAllPosts(sessionToken);
            listener.onFeedPosts(mapPosts(feedPosts));
        } catch (RemoteException e) {
            String cleanMsg = extractCleanMessage(e);
            if (isTransportOrSessionFailure(e)) {
                handleRemoteFailure(e);
            }
            throw new IOException(cleanMsg, e);
        }
    }

    public void disconnect() {
        boolean wasConnected = connected.getAndSet(false);
        stopExecutors();
        ChatService svc = chatService;
        String token = sessionToken;
        unexportCallbackQuietly();
        chatService = null;
        sessionToken = null;
        if (wasConnected && svc != null && token != null) {
            try {
                svc.disconnect(token);
            } catch (Exception ignored) {
            }
        }
    }

    public static boolean isTransportOrSessionFailure(Throwable throwable) {
        if (throwable == null) {
            return false;
        }
        Throwable cur = throwable;
        while (cur != null) {
            String msg = cur.getMessage();
            if (msg != null && (msg.contains("Phiên đăng nhập không hợp lệ") || msg.contains("đã hết hạn"))) {
                return true;
            }
            if (cur instanceof ConnectException
                    || cur instanceof ConnectIOException
                    || cur instanceof UnknownHostException
                    || cur instanceof NoSuchObjectException
                    || cur instanceof StubNotFoundException
                    || cur instanceof MarshalException
                    || cur instanceof UnmarshalException
                    || cur instanceof SocketException
                    || cur instanceof SocketTimeoutException
                    || cur instanceof EOFException) {
                return true;
            }
            cur = cur.getCause();
        }
        if (throwable instanceof ServerException) {
            return false;
        }
        return throwable instanceof RemoteException;
    }

    public static String extractCleanMessage(Throwable throwable) {
        if (throwable == null) {
            return "Lỗi kết nối máy chủ.";
        }
        Throwable cur = throwable;
        while (cur instanceof ServerException && cur.getCause() != null) {
            cur = cur.getCause();
        }
        String msg = cur.getMessage();
        if (msg == null || msg.isBlank()) {
            return "Lỗi xử lý từ máy chủ.";
        }
        int nestedIdx = msg.indexOf("; nested exception is:");
        if (nestedIdx > 0) {
            msg = msg.substring(0, nestedIdx).trim();
        }
        if (msg.isBlank()) {
            return "Lỗi xử lý từ máy chủ.";
        }
        return msg;
    }

    private void runQueryAsync(String command, RemoteRunnable task) {
        if (queryExecutor != null && !queryExecutor.isShutdown()) {
            queryExecutor.submit(() -> {
                try {
                    task.run();
                } catch (Exception e) {
                    if (isTransportOrSessionFailure(e)) {
                        handleRemoteFailure(e);
                    } else {
                        listener.onQueryError(command, extractCleanMessage(e));
                    }
                }
            });
        }
    }

    @FunctionalInterface
    private interface RemoteRunnable {
        void run() throws Exception;
    }

    private void sendHeartbeat() {
        if (!connected.get() || chatService == null || sessionToken == null) {
            return;
        }
        try {
            chatService.ping(sessionToken);
        } catch (Exception e) {
            if (isTransportOrSessionFailure(e)) {
                handleRemoteFailure(e);
            }
        }
    }

    private void handleRemoteFailure(Exception e) {
        if (!connected.compareAndSet(true, false)) {
            return;
        }
        System.err.println("[RMI CLIENT] Mất kết nối RMI tới server: " + e.getMessage());
        stopExecutors();
        unexportCallbackQuietly();
        if (disconnectNotified.compareAndSet(false, true)) {
            listener.onConnectionLost();
        }
    }

    private void stopExecutors() {
        if (heartbeatExecutor != null) {
            heartbeatExecutor.shutdownNow();
            heartbeatExecutor = null;
        }
        if (queryExecutor != null) {
            queryExecutor.shutdownNow();
            queryExecutor = null;
        }
    }

    private void unexportCallbackQuietly() {
        ClientCallbackImpl cb = this.callbackImpl;
        this.callbackImpl = null;
        if (cb != null) {
            try {
                UnicastRemoteObject.unexportObject(cb, true);
            } catch (Exception ignored) {
            }
        }
    }

    private static String arg(String[] parts, int idx) {
        return idx < parts.length && parts[idx] != null ? parts[idx] : "";
    }

    private static List<PostPayload> mapPosts(List<PostDto> posts) {
        List<PostPayload> out = new ArrayList<>(posts.size());
        for (PostDto p : posts) {
            List<CommentPayload> comments = new ArrayList<>(p.comments().size());
            for (CommentDto c : p.comments()) {
                comments.add(new CommentPayload(
                        c.id(), c.userId(), c.username(), c.avatarUrl(),
                        c.content(), c.createdAt(), c.hidden()
                ));
            }
            out.add(new PostPayload(
                    p.postId(), p.authorId(), p.username(), p.avatarUrl(),
                    p.content(), p.picture(), p.createdAt(), comments
            ));
        }
        return out;
    }

    private static List<FriendEntry> mapFriends(List<FriendEntryDto> friends) {
        List<FriendEntry> out = new ArrayList<>(friends.size());
        for (FriendEntryDto f : friends) {
            out.add(new FriendEntry(f.id(), f.name(), f.avatarUrl(), f.online()));
        }
        return out;
    }

    private static List<UserSummary> mapUserSummaries(List<UserSummaryDto> users) {
        List<UserSummary> out = new ArrayList<>(users.size());
        for (UserSummaryDto u : users) {
            out.add(new UserSummary(u.id(), u.name(), u.avatarUrl()));
        }
        return out;
    }

    private static List<HistoryMessage> mapHistory(List<HistoryMessageDto> messages) {
        List<HistoryMessage> out = new ArrayList<>(messages.size());
        for (HistoryMessageDto m : messages) {
            out.add(new HistoryMessage(m.senderId(), m.msgType(), m.content(), m.fileName()));
        }
        return out;
    }

    private static List<NotificationItem> mapNotifications(List<NotificationDto> items) {
        if (items == null) return List.of();
        List<NotificationItem> out = new ArrayList<>(items.size());
        for (NotificationDto n : items) {
            out.add(mapNotification(n));
        }
        return out;
    }

    private static NotificationItem mapNotification(NotificationDto n) {
        return new NotificationItem(
                n.id(), n.actorId(), n.actorName(), n.actorAvatarUrl(),
                n.type(), n.referenceId(), n.message(), n.read(), n.createdAt()
        );
    }

    private final class ClientCallbackImpl implements ClientCallback {
        @Override
        public void ping() throws RemoteException {
        }

        @Override
        public void onPostEdited(String postId, String newContent, String newImageUrl) throws RemoteException {
            listener.onPostEdited(postId, newContent, newImageUrl);
        }

        @Override
        public void onPostDeleted(String postId) throws RemoteException {
            listener.onPostDeleted(postId);
        }

        @Override
        public void onNewComment(CommentDto c) throws RemoteException {
            listener.onNewComment(c.postId(), c.id(), c.userId(), c.username(), c.avatarUrl(), c.content(), c.createdAt());
        }

        @Override
        public void onCommentEdited(String postId, String commentId, String newContent) throws RemoteException {
            listener.onCommentEdited(postId, commentId, newContent);
        }

        @Override
        public void onCommentDeleted(String postId, String commentId) throws RemoteException {
            listener.onCommentDeleted(postId, commentId);
        }

        @Override
        public void onCommentHiddenChanged(String postId, String commentId, boolean hidden) throws RemoteException {
            listener.onCommentHiddenChanged(postId, commentId, hidden);
        }

        @Override
        public void onNewNotification(NotificationDto notification) throws RemoteException {
            if (notification != null) {
                listener.onNewNotification(mapNotification(notification));
            }
        }

        @Override
        public void onFriendList(List<FriendEntryDto> friends) throws RemoteException {
            listener.onFriendList(mapFriends(friends));
        }

        @Override
        public void onFriendStatus(String friendId, boolean isOnline) throws RemoteException {
            listener.onFriendStatus(friendId, isOnline);
        }

        @Override
        public void onFriendAccepted(String friendId, String friendName) throws RemoteException {
            listener.onFriendAccepted(friendId, friendName);
        }

        @Override
        public void onFriendRemoved(String friendId, String friendName) throws RemoteException {
            listener.onFriendRemoved(friendId, friendName);
        }

        @Override
        public void onSuggestedFriends(List<UserSummaryDto> users) throws RemoteException {
            listener.onSuggestedFriends(mapUserSummaries(users));
        }

        @Override
        public void onNewFriendRequest(String requesterId, String requesterName, String requesterAvatar) throws RemoteException {
            listener.onNewFriendRequest(requesterId, requesterName, requesterAvatar);
        }

        @Override
        public void onFriendRequests(List<UserSummaryDto> requests) throws RemoteException {
            listener.onFriendRequests(mapUserSummaries(requests));
        }

        @Override
        public void onPrivateText(String senderId, String senderName, String msg) throws RemoteException {
            listener.onPrivateText(senderId, senderName, msg);
        }

        @Override
        public void onPrivateImage(String senderId, String senderName, String imageName, byte[] imageData) throws RemoteException {
            listener.onPrivateImage(senderId, senderName, imageName, imageData);
        }

        @Override
        public void onPublicImage(String senderName, String imageName, byte[] imageData) throws RemoteException {
            listener.onPublicImage(senderName, imageName, imageData);
        }

        @Override
        public void onPrivateFile(String senderId, String senderName, String fileName, byte[] fileData) throws RemoteException {
            listener.onPrivateFile(senderId, senderName, fileName, fileData);
        }

        @Override
        public void onPublicFile(String senderName, String fileName, byte[] fileData) throws RemoteException {
            listener.onPublicFile(senderName, fileName, fileData);
        }

        @Override
        public void onPrivateVoice(String senderId, String senderName, String voiceName, byte[] voiceData) throws RemoteException {
            listener.onPrivateVoice(senderId, senderName, voiceName, voiceData);
        }

        @Override
        public void onPublicVoice(String senderName, String voiceName, byte[] voiceData) throws RemoteException {
            listener.onPublicVoice(senderName, voiceName, voiceData);
        }

        @Override
        public void onPublicText(String senderId, String content) throws RemoteException {
            listener.onPublicText(senderId, content);
        }

        @Override
        public void onPublicEmoji(String senderName, String emoji) throws RemoteException {
            listener.onPublicEmoji(senderName, emoji);
        }

        @Override
        public void onServerError(String errMsg) throws RemoteException {
            listener.onServerError(errMsg);
        }
    }
}
