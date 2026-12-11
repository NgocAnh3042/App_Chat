package com.example.social_network_application.Rmi.Api;

import com.example.social_network_application.Rmi.Dto.CommentDto;
import com.example.social_network_application.Rmi.Dto.FriendEntryDto;
import com.example.social_network_application.Rmi.Dto.NotificationDto;
import com.example.social_network_application.Rmi.Dto.UserSummaryDto;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

public interface ClientCallback extends Remote {

    void ping() throws RemoteException;

    void onPostEdited(String postId, String newContent, String newImageUrl) throws RemoteException;

    void onPostDeleted(String postId) throws RemoteException;

    void onNewComment(CommentDto comment) throws RemoteException;

    void onCommentEdited(String postId, String commentId, String newContent) throws RemoteException;

    void onCommentDeleted(String postId, String commentId) throws RemoteException;

    void onCommentHiddenChanged(String postId, String commentId, boolean hidden) throws RemoteException;

    void onNewNotification(NotificationDto notification) throws RemoteException;

    void onFriendList(List<FriendEntryDto> friends) throws RemoteException;

    void onFriendStatus(String friendId, boolean isOnline) throws RemoteException;

    void onFriendAccepted(String friendId, String friendName) throws RemoteException;

    void onFriendRemoved(String friendId, String friendName) throws RemoteException;

    void onSuggestedFriends(List<UserSummaryDto> users) throws RemoteException;

    void onNewFriendRequest(String requesterId, String requesterName, String requesterAvatar) throws RemoteException;

    void onFriendRequests(List<UserSummaryDto> requests) throws RemoteException;

    void onPrivateText(String senderId, String senderName, String msg) throws RemoteException;

    void onPrivateImage(String senderId, String senderName, String imageName, byte[] imageData) throws RemoteException;

    void onPublicImage(String senderName, String imageName, byte[] imageData) throws RemoteException;

    void onPrivateFile(String senderId, String senderName, String fileName, byte[] fileData) throws RemoteException;

    void onPublicFile(String senderName, String fileName, byte[] fileData) throws RemoteException;

    void onPrivateVoice(String senderId, String senderName, String voiceName, byte[] voiceData) throws RemoteException;

    void onPublicVoice(String senderName, String voiceName, byte[] voiceData) throws RemoteException;

    void onPublicText(String senderId, String content) throws RemoteException;

    void onPublicEmoji(String senderName, String emoji) throws RemoteException;

    void onServerError(String errMsg) throws RemoteException;
}
