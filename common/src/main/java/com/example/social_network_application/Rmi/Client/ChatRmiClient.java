package com.example.social_network_application.Rmi.Client;

import com.example.social_network_application.Client.Config.ServerConfig;
import com.example.social_network_application.Rmi.Api.ChatService;
import com.example.social_network_application.Rmi.Api.ClientCallback;
import com.example.social_network_application.Rmi.Dto.CommentDto;
import com.example.social_network_application.Rmi.Dto.FriendEntryDto;
import com.example.social_network_application.Rmi.Dto.HistoryMessageDto;
import com.example.social_network_application.Rmi.Dto.PostDto;
import com.example.social_network_application.Rmi.Dto.UserSummaryDto;
import com.example.social_network_application.Rmi.Security.RmiNetworkUtil;
import com.example.social_network_application.Rmi.Security.RmiSerialFilter;
import com.example.social_network_application.Rmi.Security.TimeoutRMIClientSocketFactory;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;

import java.io.IOException;
import java.rmi.RemoteException;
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
 * Client giao tiếp Chat, Bài viết, Bạn bè và Callback realtime qua Java RMI.
 */
public class ChatRmiClient {

    public record CommentPayload(String id, String username, String avatarUrl, String content, String createdAt) {}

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

    public interface PacketListener {
        void onFeedPosts(List<PostPayload> posts);
        void onProfilePosts(List<PostPayload> posts);
        void onPostEdited(String postId, String newContent, String newImageUrl);
        void onPostDeleted(String postId);
        void onNewComment(String postId, String commentId, String userId, String username, String avatarUrl, String content, String createdAt);
        void onFriendList(List<FriendEntry> friends);
        void onFriendStatus(String friendId, boolean isOnline);
        void onFriendAccepted(String friendId, String friendName);
        void onFriendRemoved(String friendId, String friendName);
        void onSearchResults(List<UserSummary> users);
        void onSuggestedFriends(List<UserSummary> users);
        void onNewFriendRequest(String requesterId, String requesterName, String requesterAvatar);
        void onFriendRequests(List<UserSummary> requests);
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
        void onConnectionLost();
    }

    private final PacketListener listener;
    private ChatService chatService;
    private String sessionToken;
    private ClientCallbackImpl callbackImpl;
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
                listener.onFriendList(mapFriends(chatService.getFriends(sessionToken)));
                listener.onSuggestedFriends(mapUserSummaries(chatService.getSuggestedFriends(sessionToken)));
            } catch (Exception e) {
                handleRemoteFailure(e);
            }
        });
    }

    public boolean isConnected() {
        return connected.get() && chatService != null && sessionToken != null;
    }

    public void sendCommand(String... parts) throws IOException {
        if (!isConnected()) {
            throw new IOException("Chưa kết nối RMI Server.");
        }
        if (parts == null || parts.length == 0) {
            return;
        }
        String cmd = parts[0];
        try {
            switch (cmd) {
                case Protocol.GET_POST -> runQueryAsync(() -> {
                    List<PostDto> posts = chatService.getAllPosts(sessionToken);
                    listener.onFeedPosts(mapPosts(posts));
                });
                case Protocol.POST_TCN -> runQueryAsync(() -> {
                    List<PostDto> posts = chatService.getUserPosts(sessionToken);
                    listener.onProfilePosts(mapPosts(posts));
                });
                case Protocol.ADD_COMMENT -> chatService.addComment(sessionToken, arg(parts, 1), arg(parts, 2));
                case Protocol.EDIT_POST -> chatService.editPost(sessionToken, arg(parts, 1), arg(parts, 2), arg(parts, 3));
                case Protocol.DELETE_POST -> chatService.deletePost(sessionToken, arg(parts, 1));
                case Protocol.MESSAGE -> chatService.sendPrivateText(sessionToken, arg(parts, 1), arg(parts, 2));
                case Protocol.TONG -> chatService.sendPublicText(sessionToken, arg(parts, 1));
                case Protocol.TONG_EMOJI -> chatService.sendPublicEmoji(sessionToken, arg(parts, 1));
                case Protocol.GET_MESSAGES -> {
                    String partnerId = arg(parts, 1);
                    runQueryAsync(() -> {
                        try {
                            List<HistoryMessageDto> history = chatService.getMessages(sessionToken, partnerId);
                            listener.onMessageHistory(partnerId, mapHistory(history), false);
                        } catch (Exception ex) {
                            listener.onMessageHistory(partnerId, List.of(), true);
                        }
                    });
                }
                case Protocol.GET_FRIENDS -> runQueryAsync(() ->
                        listener.onFriendList(mapFriends(chatService.getFriends(sessionToken))));
                case Protocol.GET_FRIEND_REQUESTS -> runQueryAsync(() ->
                        listener.onFriendRequests(mapUserSummaries(chatService.getFriendRequests(sessionToken))));
                case Protocol.GET_SUGGESTED_FRIENDS -> runQueryAsync(() ->
                        listener.onSuggestedFriends(mapUserSummaries(chatService.getSuggestedFriends(sessionToken))));
                case Protocol.SEARCH_USERS -> {
                    String query = arg(parts, 1);
                    runQueryAsync(() ->
                            listener.onSearchResults(mapUserSummaries(chatService.searchUsers(sessionToken, query))));
                }
                case Protocol.ADD_FRIEND -> chatService.addFriend(sessionToken, arg(parts, 1));
                case Protocol.ACCEPT_FRIEND -> chatService.acceptFriend(sessionToken, arg(parts, 1));
                case Protocol.REJECT_FRIEND -> chatService.rejectFriend(sessionToken, arg(parts, 1));
                case Protocol.REMOVE_FRIEND -> chatService.removeFriend(sessionToken, arg(parts, 1));
                case Protocol.GET_CLIENTS -> chatService.getOnlineClients(sessionToken);
                default -> System.err.println("[RMI CLIENT] Lệnh chưa hỗ trợ: " + cmd);
            }
        } catch (RemoteException e) {
            handleRemoteFailure(e);
            throw new IOException("Lỗi gọi RMI: " + e.getMessage(), e);
        }
    }

    public void sendMedia(boolean sendPublic, String publicCommand, String privateCommand,
                          String targetId, String fileName, byte[] data) throws IOException {
        if (!isConnected()) {
            throw new IOException("Chưa kết nối RMI Server.");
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
            handleRemoteFailure(e);
            throw new IOException("Lỗi gửi media qua RMI: " + e.getMessage(), e);
        }
    }

    public void sendPost(String idUser, String nameUser, String avatarUrl, String content, String picture, String time)
            throws IOException {
        if (!isConnected()) {
            throw new IOException("Chưa kết nối RMI Server.");
        }
        try {
            chatService.addPost(sessionToken, content, picture);
            List<PostDto> userPosts = chatService.getUserPosts(sessionToken);
            listener.onProfilePosts(mapPosts(userPosts));
        } catch (RemoteException e) {
            handleRemoteFailure(e);
            throw new IOException("Lỗi đăng bài qua RMI: " + e.getMessage(), e);
        }
    }

    public void disconnect() {
        boolean wasConnected = connected.getAndSet(false);
        stopExecutors();
        try {
            if (wasConnected && chatService != null && sessionToken != null) {
                chatService.disconnect(sessionToken);
            }
        } catch (Exception ignored) {
        } finally {
            unexportCallbackQuietly();
            chatService = null;
            sessionToken = null;
        }
    }

    private void runQueryAsync(RemoteRunnable task) {
        if (queryExecutor != null && !queryExecutor.isShutdown()) {
            queryExecutor.submit(() -> {
                try {
                    task.run();
                } catch (Exception e) {
                    handleRemoteFailure(e);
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
            handleRemoteFailure(e);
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
                comments.add(new CommentPayload(c.id(), c.username(), c.avatarUrl(), c.content(), c.createdAt()));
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

    private final class ClientCallbackImpl implements ClientCallback {
        @Override
        public void ping() throws RemoteException {
            // Phản hồi kiểm tra kết nối từ Server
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
