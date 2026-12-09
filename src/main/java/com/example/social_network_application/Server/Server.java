package com.example.social_network_application.Server;

import com.example.social_network_application.Server.Controller.ClientController;
import com.example.social_network_application.Server.Controller.MessageController;
import com.example.social_network_application.Server.Model.Client;
import com.example.social_network_application.Server.Model.Comment;
import com.example.social_network_application.Server.Model.MessageRepository;
import com.example.social_network_application.Server.Model.Post;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;
import java.io.*;
import java.net.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Server {
    private final int port;
    private ServerSocket serverSocket;
    private volatile boolean running = true;
    private final List<Client> clients = Collections.synchronizedList(new ArrayList<>());
    private final MessageController messageController = new MessageController(clients);
    private final ClientController clientController = new ClientController(clients);

    public Server() {
        this(Constants.PORT);
    }

    public Server(int port) {
        this.port = port;
    }

    public int getLocalPort() {
        return serverSocket != null ? serverSocket.getLocalPort() : port;
    }

    public void stop() {
        running = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            System.err.println("[MÁY CHỦ] Lỗi khi đóng ServerSocket: " + e.getMessage());
        }
        List<Client> snapshot;
        synchronized (clients) {
            snapshot = new ArrayList<>(clients);
        }
        for (Client c : snapshot) {
            try {
                if (c.getSocket() != null && !c.getSocket().isClosed()) {
                    c.getSocket().close();
                }
            } catch (IOException ignored) {
            }
        }
    }

    public void start() throws IOException {
        serverSocket = new ServerSocket(port);
        System.out.println("[MÁY CHỦ] Đang chạy trên cổng " + serverSocket.getLocalPort());

        while (running) {
            try {
                Socket socket = serverSocket.accept();
                System.out.println("[MÁY CHỦ] Kết nối mới từ " + socket.getInetAddress());
                Thread t = new Thread(() -> handleClient(socket));
                t.setDaemon(true);
                t.start();
            } catch (SocketException e) {
                if (!running) {
                    break;
                }
                throw e;
            }
        }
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

    private void handleClient(Socket socket) {
        Client client = null;
        boolean disconnected = false;
        try {
            DataInputStream input = new DataInputStream(socket.getInputStream());

            String id = input.readUTF();
            String username = input.readUTF();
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
                        try {
                            List<Post> posts = MessageRepository.getAllPosts();
                            synchronized (client.getSendLock()) {
                                DataOutputStream out = client.getOutputStream();
                                out.writeUTF(Protocol.POST);
                                out.writeInt(posts.size());
                                for (Post post : posts) {
                                    out.writeUTF(safeStr(post.getId()));
                                    out.writeUTF(safeStr(post.getUserId()));
                                    out.writeUTF(safeStr(post.getUsername()));
                                    out.writeUTF(safeStr(post.getAvatarUrl()));
                                    out.writeUTF(safeStr(post.getContent()));
                                    out.writeUTF(safeStr(post.getImageUrl()));
                                    out.writeUTF(safeStr(post.getCreatedAt()));
                                    List<Comment> comments = post.getComments();
                                    out.writeInt(comments.size());
                                    for (Comment c : comments) {
                                        out.writeUTF(safeStr(c.getId()));
                                        out.writeUTF(safeStr(c.getUsername()));
                                        out.writeUTF(safeStr(c.getAvatarUrl()));
                                        out.writeUTF(safeStr(c.getContent()));
                                        out.writeUTF(safeStr(c.getCreatedAt()));
                                    }
                                }
                                out.flush();
                            }
                        } catch (SQLException e) {
                            sendError(client, "Lỗi truy vấn bài viết: " + e.getMessage());
                            e.printStackTrace();
                        } catch (IOException e) {
                            System.err.println("[MÁY CHỦ] Lỗi gửi bài viết: " + e.getMessage());
                        }
                        break;
                    case Protocol.POST_TCN:
                        try {
                            List<Post> posts = MessageRepository.getAllPostsByUserId(id);
                            synchronized (client.getSendLock()) {
                                DataOutputStream out = client.getOutputStream();
                                out.writeUTF(Protocol.POST_TCN);
                                out.writeInt(posts.size());
                                for (Post post : posts) {
                                    out.writeUTF(safeStr(post.getId()));
                                    out.writeUTF(safeStr(post.getUserId()));
                                    out.writeUTF(safeStr(post.getUsername()));
                                    out.writeUTF(safeStr(post.getAvatarUrl()));
                                    out.writeUTF(safeStr(post.getContent()));
                                    out.writeUTF(safeStr(post.getImageUrl()));
                                    out.writeUTF(safeStr(post.getCreatedAt()));
                                    List<Comment> comments = post.getComments();
                                    out.writeInt(comments.size());
                                    for (Comment c : comments) {
                                        out.writeUTF(safeStr(c.getId()));
                                        out.writeUTF(safeStr(c.getUsername()));
                                        out.writeUTF(safeStr(c.getAvatarUrl()));
                                        out.writeUTF(safeStr(c.getContent()));
                                        out.writeUTF(safeStr(c.getCreatedAt()));
                                    }
                                }
                                out.flush();
                            }
                        } catch (SQLException e) {
                            sendError(client, "Lỗi truy vấn bài viết: " + e.getMessage());
                            e.printStackTrace();
                        } catch (IOException e) {
                            System.err.println("[MÁY CHỦ] Lỗi gửi bài viết: " + e.getMessage());
                        }
                        break;
                    case Protocol.ADD_COMMENT:
                        String commentPostId = input.readUTF();
                        String commentContent = input.readUTF();
                        try {
                            Comment saved = MessageRepository.addComment(commentPostId, client.getId(), commentContent);
                            if (saved != null) {
                                messageController.handleBroadcastComment(saved);
                            }
                        } catch (SQLException e) {
                            sendError(client, "Lỗi lưu bình luận: " + e.getMessage());
                            e.printStackTrace();
                        }
                        break;
                    case Protocol.EDIT_POST:
                        String editPostId = input.readUTF();
                        String newContent = input.readUTF();
                        String newImageUrl = input.readUTF();
                        try {
                            if (MessageRepository.updatePost(editPostId, client.getId(), newContent, newImageUrl)) {
                                messageController.handleBroadcastPostEdited(editPostId, newContent, newImageUrl);
                            }
                        } catch (SQLException e) {
                            sendError(client, "Lỗi cập nhật bài viết: " + e.getMessage());
                            e.printStackTrace();
                        }
                        break;
                    case Protocol.DELETE_POST:
                        String deletePostId = input.readUTF();
                        try {
                            if (MessageRepository.deletePost(deletePostId, client.getId())) {
                                messageController.handleBroadcastPostDeleted(deletePostId);
                            }
                        } catch (SQLException e) {
                            sendError(client, "Lỗi xóa bài viết: " + e.getMessage());
                            e.printStackTrace();
                        }
                        break;
                    case Protocol.PHAT_POST:
                        String UserId = input.readUTF();
                        input.readUTF(); // NameUser
                        input.readUTF(); // Avatar
                        String Content = input.readUTF();
                        String Picture = input.readUTF();
                        input.readUTF(); // Time
                        MessageRepository.addPost(UserId, Content, Picture);
                        break;
                    case Protocol.MESSAGE:
                        String receiverId = input.readUTF();
                        String content = input.readUTF();
                        messageController.handlePrivateMessage(client, receiverId, content);
                        break;
                    case Protocol.FILE:
                        receiverId = input.readUTF();
                        String fileName = input.readUTF();
                        long fileSize = input.readLong();
                        if (fileSize < 0) throw new IOException("Invalid file size: " + fileSize);
                        if (fileSize > Constants.MAX_FILE_SIZE) {
                            discardBytes(input, fileSize);
                            sendError(client, "File vượt quá giới hạn 10MB.");
                            continue;
                        }
                        byte[] fileData = new byte[(int) fileSize];
                        input.readFully(fileData);
                        messageController.handlePrivateFile(client, receiverId, fileName, fileData);
                        break;
                    case Protocol.IMAGE:
                        receiverId = input.readUTF();
                        String imageName = input.readUTF();
                        fileSize = input.readLong();
                        if (fileSize < 0) throw new IOException("Invalid image size: " + fileSize);
                        if (fileSize > Constants.MAX_FILE_SIZE) {
                            discardBytes(input, fileSize);
                            sendError(client, "Ảnh vượt quá giới hạn 10MB.");
                            continue;
                        }
                        byte[] imageData = new byte[(int) fileSize];
                        input.readFully(imageData);
                        messageController.handlePrivateImage(client, receiverId, imageName, imageData);
                        break;
                    case Protocol.VOICE:
                        receiverId = input.readUTF();
                        String voiceName = input.readUTF();
                        fileSize = input.readLong();
                        if (fileSize < 0) throw new IOException("Invalid voice size: " + fileSize);
                        if (fileSize > Constants.MAX_FILE_SIZE) {
                            discardBytes(input, fileSize);
                            sendError(client, "Ghi âm vượt quá giới hạn 10MB.");
                            continue;
                        }
                        byte[] voiceData = new byte[(int) fileSize];
                        input.readFully(voiceData);
                        messageController.handlePrivateVoice(client, receiverId, voiceName, voiceData);
                        break;
                    case Protocol.TONG:
                        content = input.readUTF();
                        messageController.handleBroadcastMessage(client, content);
                        break;
                    case Protocol.TONG_FILE:
                        fileName = input.readUTF();
                        fileSize = input.readLong();
                        if (fileSize < 0) throw new IOException("Invalid broadcast file size: " + fileSize);
                        if (fileSize > Constants.MAX_FILE_SIZE) {
                            discardBytes(input, fileSize);
                            sendError(client, "File vượt quá giới hạn 10MB.");
                            continue;
                        }
                        fileData = new byte[(int) fileSize];
                        input.readFully(fileData);
                        messageController.handleBroadcastFile(client, fileName, fileData);
                        break;
                    case Protocol.TONG_IMAGE:
                        imageName = input.readUTF();
                        fileSize = input.readLong();
                        if (fileSize < 0) throw new IOException("Invalid broadcast image size: " + fileSize);
                        if (fileSize > Constants.MAX_FILE_SIZE) {
                            discardBytes(input, fileSize);
                            sendError(client, "Ảnh vượt quá giới hạn 10MB.");
                            continue;
                        }
                        imageData = new byte[(int) fileSize];
                        input.readFully(imageData);
                        messageController.handleBroadcastImage(client, imageName, imageData);
                        break;
                    case Protocol.TONG_VOICE:
                        voiceName = input.readUTF();
                        fileSize = input.readLong();
                        if (fileSize < 0) throw new IOException("Invalid broadcast voice size: " + fileSize);
                        if (fileSize > Constants.MAX_FILE_SIZE) {
                            discardBytes(input, fileSize);
                            sendError(client, "Ghi âm vượt quá giới hạn 10MB.");
                            continue;
                        }
                        voiceData = new byte[(int) fileSize];
                        input.readFully(voiceData);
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

    public static void main(String[] args) throws IOException {
        new Server().start();
    }
}
