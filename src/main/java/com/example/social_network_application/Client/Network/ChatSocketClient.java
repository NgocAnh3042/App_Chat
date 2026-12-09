package com.example.social_network_application.Client.Network;

import com.example.social_network_application.Util.Protocol;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class ChatSocketClient {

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
    private Socket socket;
    private DataInputStream input;
    private DataOutputStream out;
    private volatile boolean running = true;
    private final Object outLock = new Object();

    public ChatSocketClient(PacketListener listener) {
        this.listener = listener;
    }

    public boolean connect(String host, int port) {
        try {
            socket = new Socket(host, port);
            input = new DataInputStream(socket.getInputStream());
            out = new DataOutputStream(socket.getOutputStream());
            return true;
        } catch (Exception e) {
            System.err.println("[CLIENT] Không thể kết nối tới server " + host + ":" + port + ". Hãy chạy Server trước!");
            e.printStackTrace();
            return false;
        }
    }

    public void sendInitialHandshake(String idUser, String nameUser) throws IOException {
        synchronized (outLock) {
            out.writeUTF(idUser != null ? idUser : "");
            out.writeUTF(nameUser != null ? nameUser : "");
            out.writeUTF(Protocol.GET_FRIENDS);
            out.writeUTF(Protocol.GET_SUGGESTED_FRIENDS);
            out.flush();
        }
    }

    public void startReceiving() {
        Thread receiverThread = new Thread(this::receiveLoop);
        receiverThread.setDaemon(true);
        receiverThread.start();
    }

    public boolean isConnected() {
        return socket != null && !socket.isClosed() && socket.isConnected();
    }

    public void sendCommand(String... parts) throws IOException {
        synchronized (outLock) {
            for (String part : parts) {
                out.writeUTF(part != null ? part : "");
            }
            out.flush();
        }
    }

    public void sendMedia(boolean sendPublic, String publicCommand, String privateCommand, String targetId, String fileName, byte[] data) throws IOException {
        synchronized (outLock) {
            if (sendPublic) {
                out.writeUTF(publicCommand);
                out.writeUTF(fileName);
            } else {
                out.writeUTF(privateCommand);
                out.writeUTF(targetId);
                out.writeUTF(fileName);
            }
            out.writeLong(data.length);
            out.write(data);
            out.flush();
        }
    }

    public void sendPost(String idUser, String nameUser, String avatarUrl, String content, String picture, String time) throws IOException {
        synchronized (outLock) {
            out.writeUTF(Protocol.PHAT_POST);
            out.writeUTF(idUser);
            out.writeUTF(nameUser);
            out.writeUTF(avatarUrl != null ? avatarUrl : "");
            out.writeUTF(content);
            out.writeUTF(picture != null ? picture : "");
            out.writeUTF(time);
            out.writeUTF(Protocol.POST_TCN);
            out.flush();
        }
    }

    public void disconnect() {
        running = false;
        try {
            if (out != null && socket != null && !socket.isClosed()) {
                synchronized (outLock) {
                    out.writeUTF(Protocol.DISCONNECT);
                    out.flush();
                }
            }
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException e) {
            System.err.println("[CLIENT] Lỗi khi ngắt kết nối: " + e.getMessage());
        }
    }

    private void receiveLoop() {
        try {
            while (running && socket != null && !socket.isClosed() && socket.isConnected()) {
                String type = input.readUTF();
                switch (type) {
                    case Protocol.POST -> listener.onFeedPosts(readPostsPacket(false));
                    case Protocol.POST_TCN -> listener.onProfilePosts(readPostsPacket(true));
                    case Protocol.POST_EDITED -> {
                        String postId = input.readUTF();
                        String newContent = input.readUTF();
                        String newImageUrl = input.readUTF();
                        listener.onPostEdited(postId, newContent, newImageUrl);
                    }
                    case Protocol.POST_DELETED -> {
                        String postId = input.readUTF();
                        listener.onPostDeleted(postId);
                    }
                    case Protocol.NEW_COMMENT -> {
                        String postId = input.readUTF();
                        String commentId = input.readUTF();
                        String commentUserId = input.readUTF();
                        String commentUsername = input.readUTF();
                        String commentAvatar = input.readUTF();
                        String commentContent = input.readUTF();
                        String commentTime = input.readUTF();
                        listener.onNewComment(postId, commentId, commentUserId, commentUsername, commentAvatar, commentContent, commentTime);
                    }
                    case Protocol.FRIEND_LIST -> listener.onFriendList(readFriendListPacket());
                    case Protocol.FRIEND_STATUS -> {
                        String friendId = input.readUTF();
                        boolean isOnline = input.readBoolean();
                        listener.onFriendStatus(friendId, isOnline);
                    }
                    case Protocol.FRIEND_ACCEPTED -> {
                        String friendId = input.readUTF();
                        String friendName = input.readUTF();
                        listener.onFriendAccepted(friendId, friendName);
                    }
                    case Protocol.FRIEND_REMOVED -> {
                        String friendId = input.readUTF();
                        String friendName = input.readUTF();
                        listener.onFriendRemoved(friendId, friendName);
                    }
                    case Protocol.SEARCH_RESULTS -> listener.onSearchResults(readUserSummaryList(Protocol.SEARCH_RESULTS));
                    case Protocol.SUGGESTED_FRIENDS -> listener.onSuggestedFriends(readUserSummaryList(Protocol.SUGGESTED_FRIENDS));
                    case Protocol.NEW_FRIEND_REQUEST -> {
                        String requesterId = input.readUTF();
                        String requesterName = input.readUTF();
                        String requesterAvatar = input.readUTF();
                        listener.onNewFriendRequest(requesterId, requesterName, requesterAvatar);
                    }
                    case Protocol.FRIEND_REQUESTS -> listener.onFriendRequests(readUserSummaryList(Protocol.FRIEND_REQUESTS));
                    case Protocol.TEXT -> {
                        String senderId = input.readUTF();
                        String senderName = input.readUTF();
                        String msg = input.readUTF();
                        System.out.println("[CLIENT] Nhận TEXT từ " + senderName + " (" + senderId + "): " + msg);
                        listener.onPrivateText(senderId, senderName, msg);
                    }
                    case Protocol.MESSAGES -> readMessagesHistoryPacket();
                    case Protocol.IMAGE -> {
                        String senderId = input.readUTF();
                        String senderName = input.readUTF();
                        String imageName = input.readUTF();
                        byte[] imageData = readBinaryPayload();
                        listener.onPrivateImage(senderId, senderName, imageName, imageData);
                    }
                    case Protocol.TONG_IMAGE -> {
                        String senderName = input.readUTF();
                        String imageName = input.readUTF();
                        byte[] imageData = readBinaryPayload();
                        listener.onPublicImage(senderName, imageName, imageData);
                    }
                    case Protocol.FILE -> {
                        String senderId = input.readUTF();
                        String senderName = input.readUTF();
                        String fileName = input.readUTF();
                        byte[] fileData = readBinaryPayload();
                        listener.onPrivateFile(senderId, senderName, fileName, fileData);
                    }
                    case Protocol.TONG_FILE -> {
                        String senderName = input.readUTF();
                        String fileName = input.readUTF();
                        byte[] fileData = readBinaryPayload();
                        listener.onPublicFile(senderName, fileName, fileData);
                    }
                    case Protocol.VOICE -> {
                        String senderId = input.readUTF();
                        String senderName = input.readUTF();
                        String voiceName = input.readUTF();
                        byte[] voiceData = readBinaryPayload();
                        listener.onPrivateVoice(senderId, senderName, voiceName, voiceData);
                    }
                    case Protocol.TONG_VOICE -> {
                        String senderName = input.readUTF();
                        String voiceName = input.readUTF();
                        byte[] voiceData = readBinaryPayload();
                        listener.onPublicVoice(senderName, voiceName, voiceData);
                    }
                    case Protocol.TONG -> {
                        String senderId = input.readUTF();
                        String content = input.readUTF();
                        listener.onPublicText(senderId, content);
                    }
                    case Protocol.TONG_EMOJI -> {
                        String senderName = input.readUTF();
                        String emoji = input.readUTF();
                        listener.onPublicEmoji(senderName, emoji);
                    }
                    case Protocol.ERROR -> {
                        String errMsg = input.readUTF();
                        System.err.println("[SERVER ERROR] " + errMsg);
                        listener.onServerError(errMsg);
                    }
                    case Protocol.CLIENT_LIST -> input.readUTF();
                    default -> System.err.println("[CLIENT] Nhận loại gói tin không xác định: " + type);
                }
            }
        } catch (IOException e) {
            if (running) {
                System.err.println("Lỗi khi nhận dữ liệu từ server: " + e.getMessage());
            }
            listener.onConnectionLost();
        }
    }

    private List<PostPayload> readPostsPacket(boolean isProfile) throws IOException {
        int count = input.readInt();
        System.out.println("[CLIENT] Nhận " + (isProfile ? "POST_TCN" : "POST") + ", count: " + count);
        List<PostPayload> posts = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String postId = input.readUTF();
            String postAuthorId = input.readUTF();
            String name = input.readUTF();
            String avatar = input.readUTF();
            String content = input.readUTF();
            String picture = input.readUTF();
            String thoiGian = input.readUTF();
            int commentCount = input.readInt();
            List<CommentPayload> comments = new ArrayList<>();
            for (int j = 0; j < commentCount; j++) {
                String cId = input.readUTF();
                String cName = input.readUTF();
                String cAvatar = input.readUTF();
                String cContent = input.readUTF();
                String cTime = input.readUTF();
                comments.add(new CommentPayload(cId, cName, cAvatar, cContent, cTime));
            }
            posts.add(new PostPayload(postId, postAuthorId, name, avatar, content, picture, thoiGian, comments));
        }
        return posts;
    }

    private List<FriendEntry> readFriendListPacket() throws IOException {
        int count = input.readInt();
        System.out.println("[CLIENT] Nhận FRIEND_LIST, count: " + count);
        List<FriendEntry> friends = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String friendId = input.readUTF();
            String friendName = input.readUTF();
            String avatarUrl = input.readUTF();
            boolean isOnline = input.readBoolean();
            friends.add(new FriendEntry(friendId, friendName, avatarUrl, isOnline));
        }
        return friends;
    }

    private List<UserSummary> readUserSummaryList(String label) throws IOException {
        int count = input.readInt();
        System.out.println("[CLIENT] Nhận " + label + ", count: " + count);
        List<UserSummary> users = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String id = input.readUTF();
            String name = input.readUTF();
            String avatar = input.readUTF();
            users.add(new UserSummary(id, name, avatar));
        }
        return users;
    }

    private void readMessagesHistoryPacket() throws IOException {
        String partnerId = input.readUTF();
        int count = input.readInt();
        System.out.println("[CLIENT] Nhận MESSAGES cho partner=" + partnerId + ", count: " + count);
        List<HistoryMessage> messages = new ArrayList<>();
        boolean error = false;
        for (int i = 0; i < count; i++) {
            try {
                String senderId = input.readUTF();
                String msgType = input.readUTF();
                byte[] content;
                if (msgType.equals(Protocol.MESSAGE)) {
                    content = input.readUTF().getBytes(StandardCharsets.UTF_8);
                } else {
                    content = readBinaryPayload();
                }
                String fileName = input.readUTF();
                messages.add(new HistoryMessage(senderId, msgType, content, fileName));
            } catch (IOException e) {
                System.out.println("[CLIENT] Lỗi đọc tin nhắn thứ " + i + ": " + e.getMessage());
                error = true;
                break;
            }
        }
        listener.onMessageHistory(partnerId, messages, error);
    }

    private byte[] readBinaryPayload() throws IOException {
        long size = input.readLong();
        byte[] data = new byte[(int) size];
        input.readFully(data);
        return data;
    }
}
