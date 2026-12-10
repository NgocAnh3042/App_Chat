package com.example.social_network_application.Rmi.Api;

import com.example.social_network_application.Rmi.Dto.FriendEntryDto;
import com.example.social_network_application.Rmi.Dto.HistoryMessageDto;
import com.example.social_network_application.Rmi.Dto.PostDto;
import com.example.social_network_application.Rmi.Dto.UserSummaryDto;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

public interface ChatService extends Remote {

    boolean registerSession(String sessionToken, ClientCallback callback) throws RemoteException;

    void disconnect(String sessionToken) throws RemoteException;

    void ping(String sessionToken) throws RemoteException;

    void sendPrivateText(String sessionToken, String receiverId, String content) throws RemoteException;

    void sendPrivateFile(String sessionToken, String receiverId, String fileName, byte[] data) throws RemoteException;

    void sendPrivateImage(String sessionToken, String receiverId, String imageName, byte[] data) throws RemoteException;

    void sendPrivateVoice(String sessionToken, String receiverId, String voiceName, byte[] data) throws RemoteException;

    List<HistoryMessageDto> getMessages(String sessionToken, String partnerId) throws RemoteException;

    void sendPublicText(String sessionToken, String content) throws RemoteException;

    void sendPublicFile(String sessionToken, String fileName, byte[] data) throws RemoteException;

    void sendPublicImage(String sessionToken, String imageName, byte[] data) throws RemoteException;

    void sendPublicVoice(String sessionToken, String voiceName, byte[] data) throws RemoteException;

    void sendPublicEmoji(String sessionToken, String emoji) throws RemoteException;

    List<FriendEntryDto> getFriends(String sessionToken) throws RemoteException;

    List<UserSummaryDto> getFriendRequests(String sessionToken) throws RemoteException;

    List<UserSummaryDto> searchUsers(String sessionToken, String query) throws RemoteException;

    List<UserSummaryDto> getSuggestedFriends(String sessionToken) throws RemoteException;

    List<UserSummaryDto> getOnlineClients(String sessionToken) throws RemoteException;

    void addFriend(String sessionToken, String targetId) throws RemoteException;

    void acceptFriend(String sessionToken, String requesterId) throws RemoteException;

    void rejectFriend(String sessionToken, String requesterId) throws RemoteException;

    void removeFriend(String sessionToken, String friendId) throws RemoteException;

    List<PostDto> getAllPosts(String sessionToken) throws RemoteException;

    List<PostDto> getUserPosts(String sessionToken) throws RemoteException;

    void addPost(String sessionToken, String content, String picture) throws RemoteException;

    void addComment(String sessionToken, String postId, String content) throws RemoteException;

    void editPost(String sessionToken, String postId, String newContent, String newImageUrl) throws RemoteException;

    void deletePost(String sessionToken, String postId) throws RemoteException;
}
