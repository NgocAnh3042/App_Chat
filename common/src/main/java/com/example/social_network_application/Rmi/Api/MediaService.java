package com.example.social_network_application.Rmi.Api;

import com.example.social_network_application.Rmi.Dto.MediaDownloadResponseDto;
import com.example.social_network_application.Rmi.Dto.MediaUploadResponseDto;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface MediaService extends Remote {

    MediaUploadResponseDto upload(String sessionToken, String originalFileName, byte[] data) throws RemoteException;

    MediaDownloadResponseDto download(String mediaId) throws RemoteException;
}
