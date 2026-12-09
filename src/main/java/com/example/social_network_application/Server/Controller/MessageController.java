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

    public MessageController(List<Client> clients) {
        this.clients = clients;
    }

    private List<Client> snapshotClients() {
        synchronized (clients) {
            return new ArrayList<>(clients);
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

        for (Client client : snapshotClients()) {
            if (client.getId().equals(receiverId)) {
                try {
                    synchronized (client.getSendLock()) {
                        new NetworkView(client.getOutputStream())
                                .sendMessage(sender.getId(), sender.getUsername(), content);
                    }
                } catch (IOException e) {
                    System.err.println("[MÁY CHỦ] Lỗi gửi tin nhắn riêng tới " + receiverId + ": " + e.getMessage());
                }
            }
        }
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

        for (Client client : snapshotClients()) {
            if (client.getId().equals(receiverId)) {
                try {
                    synchronized (client.getSendLock()) {
                        new NetworkView(client.getOutputStream())
                                .sendFile(sender.getId(), sender.getUsername(), fileName, data);
                    }
                } catch (IOException e) {
                    System.err.println("[MÁY CHỦ] Lỗi gửi file riêng tới " + receiverId + ": " + e.getMessage());
                }
            }
        }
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

        for (Client client : snapshotClients()) {
            if (client.getId().equals(receiverId)) {
                try {
                    synchronized (client.getSendLock()) {
                        new NetworkView(client.getOutputStream())
                                .sendImage(sender.getId(), sender.getUsername(), imageName, data);
                    }
                } catch (IOException e) {
                    System.err.println("[MÁY CHỦ] Lỗi gửi ảnh riêng tới " + receiverId + ": " + e.getMessage());
                }
            }
        }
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

        for (Client client : snapshotClients()) {
            if (client.getId().equals(receiverId)) {
                try {
                    synchronized (client.getSendLock()) {
                        new NetworkView(client.getOutputStream())
                                .sendVoice(sender.getId(), sender.getUsername(), voiceName, data);
                    }
                } catch (IOException e) {
                    System.err.println("[MÁY CHỦ] Lỗi gửi ghi âm riêng tới " + receiverId + ": " + e.getMessage());
                }
            }
        }
    }

    public void handleBroadcastMessage(Client sender, String content) {
        for (Client client : snapshotClients()) {
            if (!client.getId().equals(sender.getId())) {
                try {
                    synchronized (client.getSendLock()) {
                        new NetworkView(client.getOutputStream())
                                .sendBroadcastMessage(sender.getId(), sender.getUsername() + ": " + content);
                    }
                } catch (IOException e) {
                    System.err.println("[MÁY CHỦ] Lỗi broadcast tin nhắn tới " + client.getUsername() + ": " + e.getMessage());
                }
            }
        }
    }

    public void handleBroadcastFile(Client sender, String fileName, byte[] data) {
        for (Client client : snapshotClients()) {
            if (!client.getId().equals(sender.getId())) {
                try {
                    synchronized (client.getSendLock()) {
                        new NetworkView(client.getOutputStream())
                                .sendBroadcastFile(sender.getUsername(), fileName, data);
                    }
                } catch (IOException e) {
                    System.err.println("[MÁY CHỦ] Lỗi broadcast file tới " + client.getUsername() + ": " + e.getMessage());
                }
            }
        }
    }

    public void handleBroadcastImage(Client sender, String imageName, byte[] data) {
        for (Client client : snapshotClients()) {
            if (!client.getId().equals(sender.getId())) {
                try {
                    synchronized (client.getSendLock()) {
                        new NetworkView(client.getOutputStream())
                                .sendBroadcastImage(sender.getUsername(), imageName, data);
                    }
                } catch (IOException e) {
                    System.err.println("[MÁY CHỦ] Lỗi broadcast ảnh tới " + client.getUsername() + ": " + e.getMessage());
                }
            }
        }
    }

    public void handleBroadcastVoice(Client sender, String voiceName, byte[] data) {
        for (Client client : snapshotClients()) {
            if (!client.getId().equals(sender.getId())) {
                try {
                    synchronized (client.getSendLock()) {
                        new NetworkView(client.getOutputStream())
                                .sendBroadcastVoice(sender.getUsername(), voiceName, data);
                    }
                } catch (IOException e) {
                    System.err.println("[MÁY CHỦ] Lỗi broadcast voice tới " + client.getUsername() + ": " + e.getMessage());
                }
            }
        }
    }

    public void handleBroadcastEmoji(Client sender, String emoji) {
        for (Client client : snapshotClients()) {
            if (!client.getId().equals(sender.getId())) {
                try {
                    synchronized (client.getSendLock()) {
                        new NetworkView(client.getOutputStream())
                                .sendBroadcastEmoji(sender.getUsername(), emoji);
                    }
                } catch (IOException e) {
                    System.err.println("[MÁY CHỦ] Lỗi broadcast emoji tới " + client.getUsername() + ": " + e.getMessage());
                }
            }
        }
    }

    public void handleBroadcastPost(Client sender, String UserId, String NameUser, String Avatar, String Content, String Picture, String Time) {
        for (Client client : snapshotClients()) {
            if (!client.getId().equals(sender.getId())) {
                try {
                    synchronized (client.getSendLock()) {
                        new NetworkView(client.getOutputStream()).sendPost(UserId, NameUser, Avatar, Content, Picture, Time);
                    }
                } catch (IOException e) {
                    System.err.println("[MÁY CHỦ] Lỗi broadcast bài viết tới " + client.getUsername() + ": " + e.getMessage());
                }
            }
        }
    }

    public void handleBroadcastComment(Comment comment) {
        for (Client client : snapshotClients()) {
            try {
                synchronized (client.getSendLock()) {
                    DataOutputStream out = client.getOutputStream();
                    out.writeUTF(Protocol.NEW_COMMENT);
                    out.writeUTF(comment.getPostId());
                    out.writeUTF(comment.getId());
                    out.writeUTF(comment.getUserId());
                    out.writeUTF(comment.getUsername());
                    out.writeUTF(comment.getAvatarUrl());
                    out.writeUTF(comment.getContent());
                    out.writeUTF(comment.getCreatedAt());
                    out.flush();
                }
            } catch (IOException e) {
                System.err.println("[MÁY CHỦ] Lỗi broadcast bình luận tới " + client.getUsername() + ": " + e.getMessage());
            }
        }
    }

    public void handleBroadcastPostEdited(String postId, String newContent, String newImageUrl) {
        for (Client client : snapshotClients()) {
            try {
                synchronized (client.getSendLock()) {
                    DataOutputStream out = client.getOutputStream();
                    out.writeUTF(Protocol.POST_EDITED);
                    out.writeUTF(postId != null ? postId : "");
                    out.writeUTF(newContent != null ? newContent : "");
                    out.writeUTF(newImageUrl != null ? newImageUrl : "");
                    out.flush();
                }
            } catch (IOException e) {
                System.err.println("[MÁY CHỦ] Lỗi broadcast sửa bài viết tới " + client.getUsername() + ": " + e.getMessage());
            }
        }
    }

    public void handleBroadcastPostDeleted(String postId) {
        for (Client client : snapshotClients()) {
            try {
                synchronized (client.getSendLock()) {
                    DataOutputStream out = client.getOutputStream();
                    out.writeUTF(Protocol.POST_DELETED);
                    out.writeUTF(postId != null ? postId : "");
                    out.flush();
                }
            } catch (IOException e) {
                System.err.println("[MÁY CHỦ] Lỗi broadcast xóa bài viết tới " + client.getUsername() + ": " + e.getMessage());
            }
        }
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
