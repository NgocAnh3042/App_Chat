package com.example.social_network_application.Client.View;


import com.example.social_network_application.Client.Model.Client;

import javax.swing.*;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.List;

public class NetworkView {
    private final DataOutputStream output;

    public NetworkView(Socket socket) throws IOException {
        this.output = new DataOutputStream(socket.getOutputStream());
    }

//        public void sendMessage(String senderId, String message) throws IOException {
//            output.writeUTF("TEXT");
//            output.writeUTF(senderId);
//            output.writeUTF(message);
//            output.flush();
//        }

        public void sendFile(String senderName, String fileName, byte[] data) throws IOException {
            output.writeUTF("FILE");
            output.writeUTF(senderName);
            output.writeUTF(fileName);
            output.writeLong(data.length);
            output.write(data);
            output.flush();
        }

        public void sendImage(String senderName, String imageName, byte[] data) throws IOException {
            output.writeUTF("IMAGE");
            output.writeUTF(senderName);
            output.writeUTF(imageName);
            output.writeLong(data.length);
            output.write(data);
            output.flush();
        }

        public void sendVoice(String senderName, String voiceName, byte[] data) throws IOException {
            output.writeUTF("VOICE");
            output.writeUTF(senderName);
            output.writeUTF(voiceName);
            output.writeLong(data.length);
            output.write(data);
            output.flush();
        }

        public void sendBroadcastMessage(String senderId, String message) throws IOException {
            output.writeUTF("TONG");
            output.writeUTF(senderId);
            output.writeUTF(message);
            output.flush();
        }

        public void sendBroadcastFile(String senderName, String fileName, byte[] data) throws IOException {
            output.writeUTF("TONG_FILE");
            output.writeUTF(senderName);
            output.writeUTF(fileName);
            output.writeLong(data.length);
            output.write(data);
            output.flush();
        }

        public void sendBroadcastImage(String senderName, String imageName, byte[] data) throws IOException {
            output.writeUTF("TONG_IMAGE");
            output.writeUTF(senderName);
            output.writeUTF(imageName);
            output.writeLong(data.length);
            output.write(data);
            output.flush();
        }

        public void sendBroadcastVoice(String senderName, String voiceName, byte[] data) throws IOException {
            output.writeUTF("TONG_VOICE");
            output.writeUTF(senderName);
            output.writeUTF(voiceName);
            output.writeLong(data.length);
            output.write(data);
            output.flush();
        }

        public void sendBroadcastEmoji(String senderName, String emoji) throws IOException {
            output.writeUTF("TONG_EMOJI");
            output.writeUTF(senderName);
            output.writeUTF(emoji);
            output.flush();
        }

        public void sendClientList(List<Client> clients, String id) throws IOException {
            StringBuilder clientList = new StringBuilder();
            for (Client client : clients) {
                if (clientList.length() > 0) clientList.append(",");
                clientList.append(client.getId()).append(":").append(client.getUsername());
            }

            for (Client client : clients){
                if (client.getId() != id){
                    output.writeUTF("CLIENT_LIST");
                    output.writeUTF(clientList.toString());
                    output.flush();
                }
            }

        }


        public void sendMessages(String content ,String id ,boolean tongRiengTu) throws IOException {
            if (content.isEmpty()){
                JOptionPane.showMessageDialog(null, "Nội dung không được để trống");
                return;
            }
            if (!tongRiengTu) {
                if (id != null) {
                    output.writeUTF("MESSAGE");
                    output.writeUTF(id);
                    output.writeUTF(content);
                    output.flush();
                }
            } else {
                output.writeUTF("TONG");
                output.writeUTF(content);
                output.flush();
            }
        }
        public void sendPosts(){

        }
    }