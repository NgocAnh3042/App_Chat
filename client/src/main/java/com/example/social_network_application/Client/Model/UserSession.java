package com.example.social_network_application.Client.Model;


public class UserSession {
    private static UserSession instance;
    private String userId;
    private String name;
    private String email;
    private String urlAvatar;
    private String sessionToken;

    UserSession() {}

    public static UserSession getInstance() {
        if (instance == null) {
            instance = new UserSession();
        }
        return instance;
    }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getUrlAvatar() { return urlAvatar; }
    public void setUrlAvatar(String urlAvatar) { this.urlAvatar = urlAvatar; }
    public String getSessionToken() { return sessionToken; }
    public void setSessionToken(String sessionToken) { this.sessionToken = sessionToken; }

    public void clear() {
        this.userId = null;
        this.name = null;
        this.email = null;
        this.urlAvatar = null;
        this.sessionToken = null;
    }
}
