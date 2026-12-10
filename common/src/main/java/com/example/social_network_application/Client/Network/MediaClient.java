package com.example.social_network_application.Client.Network;

import com.example.social_network_application.Client.Config.ServerConfig;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;

/**
 * Client tải lên và tải xuống ảnh từ Server qua TCP socket ngắn (Protocol.MEDIA_PREFIX).
 */
public class MediaClient {

    public static final String CONNECTION_ERROR_MESSAGE =
            "Không thể kết nối tới server! Hãy chắc chắn Server đang chạy.";

    public record UploadResult(boolean ok, boolean connectionError, String code, String message, String mediaId) {}

    public record DownloadResult(boolean ok, boolean connectionError, String code, String message, byte[] data) {}

    private final String explicitHost;
    private final Integer explicitPort;

    public MediaClient() {
        this.explicitHost = null;
        this.explicitPort = null;
    }

    public MediaClient(String host, int port) {
        this.explicitHost = host;
        this.explicitPort = port;
    }

    private String resolveHost() {
        return explicitHost != null ? explicitHost : ServerConfig.getHost();
    }

    private int resolvePort() {
        return explicitPort != null ? explicitPort : ServerConfig.getPort();
    }

    public UploadResult uploadImage(String userId, File file) {
        if (file == null || !file.isFile()) {
            return new UploadResult(false, false, Protocol.MEDIA_INVALID_TYPE, "Không tìm thấy tệp ảnh hợp lệ.", "");
        }
        if (file.length() > Constants.MAX_MEDIA_IMAGE_SIZE) {
            return new UploadResult(false, false, Protocol.MEDIA_TOO_LARGE,
                    "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.", "");
        }
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            return uploadImageBytes(userId, file.getName(), bytes);
        } catch (IOException e) {
            return new UploadResult(false, false, Protocol.MEDIA_ERROR, "Không thể đọc tệp ảnh.", "");
        }
    }

    public UploadResult uploadImageBytes(String userId, String fileName, byte[] data) {
        if (data == null || data.length == 0) {
            return new UploadResult(false, false, Protocol.MEDIA_INVALID_TYPE, "Tệp ảnh không hợp lệ.", "");
        }
        if (data.length > Constants.MAX_MEDIA_IMAGE_SIZE) {
            return new UploadResult(false, false, Protocol.MEDIA_TOO_LARGE,
                    "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.", "");
        }
        String host = resolveHost();
        int port = resolvePort();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), Constants.MEDIA_CONNECT_TIMEOUT_MS);
            socket.setSoTimeout(Constants.MEDIA_READ_TIMEOUT_MS);
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            DataInputStream in = new DataInputStream(socket.getInputStream());

            out.writeUTF(Protocol.MEDIA_PREFIX);
            out.writeUTF(Protocol.MEDIA_UPLOAD);
            out.writeUTF(safeStr(userId));
            out.writeUTF(safeStr(fileName));
            out.writeLong(data.length);
            out.write(data);
            out.flush();

            boolean ok = in.readBoolean();
            String code = in.readUTF();
            String message = in.readUTF();
            String mediaId = ok ? in.readUTF() : "";
            return new UploadResult(ok, false, code, message, mediaId);
        } catch (IOException e) {
            System.err.println("[MEDIA CLIENT] Lỗi upload ảnh tới " + host + ":" + port + " (" + e.getMessage() + ")");
            return new UploadResult(false, true, Protocol.MEDIA_ERROR, CONNECTION_ERROR_MESSAGE, "");
        }
    }

    public DownloadResult downloadImage(String mediaId) {
        if (mediaId == null || mediaId.trim().isEmpty()) {
            return new DownloadResult(false, false, Protocol.MEDIA_INVALID_NAME, "Tên tệp ảnh không hợp lệ.", null);
        }
        String host = resolveHost();
        int port = resolvePort();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), Constants.MEDIA_CONNECT_TIMEOUT_MS);
            socket.setSoTimeout(Constants.MEDIA_READ_TIMEOUT_MS);
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            DataInputStream in = new DataInputStream(socket.getInputStream());

            out.writeUTF(Protocol.MEDIA_PREFIX);
            out.writeUTF(Protocol.MEDIA_DOWNLOAD);
            out.writeUTF(mediaId.trim());
            out.flush();

            boolean ok = in.readBoolean();
            String code = in.readUTF();
            String message = in.readUTF();
            if (!ok) {
                return new DownloadResult(false, false, code, message, null);
            }
            long size = in.readLong();
            if (size <= 0 || size > Constants.MAX_MEDIA_IMAGE_SIZE) {
                return new DownloadResult(false, false, Protocol.MEDIA_TOO_LARGE, "Kích thước ảnh trả về không hợp lệ.", null);
            }
            byte[] data = new byte[(int) size];
            in.readFully(data);
            return new DownloadResult(true, false, code, message, data);
        } catch (IOException e) {
            System.err.println("[MEDIA CLIENT] Lỗi download ảnh từ " + host + ":" + port + " (" + e.getMessage() + ")");
            return new DownloadResult(false, true, Protocol.MEDIA_ERROR, CONNECTION_ERROR_MESSAGE, null);
        }
    }

    private static String safeStr(String value) {
        return value != null ? value : "";
    }
}
