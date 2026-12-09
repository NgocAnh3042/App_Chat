package com.example.social_network_application.Client.View;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.function.Consumer;

public class NetworkManager {
    private Socket socket;
    private DataInputStream input;
    private DataOutputStream output;
    private boolean running = true;

    public void connect(String host, int port, String userId, String userName) {
        try {
            socket = new Socket(host, port);
            input = new DataInputStream(socket.getInputStream());
            output = new DataOutputStream(socket.getOutputStream());
            output.writeUTF(userId);
            output.writeUTF(userName);
            output.flush();
        } catch (IOException e) {
            throw new RuntimeException("Failed to connect to server", e);
        }
    }

    public void startReceivingMessages() {
        new Thread(() -> {
            try {
                while (running && !socket.isClosed() && socket.isConnected()) {
                    String type = input.readUTF();
                    // Xử lý các loại tin nhắn (TEXT, IMAGE, FILE, VOICE, CLIENT_LIST, MESSAGES)
                    // Gọi callback phù hợp thông qua Consumer
                }
            } catch (IOException e) {
                System.err.println("Error receiving data from server: " + e.getMessage());
                disconnect();
            }
        }).start();
    }

    public void requestClientList() throws IOException {
        output.writeUTF("GET_CLIENTS");
        output.flush();
    }

    public void sendPublicMessage(String message) throws IOException {
        output.writeUTF("TONG");
        output.writeUTF(message);
        output.flush();
    }

    public void sendPrivateMessage(String recipientId, String message) throws IOException {
        output.writeUTF("MESSAGE");
        output.writeUTF(recipientId);
        output.writeUTF(message);
        output.flush();
    }

    public void sendFile(String type, String fileName, byte[] data, String recipientId, boolean isPublic) throws IOException {
        output.writeUTF(isPublic ? "TONG_" + type : type);
        if (!isPublic) output.writeUTF(recipientId);
        output.writeUTF(fileName);
        output.writeLong(data.length);
        output.write(data);
        output.flush();
    }

    public void disconnect() {
        running = false;
        try {
            if (output != null) {
                output.writeUTF("DISCONNECT");
                output.flush();
            }
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException e) {
            System.err.println("Error disconnecting: " + e.getMessage());
        }
    }
}