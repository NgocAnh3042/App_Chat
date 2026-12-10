package com.example.social_network_application.Server.Handler;

import com.example.social_network_application.Server.Controller.AuthController;
import com.example.social_network_application.Server.Controller.ClientController;
import com.example.social_network_application.Server.Controller.MediaController;
import com.example.social_network_application.Server.Controller.MessageController;
import com.example.social_network_application.Server.Controller.PostController;
import com.example.social_network_application.Server.Model.Client;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;

public class ClientSessionHandler {
    private final ClientController clientController;
    private final MessageController messageController;
    private final PostController postController;
    private final AuthController authController;
    private final MediaController mediaController;

    public ClientSessionHandler(ClientController clientController,
                                MessageController messageController,
                                PostController postController) {
        this(clientController, messageController, postController, null, null);
    }

    public ClientSessionHandler(ClientController clientController,
                                MessageController messageController,
                                PostController postController,
                                AuthController authController) {
        this(clientController, messageController, postController, authController, null);
    }

    public ClientSessionHandler(ClientController clientController,
                                MessageController messageController,
                                PostController postController,
                                AuthController authController,
                                MediaController mediaController) {
        this.clientController = clientController;
        this.messageController = messageController;
        this.postController = postController;
        this.authController = authController;
        this.mediaController = mediaController;
    }

    private static String safeStr(String value) {
        return value != null ? value : "";
    }

    private static void discardBytes(DataInputStream input, long count) throws IOException {
        long remaining = count;
        byte[] buffer = new byte[8192];
        while (remaining > 0) {
            int toRead = (int) Math.min(buffer.length, remaining);
            input.readFully(buffer, 0, toRead);
            remaining -= toRead;
        }
    }

    private void sendError(Client client, String errorMessage) {
        try {
            synchronized (client.getSendLock()) {
                DataOutputStream out = client.getOutputStream();
                out.writeUTF(Protocol.ERROR);
                out.writeUTF(safeStr(errorMessage));
                out.flush();
            }
        } catch (IOException e) {
            System.err.println("[MÁY CHỦ] Lỗi gửi thông báo ERROR: " + e.getMessage());
        }
    }

    private byte[] readValidatedPayload(DataInputStream input, Client client, String overLimitMsg, String sizeLabel) throws IOException {
        long size = input.readLong();
        if (size < 0) throw new IOException("Invalid " + sizeLabel + " size: " + size);
        if (size > Constants.MAX_FILE_SIZE) {
            discardBytes(input, size);
            sendError(client, overLimitMsg);
            return null;
        }
        byte[] data = new byte[(int) size];
        input.readFully(data);
        return data;
    }

    public void handleClient(Socket socket) {
        Client client = null;
        boolean disconnected = false;
        try {
            socket.setSoTimeout(Constants.AUTH_SERVER_SOCKET_TIMEOUT_MS);
            DataInputStream input = new DataInputStream(socket.getInputStream());

            String firstToken = AuthController.readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES);
            if (Protocol.AUTH_PREFIX.equals(firstToken)) {
                if (authController != null) {
                    String clientIp = socket.getInetAddress() != null ? socket.getInetAddress().getHostAddress() : "";
                    DataOutputStream output = new DataOutputStream(socket.getOutputStream());
                    authController.handleAuthRequest(input, output, clientIp);
                }
                return;
            }
            if (Protocol.MEDIA_PREFIX.equals(firstToken)) {
                if (mediaController != null) {
                    socket.setSoTimeout(Constants.MEDIA_SERVER_SOCKET_TIMEOUT_MS);
                    String clientIp = socket.getInetAddress() != null ? socket.getInetAddress().getHostAddress() : "";
                    DataOutputStream output = new DataOutputStream(socket.getOutputStream());
                    mediaController.handleMediaRequest(input, output, clientIp);
                }
                return;
            }

            String id = firstToken;
            String username = input.readUTF();
            socket.setSoTimeout(0);
            client = new Client(id, username, socket);
            clientController.addClient(client);

            messageController.handleBroadcastMessage(client, "[Máy chủ] " + username + " đã tham gia chat.");

            while (true) {
                String type = input.readUTF();
                switch (type) {
                    case Protocol.REMOVE_FRIEND:
                        String friendId = input.readUTF();
                        clientController.removeFriend(client.getId(), friendId);
                        break;
                    case Protocol.ADD_FRIEND:
                        String targetId = input.readUTF();
                        clientController.addFriendRequest(client.getId(), targetId);
                        break;
                    case Protocol.ACCEPT_FRIEND:
                        String requesterId = input.readUTF();
                        clientController.acceptFriendRequest(client.getId(), requesterId);
                        break;
                    case Protocol.REJECT_FRIEND:
                        requesterId = input.readUTF();
                        clientController.rejectFriendRequest(client.getId(), requesterId);
                        break;
                    case Protocol.GET_FRIEND_REQUESTS:
                        clientController.sendFriendRequests(client);
                        break;
                    case Protocol.GET_FRIENDS:
                        clientController.sendFriendList(client);
                        break;
                    case Protocol.SEARCH_USERS:
                        String query = input.readUTF();
                        clientController.searchUsers(client, query);
                        break;
                    case Protocol.GET_SUGGESTED_FRIENDS:
                        clientController.sendSuggestedFriends(client);
                        break;
                    case Protocol.DISCONNECT:
                        System.out.println("[MÁY CHỦ] Client " + client.getUsername() + " yêu cầu ngắt kết nối.");
                        disconnected = true;
                        clientController.removeClient(client);
                        messageController.handleBroadcastMessage(client, "[Máy chủ] " + client.getUsername() + " đã rời khỏi chat.");
                        socket.close();
                        return;

                    case Protocol.GET_POST:
                        postController.handleGetAllPosts(client);
                        break;
                    case Protocol.POST_TCN:
                        postController.handleGetUserPosts(client, id);
                        break;
                    case Protocol.ADD_COMMENT:
                        String commentPostId = input.readUTF();
                        String commentContent = input.readUTF();
                        postController.handleAddComment(client, commentPostId, commentContent);
                        break;
                    case Protocol.EDIT_POST:
                        String editPostId = input.readUTF();
                        String newContent = input.readUTF();
                        String newImageUrl = input.readUTF();
                        postController.handleEditPost(client, editPostId, newContent, newImageUrl);
                        break;
                    case Protocol.DELETE_POST:
                        String deletePostId = input.readUTF();
                        postController.handleDeletePost(client, deletePostId);
                        break;
                    case Protocol.PHAT_POST:
                        String UserId = input.readUTF();
                        input.readUTF(); // NameUser
                        input.readUTF(); // Avatar
                        String Content = input.readUTF();
                        String Picture = input.readUTF();
                        input.readUTF(); // Time
                        postController.handleAddPost(UserId, Content, Picture);
                        break;
                    case Protocol.MESSAGE:
                        String receiverId = input.readUTF();
                        String content = input.readUTF();
                        messageController.handlePrivateMessage(client, receiverId, content);
                        break;
                    case Protocol.FILE:
                        receiverId = input.readUTF();
                        String fileName = input.readUTF();
                        byte[] fileData = readValidatedPayload(input, client, "File vượt quá giới hạn 10MB.", "file");
                        if (fileData == null) continue;
                        messageController.handlePrivateFile(client, receiverId, fileName, fileData);
                        break;
                    case Protocol.IMAGE:
                        receiverId = input.readUTF();
                        String imageName = input.readUTF();
                        byte[] imageData = readValidatedPayload(input, client, "Ảnh vượt quá giới hạn 10MB.", "image");
                        if (imageData == null) continue;
                        messageController.handlePrivateImage(client, receiverId, imageName, imageData);
                        break;
                    case Protocol.VOICE:
                        receiverId = input.readUTF();
                        String voiceName = input.readUTF();
                        byte[] voiceData = readValidatedPayload(input, client, "Ghi âm vượt quá giới hạn 10MB.", "voice");
                        if (voiceData == null) continue;
                        messageController.handlePrivateVoice(client, receiverId, voiceName, voiceData);
                        break;
                    case Protocol.TONG:
                        content = input.readUTF();
                        messageController.handleBroadcastMessage(client, content);
                        break;
                    case Protocol.TONG_FILE:
                        fileName = input.readUTF();
                        fileData = readValidatedPayload(input, client, "File vượt quá giới hạn 10MB.", "broadcast file");
                        if (fileData == null) continue;
                        messageController.handleBroadcastFile(client, fileName, fileData);
                        break;
                    case Protocol.TONG_IMAGE:
                        imageName = input.readUTF();
                        imageData = readValidatedPayload(input, client, "Ảnh vượt quá giới hạn 10MB.", "broadcast image");
                        if (imageData == null) continue;
                        messageController.handleBroadcastImage(client, imageName, imageData);
                        break;
                    case Protocol.TONG_VOICE:
                        voiceName = input.readUTF();
                        voiceData = readValidatedPayload(input, client, "Ghi âm vượt quá giới hạn 10MB.", "broadcast voice");
                        if (voiceData == null) continue;
                        messageController.handleBroadcastVoice(client, voiceName, voiceData);
                        break;
                    case Protocol.TONG_EMOJI:
                        String emoji = input.readUTF();
                        messageController.handleBroadcastEmoji(client, emoji);
                        break;
                    case Protocol.GET_MESSAGES:
                        String partnerId = input.readUTF();
                        messageController.handleGetMessages(client, partnerId);
                        break;
                    case Protocol.GET_CLIENTS:
                        clientController.sendClientList(client, id);
                        break;
                }
            }
        } catch (IOException e) {
            System.out.println("[MÁY CHỦ] Mất kết nối: " + e.getMessage());
            if (client != null && !disconnected) {
                clientController.removeClient(client);
                messageController.handleBroadcastMessage(client, "[Máy chủ] " + client.getUsername() + " đã rời khỏi chat.");
            }
        } finally {
            try {
                if (socket != null && !socket.isClosed()) {
                    socket.close();
                }
            } catch (IOException e) {
                System.out.println("[MÁY CHỦ] Lỗi khi đóng socket: " + e.getMessage());
            }
        }
    }
}
