package com.example.social_network_application.Login.Network;

import com.example.social_network_application.Client.Config.ServerConfig;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * Client giao tiếp với Server để thực hiện các thao tác xác thực qua TCP socket ngắn.
 * Không truy cập DB, không gửi mail trực tiếp và không log mật khẩu.
 */
public class AuthClient {

    public static final String CONNECTION_ERROR_MESSAGE =
            "Không thể kết nối tới server! Hãy chắc chắn Server đang chạy.";

    public record UserInfo(String id, String username, String email, String avatarUrl) {}

    public record AuthResult(
            boolean ok,
            boolean connectionError,
            String code,
            String message,
            UserInfo user,
            String email,
            boolean exists) {}

    private final String explicitHost;
    private final Integer explicitPort;

    public AuthClient() {
        this.explicitHost = null;
        this.explicitPort = null;
    }

    public AuthClient(String host, int port) {
        this.explicitHost = host;
        this.explicitPort = port;
    }

    private String resolveHost() {
        return explicitHost != null ? explicitHost : ServerConfig.getHost();
    }

    private int resolvePort() {
        return explicitPort != null ? explicitPort : ServerConfig.getPort();
    }

    public AuthResult login(String loginInput, String password) {
        return execute(Constants.AUTH_READ_TIMEOUT_MS, (in, out) -> {
            out.writeUTF(Protocol.AUTH_PREFIX);
            out.writeUTF(Protocol.AUTH_LOGIN);
            out.writeUTF(safeStr(loginInput));
            out.writeUTF(safeStr(password));
            out.flush();

            boolean ok = in.readBoolean();
            String code = in.readUTF();
            String message = in.readUTF();
            UserInfo user = ok ? readUserInfo(in) : null;
            return new AuthResult(ok, false, code, message, user, user != null ? user.email() : "", false);
        });
    }

    public AuthResult checkUserExists(String username, String email) {
        return execute(Constants.AUTH_READ_TIMEOUT_MS, (in, out) -> {
            out.writeUTF(Protocol.AUTH_PREFIX);
            out.writeUTF(Protocol.AUTH_CHECK_EXISTS);
            out.writeUTF(safeStr(username));
            out.writeUTF(safeStr(email));
            out.flush();

            boolean ok = in.readBoolean();
            String code = in.readUTF();
            String message = in.readUTF();
            boolean exists = ok && in.readBoolean();
            return new AuthResult(ok, false, code, message, null, safeStr(email), exists);
        });
    }

    public AuthResult register(String username, String password, String email, String avatarUrl) {
        return execute(Constants.AUTH_READ_TIMEOUT_MS, (in, out) -> {
            out.writeUTF(Protocol.AUTH_PREFIX);
            out.writeUTF(Protocol.AUTH_REGISTER);
            out.writeUTF(safeStr(username));
            out.writeUTF(safeStr(password));
            out.writeUTF(safeStr(email));
            out.writeUTF(safeStr(avatarUrl));
            out.flush();

            boolean ok = in.readBoolean();
            String code = in.readUTF();
            String message = in.readUTF();
            UserInfo user = ok ? readUserInfo(in) : null;
            return new AuthResult(ok, false, code, message, user, user != null ? user.email() : safeStr(email), false);
        });
    }

    public AuthResult registerWithAvatar(String username, String password, String email, String avatarFileName, byte[] avatarBytes) {
        if (avatarBytes == null || avatarBytes.length == 0) {
            return register(username, password, email, "");
        }
        if (avatarBytes.length > Constants.MAX_MEDIA_IMAGE_SIZE) {
            return new AuthResult(false, false, Protocol.MEDIA_TOO_LARGE,
                    "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.", null, safeStr(email), false);
        }
        return execute(Constants.MEDIA_READ_TIMEOUT_MS, (in, out) -> {
            out.writeUTF(Protocol.AUTH_PREFIX);
            out.writeUTF(Protocol.AUTH_REGISTER_WITH_AVATAR);
            out.writeUTF(safeStr(username));
            out.writeUTF(safeStr(password));
            out.writeUTF(safeStr(email));
            out.writeUTF(safeStr(avatarFileName));
            out.writeLong(avatarBytes.length);
            out.write(avatarBytes);
            out.flush();

            boolean ok = in.readBoolean();
            String code = in.readUTF();
            String message = in.readUTF();
            UserInfo user = ok ? readUserInfo(in) : null;
            return new AuthResult(ok, false, code, message, user, user != null ? user.email() : safeStr(email), false);
        });
    }

    public AuthResult sendOtp(String loginInput) {
        return execute(Constants.AUTH_MAIL_READ_TIMEOUT_MS, (in, out) -> {
            out.writeUTF(Protocol.AUTH_PREFIX);
            out.writeUTF(Protocol.AUTH_SEND_OTP);
            out.writeUTF(safeStr(loginInput));
            out.flush();

            boolean ok = in.readBoolean();
            String code = in.readUTF();
            String message = in.readUTF();
            String email = ok ? in.readUTF() : "";
            return new AuthResult(ok, false, code, message, null, email, false);
        });
    }

    public AuthResult verifyOtp(String email, String otp) {
        return execute(Constants.AUTH_READ_TIMEOUT_MS, (in, out) -> {
            out.writeUTF(Protocol.AUTH_PREFIX);
            out.writeUTF(Protocol.AUTH_VERIFY_OTP);
            out.writeUTF(safeStr(email));
            out.writeUTF(safeStr(otp));
            out.flush();

            boolean ok = in.readBoolean();
            String code = in.readUTF();
            String message = in.readUTF();
            return new AuthResult(ok, false, code, message, null, safeStr(email), false);
        });
    }

    public AuthResult resetPassword(String email, String newPassword) {
        return execute(Constants.AUTH_READ_TIMEOUT_MS, (in, out) -> {
            out.writeUTF(Protocol.AUTH_PREFIX);
            out.writeUTF(Protocol.AUTH_RESET_PASSWORD);
            out.writeUTF(safeStr(email));
            out.writeUTF(safeStr(newPassword));
            out.flush();

            boolean ok = in.readBoolean();
            String code = in.readUTF();
            String message = in.readUTF();
            return new AuthResult(ok, false, code, message, null, safeStr(email), false);
        });
    }

    @FunctionalInterface
    private interface SocketExchange {
        AuthResult run(DataInputStream in, DataOutputStream out) throws IOException;
    }

    private AuthResult execute(int readTimeoutMs, SocketExchange exchange) {
        String host = resolveHost();
        int port = resolvePort();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), Constants.AUTH_CONNECT_TIMEOUT_MS);
            socket.setSoTimeout(readTimeoutMs);
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            DataInputStream in = new DataInputStream(socket.getInputStream());
            return exchange.run(in, out);
        } catch (IOException e) {
            System.err.println("[AUTH CLIENT] Không thể kết nối tới server " + host + ":" + port + " (" + e.getMessage() + ")");
            return new AuthResult(false, true, Protocol.AUTH_SERVER_ERROR, CONNECTION_ERROR_MESSAGE, null, "", false);
        }
    }

    private static UserInfo readUserInfo(DataInputStream in) throws IOException {
        String id = in.readUTF();
        String username = in.readUTF();
        String email = in.readUTF();
        String avatarUrl = in.readUTF();
        return new UserInfo(id, username, email, avatarUrl);
    }

    private static String safeStr(String value) {
        return value != null ? value : "";
    }
}
