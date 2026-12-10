package com.example.social_network_application.Server.Model;

import java.sql.Timestamp;

public class Message {
    private String senderId;
    private String receiverId;
    private byte[] content;
    private String type; // MESSAGE, FILE, IMAGE, VOICE, EMOJI
    private String fileName;
    private Timestamp timestamp;

    public String getSenderId() { return senderId; }
    public void setSenderId(String senderId) { this.senderId = senderId; }
    public String getReceiverId() { return receiverId; }
    public void setReceiverId(String receiverId) { this.receiverId = receiverId; }
    public byte[] getContent() { return content; }
    public void setContent(byte[] content) { this.content = content; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public Timestamp getTimestamp() { return timestamp; }
    public void setTimestamp(Timestamp timestamp) { this.timestamp = timestamp; }
}
