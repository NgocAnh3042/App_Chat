package com.example.social_network_application.Server.Controller;

import com.example.social_network_application.Server.Repository.AuthRepository;
import com.example.social_network_application.Server.Service.AuthRateLimiter;
import com.example.social_network_application.Server.Service.MediaStorageService;
import com.example.social_network_application.Server.Service.MediaStorageService.MediaValidationException;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.sql.SQLException;
import java.time.Clock;
import java.util.concurrent.Semaphore;

/**
 * Xử lý upload và download ảnh qua TCP socket ngắn với tiền tố Protocol.MEDIA_PREFIX.
 * Bảo vệ bộ nhớ bằng cách kiểm tra size trước khi cấp phát và giới hạn đồng thời / theo IP.
 */
public class MediaController {

    private final MediaStorageService storageService;
    private final AuthRepository authRepository;
    private final Semaphore concurrencyLimiter = new Semaphore(Constants.MAX_CONCURRENT_MEDIA_REQUESTS);
    private final AuthRateLimiter uploadLimiter = new AuthRateLimiter(
            Constants.MEDIA_UPLOAD_RATE_LIMIT_PER_MIN, 60_000L, 60_000L, Clock.systemUTC()
    );
    private final AuthRateLimiter downloadLimiter = new AuthRateLimiter(
            Constants.MEDIA_DOWNLOAD_RATE_LIMIT_PER_MIN, 60_000L, 60_000L, Clock.systemUTC()
    );

    public MediaController(MediaStorageService storageService, AuthRepository authRepository) {
        this.storageService = storageService;
        this.authRepository = authRepository;
    }

    public void handleMediaRequest(DataInputStream input, DataOutputStream output, String clientIp) {
        if (!concurrencyLimiter.tryAcquire()) {
            try {
                writeStatus(output, false, Protocol.MEDIA_RATE_LIMITED,
                        "Máy chủ đang bận xử lý ảnh, vui lòng thử lại.");
            } catch (IOException ignored) {
            }
            return;
        }
        try {
            String command = AuthController.readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES);
            switch (command) {
                case Protocol.MEDIA_UPLOAD -> handleUpload(input, output, clientIp);
                case Protocol.MEDIA_DOWNLOAD -> handleDownload(input, output, clientIp);
                default -> writeStatus(output, false, Protocol.MEDIA_ERROR, "Lệnh media không hợp lệ.");
            }
        } catch (MediaValidationException e) {
            try {
                writeStatus(output, false, e.getCode(), e.getMessage());
            } catch (IOException ignored) {
            }
        } catch (IOException e) {
            System.err.println("[MEDIA] Kết nối media không hợp lệ hoặc bị ngắt: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("[MEDIA] Lỗi xử lý media: " + e.getMessage());
            try {
                writeStatus(output, false, Protocol.MEDIA_ERROR, "Lỗi máy chủ khi xử lý ảnh.");
            } catch (IOException ignored) {
            }
        } finally {
            concurrencyLimiter.release();
        }
    }

    private void handleUpload(DataInputStream input, DataOutputStream output, String clientIp)
            throws IOException, SQLException {
        if (uploadLimiter.isBlocked(clientIp)) {
            writeStatus(output, false, Protocol.MEDIA_RATE_LIMITED,
                    "Bạn tải ảnh lên quá nhanh. Vui lòng thử lại sau ít phút.");
            return;
        }
        uploadLimiter.recordFailure(clientIp);

        String userId = AuthController.readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES).trim();
        String originalFileName = AuthController.readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES);
        long size = input.readLong();

        if (size <= 0) {
            writeStatus(output, false, Protocol.MEDIA_INVALID_TYPE, "Tệp ảnh không hợp lệ.");
            return;
        }
        if (size > Constants.MAX_MEDIA_IMAGE_SIZE) {
            writeStatus(output, false, Protocol.MEDIA_TOO_LARGE, "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.");
            return;
        }

        byte[] data = new byte[(int) size];
        input.readFully(data);

        if (userId.isEmpty() || !authRepository.existsById(userId)) {
            writeStatus(output, false, Protocol.MEDIA_UNAUTHORIZED, "Tài khoản không hợp lệ để tải ảnh lên.");
            return;
        }

        String mediaId = storageService.saveImage(originalFileName, data);
        output.writeBoolean(true);
        output.writeUTF(Protocol.MEDIA_OK);
        output.writeUTF("");
        output.writeUTF(mediaId);
        output.flush();
    }

    private void handleDownload(DataInputStream input, DataOutputStream output, String clientIp) throws IOException {
        if (downloadLimiter.isBlocked(clientIp)) {
            writeStatus(output, false, Protocol.MEDIA_RATE_LIMITED,
                    "Tạm giới hạn tải ảnh do quá nhiều yêu cầu. Vui lòng thử lại sau.");
            return;
        }
        downloadLimiter.recordFailure(clientIp);

        String mediaId = AuthController.readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES).trim();
        byte[] data = storageService.loadImage(mediaId);
        if (data == null) {
            writeStatus(output, false, Protocol.MEDIA_NOT_FOUND, "Không tìm thấy ảnh.");
            return;
        }

        output.writeBoolean(true);
        output.writeUTF(Protocol.MEDIA_OK);
        output.writeUTF("");
        output.writeLong(data.length);
        output.write(data);
        output.flush();
    }

    private static void writeStatus(DataOutputStream output, boolean ok, String code, String message) throws IOException {
        output.writeBoolean(ok);
        output.writeUTF(code != null ? code : "");
        output.writeUTF(message != null ? message : "");
        output.flush();
    }
}
