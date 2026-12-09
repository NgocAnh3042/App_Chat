package com.example.social_network_application.Server.Model;

import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;

public class Client {
    private final String id;
    private final String username;
    private final Socket socket;
    private String avatarUrl;
    private final Object sendLock = new Object();
    private DataOutputStream outputStream;

    public Client(String id, String username, Socket socket) {
        this(id, username, socket, "");
    }

    public Client(String id, String username, Socket socket, String avatarUrl) {
        this.id = id;
        this.username = username;
        this.socket = socket;
        this.avatarUrl = avatarUrl != null ? avatarUrl : "";
    }

    public String getId() { return id; }
    public String getUsername() { return username; }
    public Socket getSocket() { return socket; }
    public String getAvatarUrl() { return avatarUrl != null ? avatarUrl : ""; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl != null ? avatarUrl : ""; }
    public Object getSendLock() { return sendLock; }

    public synchronized DataOutputStream getOutputStream() throws IOException {
        if (outputStream == null && socket != null) {
            outputStream = new DataOutputStream(socket.getOutputStream());
        }
        return outputStream;
    }
}
