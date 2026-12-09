package com.example.social_network_application.Client.Model;

public class Client {
    private String id;
    private String username;

    public Client(String id, String username) {
        this.id = id;
        this.username = username;
    }

    // Getters
    public String getId() { return id; }
    public String getUsername() { return username; }
}