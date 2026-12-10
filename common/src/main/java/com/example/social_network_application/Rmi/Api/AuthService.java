package com.example.social_network_application.Rmi.Api;

import com.example.social_network_application.Rmi.Dto.AuthResponseDto;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface AuthService extends Remote {

    AuthResponseDto login(String loginInput, String password) throws RemoteException;

    AuthResponseDto checkExists(String username, String email) throws RemoteException;

    AuthResponseDto register(String username, String password, String email, String avatarUrl) throws RemoteException;

    AuthResponseDto registerWithAvatar(
            String username,
            String password,
            String email,
            String avatarFileName,
            byte[] avatarBytes) throws RemoteException;

    AuthResponseDto sendOtp(String loginInput) throws RemoteException;

    AuthResponseDto verifyOtp(String email, String otp) throws RemoteException;

    AuthResponseDto resetPassword(String email, String newPassword) throws RemoteException;
}
