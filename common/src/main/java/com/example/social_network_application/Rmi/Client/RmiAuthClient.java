package com.example.social_network_application.Rmi.Client;

import com.example.social_network_application.Client.Config.ServerConfig;
import com.example.social_network_application.Rmi.Api.AuthService;
import com.example.social_network_application.Rmi.Dto.AuthResponseDto;
import com.example.social_network_application.Rmi.Dto.UserInfoDto;
import com.example.social_network_application.Rmi.Security.TimeoutRMIClientSocketFactory;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;

import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * Client gọi AuthService qua Java RMI tới cổng RMI Registry.
 */
public class RmiAuthClient {

    public static final String CONNECTION_ERROR_MESSAGE =
            "Không thể kết nối tới server! Hãy chắc chắn Server đang chạy.";

    public record UserInfo(String id, String username, String email, String avatarUrl) {}

    public record AuthResult(
            boolean ok,
            boolean connectionError,
            String code,
            String message,
            UserInfo user,
            String sessionToken,
            String email,
            boolean exists) {}

    private final String explicitHost;
    private final Integer explicitPort;

    public RmiAuthClient() {
        this.explicitHost = null;
        this.explicitPort = null;
    }

    public RmiAuthClient(String host, int rmiPort) {
        this.explicitHost = host;
        this.explicitPort = rmiPort;
    }

    private String resolveHost() {
        return explicitHost != null ? explicitHost : ServerConfig.getHost();
    }

    private int resolvePort() {
        return explicitPort != null ? explicitPort : ServerConfig.getRmiPort();
    }

    public AuthResult login(String loginInput, String password) {
        return callRemote(svc -> svc.login(safeStr(loginInput), safeStr(password)));
    }

    public AuthResult checkUserExists(String username, String email) {
        return callRemote(svc -> svc.checkExists(safeStr(username), safeStr(email)));
    }

    public AuthResult register(String username, String password, String email, String avatarUrl) {
        return callRemote(svc -> svc.register(safeStr(username), safeStr(password), safeStr(email), safeStr(avatarUrl)));
    }

    public AuthResult registerWithAvatar(String username, String password, String email, String avatarFileName, byte[] avatarBytes) {
        if (avatarBytes == null || avatarBytes.length == 0) {
            return register(username, password, email, "");
        }
        if (avatarBytes.length > Constants.MAX_MEDIA_IMAGE_SIZE) {
            return new AuthResult(false, false, Protocol.MEDIA_TOO_LARGE,
                    "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.", null, "", safeStr(email), false);
        }
        return callRemote(svc -> svc.registerWithAvatar(
                safeStr(username), safeStr(password), safeStr(email), safeStr(avatarFileName), avatarBytes
        ));
    }

    public AuthResult sendOtp(String loginInput) {
        return callRemote(svc -> svc.sendOtp(safeStr(loginInput)));
    }

    public AuthResult verifyOtp(String email, String otp) {
        return callRemote(svc -> svc.verifyOtp(safeStr(email), safeStr(otp)));
    }

    public AuthResult resetPassword(String email, String newPassword) {
        return callRemote(svc -> svc.resetPassword(safeStr(email), safeStr(newPassword)));
    }

    @FunctionalInterface
    private interface RemoteCall {
        AuthResponseDto run(AuthService service) throws RemoteException;
    }

    private AuthResult callRemote(RemoteCall call) {
        String host = resolveHost();
        int port = resolvePort();
        try {
            TimeoutRMIClientSocketFactory csf = new TimeoutRMIClientSocketFactory(
                    Constants.RMI_CONNECT_TIMEOUT_MS, Constants.RMI_AUTH_MAIL_TIMEOUT_MS
            );
            Registry registry = LocateRegistry.getRegistry(host, port, csf);
            AuthService service = (AuthService) registry.lookup(Constants.RMI_AUTH_SERVICE);
            AuthResponseDto dto = call.run(service);
            UserInfoDto u = dto.user();
            UserInfo info = u != null ? new UserInfo(u.id(), u.username(), u.email(), u.avatarUrl()) : null;
            return new AuthResult(
                    dto.ok(),
                    false,
                    dto.code(),
                    dto.message(),
                    info,
                    dto.sessionToken() != null ? dto.sessionToken() : "",
                    dto.email() != null ? dto.email() : "",
                    dto.exists()
            );
        } catch (Exception e) {
            System.err.println("[RMI AUTH CLIENT] Không thể kết nối tới RMI server " + host + ":" + port + " (" + e.getMessage() + ")");
            return new AuthResult(false, true, Protocol.AUTH_SERVER_ERROR, CONNECTION_ERROR_MESSAGE, null, "", "", false);
        }
    }

    private static String safeStr(String value) {
        return value != null ? value : "";
    }
}
