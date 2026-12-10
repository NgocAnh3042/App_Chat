package com.example.social_network_application.Server.Controller;

import com.example.social_network_application.Server.Model.Client;
import com.example.social_network_application.Server.Model.Comment;
import com.example.social_network_application.Server.Model.Message;
import com.example.social_network_application.Server.Repository.ChatMessageRepository;
import com.example.social_network_application.Server.View.NetworkView;
import com.example.social_network_application.Util.Protocol;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class MessageController {
    private final ChatMessageRepository repository = new ChatMessageRepository();
    private final List<Client> clients;

    @FunctionalInterface
    private interface ClientWriteAction {
        void write(DataOutputStream out) throws IOException;
    }

    public MessageController(List<Client> clients) {
        this.clients = clients;
    }

    private List<Client> snapshotClients() {
        synchronized (clients) {
            return new ArrayList<>(clients);
        }
    }

    private void sendToReceiver(String receiverId, String errorLabel, ClientWriteAction action) {
        for (Client client : snapshotClients()) {
            if (client.getId().equals(receiverId)) {
                try {
                    synchronized (client.getSendLock()) {
                        action.write(client.getOutputStream());
                    }
                } catch (IOException e) {
                    System.err.println("[MÁY CHỦ] Lỗi gửi " + errorLabel + " tới " + receiverId + ": " + e.getMessage());
                }
            }
        }
    }

    private void broadcastToOthers(Client sender, String errorLabel, ClientWriteAction action) {
        for (Client client : snapshotClients()) {
            if (!client.getId().equals(sender.getId())) {
                try {
                    synchronized (client.getSendLock()) {
                        action.write(client.getOutputStream());
                    }
                } catch (IOException e) {
                    System.err.println("[MÁY CHỦ] Lỗi broadcast " + errorLabel + " tới " + client.getUsername() + ": " + e.getMessage());
                }
            }
        }
    }

    private void broadcastToAll(String errorLabel, ClientWriteAction action) {
        for (Client client : snapshotClients()) {
            try {
                synchronized (client.getSendLock()) {
                    action.write(client.getOutputStream());
                }
            } catch (IOException e) {
                System.err.println("[MÁY CHỦ] Lỗi broadcast " + errorLabel + " tới " + client.getUsername() + ": " + e.getMessage());
            }
        }
    }

    public void handlePrivateMessage(Client sender, String receiverId, String content) {
        Message message = new Message();
        message.setSenderId(sender.getId());
        message.setReceiverId(receiverId);
        message.setContent(content.getBytes(StandardCharsets.UTF_8));
        message.setType(Protocol.MESSAGE);
        try {
            repository.saveMessage(message);
        } catch (SQLException e) {
            System.out.println("[MÁY CHỦ] Lỗi lưu tin nhắn: " + e.getMessage());
        }

        sendToReceiver(receiverId, "tin nhắn riêng",
                out -> new NetworkView(out).sendMessage(sender.getId(), sender.getUsername(), content));
    }

    public void handlePrivateFile(Client sender, String receiverId, String fileName, byte[] data) {
        Message message = new Message();
        message.setSenderId(sender.getId());
        message.setReceiverId(receiverId);
        message.setContent(data);
        message.setType(Protocol.FILE);
        message.setFileName(fileName);
        try {
            repository.saveMessage(message);
        } catch (SQLException e) {
            System.out.println("[MÁY CHỦ] Lỗi lưu file: " + e.getMessage());
        }

        sendToReceiver(receiverId, "file riêng",
                out -> new NetworkView(out).sendFile(sender.getId(), sender.getUsername(), fileName, data));
    }

    public void handlePrivateImage(Client sender, String receiverId, String imageName, byte[] data) {
        Message message = new Message();
        message.setSenderId(sender.getId());
        message.setReceiverId(receiverId);
        message.setContent(data);
        message.setType(Protocol.IMAGE);
        message.setFileName(imageName);
        try {
            repository.saveMessage(message);
        } catch (SQLException e) {
            System.out.println("[MÁY CHỦ] Lỗi lưu ảnh: " + e.getMessage());
        }

        sendToReceiver(receiverId, "ảnh riêng",
                out -> new NetworkView(out).sendImage(sender.getId(), sender.getUsername(), imageName, data));
    }

    public void handlePrivateVoice(Client sender, String receiverId, String voiceName, byte[] data) {
        Message message = new Message();
        message.setSenderId(sender.getId());
        message.setReceiverId(receiverId);
        message.setContent(data);
        message.setType(Protocol.VOICE);
        message.setFileName(voiceName);
        try {
            repository.saveMessage(message);
        } catch (SQLException e) {
            System.out.println("[MÁY CHỦ] Lỗi lưu ghi âm: " + e.getMessage());
        }

        sendToReceiver(receiverId, "ghi âm riêng",
                out -> new NetworkView(out).sendVoice(sender.getId(), sender.getUsername(), voiceName, data));
    }

    public void handleBroadcastMessage(Client sender, String content) {
        broadcastToOthers(sender, "tin nhắn",
                out -> new NetworkView(out).sendBroadcastMessage(sender.getId(), sender.getUsername() + ": " + content));
    }

    public void handleBroadcastFile(Client sender, String fileName, byte[] data) {
        broadcastToOthers(sender, "file",
                out -> new NetworkView(out).sendBroadcastFile(sender.getUsername(), fileName, data));
    }

    public void handleBroadcastImage(Client sender, String imageName, byte[] data) {
        broadcastToOthers(sender, "ảnh",
                out -> new NetworkView(out).sendBroadcastImage(sender.getUsername(), imageName, data));
    }

    public void handleBroadcastVoice(Client sender, String voiceName, byte[] data) {
        broadcastToOthers(sender, "voice",
                out -> new NetworkView(out).sendBroadcastVoice(sender.getUsername(), voiceName, data));
    }

    public void handleBroadcastEmoji(Client sender, String emoji) {
        broadcastToOthers(sender, "emoji",
                out -> new NetworkView(out).sendBroadcastEmoji(sender.getUsername(), emoji));
    }

    public void handleBroadcastPost(Client sender, String UserId, String NameUser, String Avatar, String Content, String Picture, String Time) {
        broadcastToOthers(sender, "bài viết",
                out -> new NetworkView(out).sendPost(UserId, NameUser, Avatar, Content, Picture, Time));
    }

    public void handleBroadcastComment(Comment comment) {
        broadcastToAll("bình luận", out -> {
            out.writeUTF(Protocol.NEW_COMMENT);
            out.writeUTF(comment.getPostId());
            out.writeUTF(comment.getId());
            out.writeUTF(comment.getUserId());
            out.writeUTF(comment.getUsername());
            out.writeUTF(comment.getAvatarUrl());
            out.writeUTF(comment.getContent());
            out.writeUTF(comment.getCreatedAt());
            out.flush();
        });
    }

    public void handleBroadcastPostEdited(String postId, String newContent, String newImageUrl) {
        broadcastToAll("sửa bài viết", out -> {
            out.writeUTF(Protocol.POST_EDITED);
            out.writeUTF(postId != null ? postId : "");
            out.writeUTF(newContent != null ? newContent : "");
            out.writeUTF(newImageUrl != null ? newImageUrl : "");
            out.flush();
        });
    }

    public void handleBroadcastPostDeleted(String postId) {
        broadcastToAll("xóa bài viết", out -> {
            out.writeUTF(Protocol.POST_DELETED);
            out.writeUTF(postId != null ? postId : "");
            out.flush();
        });
    }

    public void handleGetMessages(Client requester, String partnerId) throws IOException {
        try {
            List<Message> messages = repository.getMessages(requester.getId(), partnerId);
            synchronized (requester.getSendLock()) {
                new NetworkView(requester.getOutputStream()).sendMessages(partnerId, messages);
            }
        } catch (SQLException e) {
            System.out.println("[MÁY CHỦ] Lỗi truy vấn lịch sử tin nhắn: " + e.getMessage());
            synchronized (requester.getSendLock()) {
                new NetworkView(requester.getOutputStream()).sendMessages(partnerId, new ArrayList<>());
            }
        }
    }
}
