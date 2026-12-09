package com.example.social_network_application.Server.View;


import com.example.social_network_application.Server.Model.Client;
import com.example.social_network_application.Server.Model.Message;
import com.example.social_network_application.Util.Protocol;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class NetworkView {
    private DataOutputStream output;

    public NetworkView(DataOutputStream output) {
        this.output = output;
    }

    private static String safe(String s) {
        return s != null ? s : "";
    }

    public void sendMessage(String senderId, String senderName, String message) throws IOException {
        output.writeUTF(Protocol.TEXT);
        output.writeUTF(safe(senderId));
        output.writeUTF(safe(senderName));
        output.writeUTF(safe(message));
        output.flush();
    }

    public void sendFile(String senderId, String senderName, String fileName, byte[] data) throws IOException {
        output.writeUTF(Protocol.FILE);
        output.writeUTF(safe(senderId));
        output.writeUTF(safe(senderName));
        output.writeUTF(safe(fileName));
        output.writeLong(data.length);
        output.write(data);
        output.flush();
    }

    public void sendImage(String senderId, String senderName, String imageName, byte[] data) throws IOException {
        output.writeUTF(Protocol.IMAGE);
        output.writeUTF(safe(senderId));
        output.writeUTF(safe(senderName));
        output.writeUTF(safe(imageName));
        output.writeLong(data.length);
        output.write(data);
        output.flush();
    }

    public void sendVoice(String senderId, String senderName, String voiceName, byte[] data) throws IOException {
        output.writeUTF(Protocol.VOICE);
        output.writeUTF(safe(senderId));
        output.writeUTF(safe(senderName));
        output.writeUTF(safe(voiceName));
        output.writeLong(data.length);
        output.write(data);
        output.flush();
    }

    public void sendBroadcastMessage(String senderId, String message) throws IOException {
        output.writeUTF(Protocol.TONG);
        output.writeUTF(senderId);
        output.writeUTF(message);
        output.flush();
    }

    public void sendBroadcastFile(String senderName, String fileName, byte[] data) throws IOException {
        output.writeUTF(Protocol.TONG_FILE);
        output.writeUTF(senderName);
        output.writeUTF(fileName);
        output.writeLong(data.length);
        output.write(data);
        output.flush();
    }

    public void sendBroadcastImage(String senderName, String imageName, byte[] data) throws IOException {
        output.writeUTF(Protocol.TONG_IMAGE);
        output.writeUTF(senderName);
        output.writeUTF(imageName);
        output.writeLong(data.length);
        output.write(data);
        output.flush();
    }

    public void sendBroadcastVoice(String senderName, String voiceName, byte[] data) throws IOException {
        output.writeUTF(Protocol.TONG_VOICE);
        output.writeUTF(senderName);
        output.writeUTF(voiceName);
        output.writeLong(data.length);
        output.write(data);
        output.flush();
    }

    public void sendBroadcastEmoji(String senderName, String emoji) throws IOException {
        output.writeUTF(Protocol.TONG_EMOJI);
        output.writeUTF(senderName);
        output.writeUTF(emoji);
        output.flush();
    }

    public void sendClientList(List<Client> clients,String id) throws IOException {
        StringBuilder clientList = new StringBuilder();
        for (Client client : clients) {
            if (clientList.length() > 0) clientList.append(",");
            clientList.append(client.getId()).append(":").append(client.getUsername());
        }

        for (Client client : clients){
            if (client.getId() != id){
                output.writeUTF(Protocol.CLIENT_LIST);
                output.writeUTF(clientList.toString());
                output.flush();
            }
        }

    }


    public void sendMessages(String partnerId, List<Message> messages) throws IOException {
        output.writeUTF(Protocol.MESSAGES);
        output.writeUTF(safe(partnerId));
        output.writeInt(messages.size());
        for (Message msg : messages) {
            output.writeUTF(safe(msg.getSenderId()));
            String type = msg.getType() != null ? msg.getType() : Protocol.MESSAGE;
            output.writeUTF(type);
            byte[] content = msg.getContent() != null ? msg.getContent() : new byte[0];
            if (type.equals(Protocol.MESSAGE)) {
                output.writeUTF(new String(content, StandardCharsets.UTF_8));
            } else {
                output.writeLong(content.length);
                output.write(content);
            }
            String fileName = msg.getFileName();
            if (fileName == null || fileName.isEmpty()) {
                String ts = msg.getTimestamp() != null ? msg.getTimestamp().toString().replace(":", "-") : "0";
                fileName = "file_" + ts;
            }
            output.writeUTF(fileName);
        }
        output.flush();
    }

    public void sendPost(String id, String name , String urlAvatar,String content,String urlImage,String thoiGian) throws IOException {
        output.writeUTF(Protocol.POST);
        output.writeUTF(id);
        output.writeUTF(name);
        output.writeUTF(urlAvatar);
        output.writeUTF(content);
        output.writeUTF(urlImage);
        output.writeUTF(thoiGian);
        output.flush();
    }

    public void sendPost_Server(String id, String name , String urlAvatar,String content,String urlImage,String thoiGian) throws IOException {
        output.writeUTF(Protocol.PHAT_POST);
        output.writeUTF(id);
        output.writeUTF(name);
        output.writeUTF(urlAvatar);
        output.writeUTF(content);
        output.writeUTF(urlImage);
        output.writeUTF(thoiGian);
        output.flush();
    }
}
