package com.example.social_network_application.Server.Rmi;

import com.example.social_network_application.Rmi.Api.MediaService;
import com.example.social_network_application.Rmi.Dto.MediaDownloadResponseDto;
import com.example.social_network_application.Rmi.Dto.MediaUploadResponseDto;
import com.example.social_network_application.Server.Service.AuthRateLimiter;
import com.example.social_network_application.Server.Service.MediaStorageService;
import com.example.social_network_application.Server.Service.MediaStorageService.MediaValidationException;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.rmi.RemoteException;
import java.rmi.server.RemoteServer;
import java.rmi.server.ServerNotActiveException;
import java.time.Clock;
import java.util.concurrent.Semaphore;

/**
 * Cài đặt RMI cho nghiệp vụ upload/download ảnh, kiểm tra sessionToken, rate limit,
 * magic bytes, giới hạn 5MB và chống path traversal.
 */
public class MediaServiceImpl implements MediaService {

    private final MediaStorageService storageService;
    private final SessionRegistry sessionRegistry;
    private final Semaphore concurrencyLimiter = new Semaphore(Constants.MAX_CONCURRENT_MEDIA_REQUESTS);
    private final AuthRateLimiter uploadLimiter = new AuthRateLimiter(
            Constants.MEDIA_UPLOAD_RATE_LIMIT_PER_MIN, 60_000L, 60_000L, Clock.systemUTC()
    );
    private final AuthRateLimiter downloadLimiter = new AuthRateLimiter(
            Constants.MEDIA_DOWNLOAD_RATE_LIMIT_PER_MIN, 60_000L, 60_000L, Clock.systemUTC()
    );

    public MediaServiceImpl(MediaStorageService storageService, SessionRegistry sessionRegistry) {
        this.storageService = storageService != null ? storageService : new MediaStorageService();
        this.sessionRegistry = sessionRegistry;
    }

    public Path getUploadDir() {
        return storageService.getUploadDir();
    }

    private static String resolveClientIp() {
        try {
            String host = RemoteServer.getClientHost();
            return host != null ? host : "unknown";
        } catch (ServerNotActiveException e) {
            return "local";
        }
    }

    private static boolean exceedsLimit(String value, int maxBytes) {
        return value != null && value.getBytes(StandardCharsets.UTF_8).length > maxBytes;
    }

    @Override
    public MediaUploadResponseDto upload(String sessionToken, String originalFileName, byte[] data)
            throws RemoteException {
        if (!concurrencyLimiter.tryAcquire()) {
            return new MediaUploadResponseDto(false, Protocol.MEDIA_RATE_LIMITED,
                    "Máy chủ đang bận xử lý ảnh, vui lòng thử lại.", "");
        }
        try {
            String clientIp = resolveClientIp();
            if (uploadLimiter.isBlocked(clientIp)) {
                return new MediaUploadResponseDto(false, Protocol.MEDIA_RATE_LIMITED,
                        "Bạn tải ảnh lên quá nhanh. Vui lòng thử lại sau ít phút.", "");
            }
            uploadLimiter.recordFailure(clientIp);

            if (exceedsLimit(sessionToken, Constants.MAX_AUTH_FIELD_BYTES)
                    || exceedsLimit(originalFileName, Constants.MAX_AUTH_FIELD_BYTES)) {
                return new MediaUploadResponseDto(false, Protocol.MEDIA_ERROR, "Tham số gửi lên vượt quá giới hạn.", "");
            }

            if (sessionRegistry.validate(sessionToken) == null) {
                return new MediaUploadResponseDto(false, Protocol.MEDIA_UNAUTHORIZED,
                        "Phiên đăng nhập không hợp lệ để tải ảnh lên.", "");
            }

            if (data == null || data.length == 0) {
                return new MediaUploadResponseDto(false, Protocol.MEDIA_INVALID_TYPE, "Tệp ảnh không hợp lệ.", "");
            }
            if (data.length > Constants.MAX_MEDIA_IMAGE_SIZE) {
                return new MediaUploadResponseDto(false, Protocol.MEDIA_TOO_LARGE,
                        "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.", "");
            }

            String mediaId = storageService.saveImage(originalFileName, data);
            return new MediaUploadResponseDto(true, Protocol.MEDIA_OK, "", mediaId);
        } catch (MediaValidationException e) {
            return new MediaUploadResponseDto(false, e.getCode(), e.getMessage(), "");
        } catch (Exception e) {
            System.err.println("[RMI MEDIA] Lỗi xử lý upload: " + e.getMessage());
            return new MediaUploadResponseDto(false, Protocol.MEDIA_ERROR, "Lỗi máy chủ khi xử lý ảnh.", "");
        } finally {
            concurrencyLimiter.release();
        }
    }

    @Override
    public MediaDownloadResponseDto download(String mediaId) throws RemoteException {
        if (!concurrencyLimiter.tryAcquire()) {
            return new MediaDownloadResponseDto(false, Protocol.MEDIA_RATE_LIMITED,
                    "Máy chủ đang bận xử lý ảnh, vui lòng thử lại.", null);
        }
        try {
            String clientIp = resolveClientIp();
            if (downloadLimiter.isBlocked(clientIp)) {
                return new MediaDownloadResponseDto(false, Protocol.MEDIA_RATE_LIMITED,
                        "Tạm giới hạn tải ảnh do quá nhiều yêu cầu. Vui lòng thử lại sau.", null);
            }
            downloadLimiter.recordFailure(clientIp);

            if (exceedsLimit(mediaId, Constants.MAX_AUTH_FIELD_BYTES)) {
                return new MediaDownloadResponseDto(false, Protocol.MEDIA_INVALID_NAME, "Tên tệp ảnh không hợp lệ.", null);
            }

            String trimmed = mediaId != null ? mediaId.trim() : "";
            byte[] data = storageService.loadImage(trimmed);
            if (data == null) {
                return new MediaDownloadResponseDto(false, Protocol.MEDIA_NOT_FOUND, "Không tìm thấy ảnh.", null);
            }
            return new MediaDownloadResponseDto(true, Protocol.MEDIA_OK, "", data);
        } catch (MediaValidationException e) {
            return new MediaDownloadResponseDto(false, e.getCode(), e.getMessage(), null);
        } catch (Exception e) {
            System.err.println("[RMI MEDIA] Lỗi xử lý download: " + e.getMessage());
            return new MediaDownloadResponseDto(false, Protocol.MEDIA_ERROR, "Lỗi máy chủ khi xử lý ảnh.", null);
        } finally {
            concurrencyLimiter.release();
        }
    }
}
