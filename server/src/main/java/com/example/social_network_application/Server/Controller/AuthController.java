package com.example.social_network_application.Server.Controller;

import com.example.social_network_application.Login.Ma_Hoa.SHA256Example;
import com.example.social_network_application.Login.Service.PasswordValidator;
import com.example.social_network_application.Server.Repository.AuthRepository;
import com.example.social_network_application.Server.Repository.AuthRepository.UserRecord;
import com.example.social_network_application.Server.Service.AuthRateLimiter;
import com.example.social_network_application.Server.Service.MailService;
import com.example.social_network_application.Server.Service.MediaStorageService;
import com.example.social_network_application.Server.Service.MediaStorageService.MediaValidationException;
import com.example.social_network_application.Server.Service.OtpService;
import com.example.social_network_application.Server.Service.OtpService.VerifyStatus;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;

/**
 * Xử lý các yêu cầu xác thực qua TCP socket ở phía Server.
 * Không log mật khẩu rõ hay mã OTP ra console.
 */
public class AuthController {

    private final AuthRepository authRepository;
    private final OtpService otpService;
    private final MailService mailService;
    private final AuthRateLimiter rateLimiter;
    private final MediaStorageService mediaStorageService;

    public AuthController(
            AuthRepository authRepository,
            OtpService otpService,
            MailService mailService,
            AuthRateLimiter rateLimiter) {
        this(authRepository, otpService, mailService, rateLimiter, new MediaStorageService());
    }

    public AuthController(
            AuthRepository authRepository,
            OtpService otpService,
            MailService mailService,
            AuthRateLimiter rateLimiter,
            MediaStorageService mediaStorageService) {
        this.authRepository = authRepository;
        this.otpService = otpService;
        this.mailService = mailService;
        this.rateLimiter = rateLimiter;
        this.mediaStorageService = mediaStorageService != null ? mediaStorageService : new MediaStorageService();
    }

    public static String readBoundedUTF(DataInputStream in, int maxBytes) throws IOException {
        int utfLen = in.readUnsignedShort();
        if (utfLen > maxBytes) {
            throw new IOException("Chuỗi gửi lên vượt quá giới hạn cho phép (" + utfLen + " > " + maxBytes + ")");
        }
        byte[] buf = new byte[2 + utfLen];
        buf[0] = (byte) ((utfLen >>> 8) & 0xFF);
        buf[1] = (byte) (utfLen & 0xFF);
        in.readFully(buf, 2, utfLen);
        return new DataInputStream(new ByteArrayInputStream(buf)).readUTF();
    }

    public void handleAuthRequest(DataInputStream input, DataOutputStream output, String clientIp) {
        try {
            String command = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES);
            switch (command) {
                case Protocol.AUTH_LOGIN -> handleLogin(input, output, clientIp);
                case Protocol.AUTH_CHECK_EXISTS -> handleCheckExists(input, output);
                case Protocol.AUTH_REGISTER -> handleRegister(input, output);
                case Protocol.AUTH_REGISTER_WITH_AVATAR -> handleRegisterWithAvatar(input, output, clientIp);
                case Protocol.AUTH_SEND_OTP -> handleSendOtp(input, output);
                case Protocol.AUTH_VERIFY_OTP -> handleVerifyOtp(input, output, clientIp);
                case Protocol.AUTH_RESET_PASSWORD -> handleResetPassword(input, output);
                default -> writeStatus(output, false, Protocol.AUTH_INVALID_INPUT, "Lệnh xác thực không hợp lệ.");
            }
        } catch (IOException e) {
            System.err.println("[AUTH] Gói tin xác thực không hợp lệ hoặc kết nối bị ngắt: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("[AUTH] Lỗi xử lý xác thực: " + e.getMessage());
            try {
                writeStatus(output, false, Protocol.AUTH_SERVER_ERROR, "Lỗi máy chủ khi xử lý xác thực.");
            } catch (IOException ignored) {
            }
        }
    }

    private void handleLogin(DataInputStream input, DataOutputStream output, String clientIp)
            throws IOException, NoSuchAlgorithmException, SQLException {
        if (rateLimiter.isBlocked(clientIp)) {
            writeStatus(output, false, Protocol.AUTH_RATE_LIMITED,
                    "Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau 1 phút.");
            return;
        }
        String loginInput = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES).trim();
        String password = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES);
        if (loginInput.isEmpty() || password.isEmpty()) {
            writeStatus(output, false, Protocol.AUTH_INVALID_INPUT, "Dữ liệu nhập vào không được để trống.");
            return;
        }

        String hashedPass = SHA256Example.toSHA256(password);
        UserRecord user = authRepository.verifyLogin(loginInput, hashedPass);
        if (user == null) {
            rateLimiter.recordFailure(clientIp);
            writeStatus(output, false, Protocol.AUTH_INVALID_CREDENTIALS, "Tên đăng nhập hoặc mật khẩu không đúng.");
            return;
        }

        rateLimiter.recordSuccess(clientIp);
        writeUserSuccess(output, user);
    }

    private void handleCheckExists(DataInputStream input, DataOutputStream output)
            throws IOException, SQLException {
        String username = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES).trim();
        String email = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES).trim();
        if (username.isEmpty() || email.isEmpty()) {
            writeStatus(output, false, Protocol.AUTH_INVALID_INPUT, "Dữ liệu nhập vào không được để trống.");
            return;
        }
        boolean exists = authRepository.existsByUsernameOrEmail(username, email);
        output.writeBoolean(true);
        output.writeUTF(exists ? Protocol.AUTH_USER_EXISTS : Protocol.AUTH_OK);
        output.writeUTF(exists ? "Tên đăng nhập hoặc email đã được sử dụng!" : "");
        output.writeBoolean(exists);
        output.flush();
    }

    private void handleRegister(DataInputStream input, DataOutputStream output)
            throws IOException, NoSuchAlgorithmException, SQLException {
        String username = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES).trim();
        String password = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES);
        String email = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES).trim();
        String avatarUrl = readBoundedUTF(input, Constants.MAX_AUTH_AVATAR_BYTES);

        if (username.isEmpty() || email.isEmpty() || password.isEmpty()) {
            writeStatus(output, false, Protocol.AUTH_INVALID_INPUT, "Dữ liệu nhập vào không được để trống.");
            return;
        }
        String validationError = PasswordValidator.validate(password);
        if (validationError != null) {
            writeStatus(output, false, Protocol.AUTH_INVALID_INPUT, validationError);
            return;
        }
        if (authRepository.existsByUsernameOrEmail(username, email)) {
            writeStatus(output, false, Protocol.AUTH_USER_EXISTS, "Tên đăng nhập hoặc email đã được sử dụng!");
            return;
        }

        String hashedPass = SHA256Example.toSHA256(password);
        boolean inserted = authRepository.insertUser(username, hashedPass, email, avatarUrl);
        if (!inserted) {
            writeStatus(output, false, Protocol.AUTH_USER_EXISTS,
                    "Đăng ký thất bại! Tên đăng nhập hoặc email có thể đã tồn tại.");
            return;
        }

        UserRecord created = authRepository.findUserByUsernameOrEmail(username);
        if (created == null) {
            created = new UserRecord("", username, email, avatarUrl != null ? avatarUrl : "");
        }
        writeUserSuccess(output, created);
    }

    private void handleRegisterWithAvatar(DataInputStream input, DataOutputStream output, String clientIp)
            throws IOException, NoSuchAlgorithmException, SQLException {
        if (rateLimiter.isBlocked(clientIp)) {
            writeStatus(output, false, Protocol.AUTH_RATE_LIMITED,
                    "Bạn đã thao tác sai quá nhiều lần. Vui lòng thử lại sau 1 phút.");
            return;
        }
        String username = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES).trim();
        String password = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES);
        String email = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES).trim();
        String avatarFileName = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES);
        long avatarSize = input.readLong();

        if (avatarSize < 0) {
            writeStatus(output, false, Protocol.MEDIA_INVALID_TYPE, "Tệp ảnh không hợp lệ.");
            return;
        }
        if (avatarSize > Constants.MAX_MEDIA_IMAGE_SIZE) {
            writeStatus(output, false, Protocol.MEDIA_TOO_LARGE, "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.");
            return;
        }

        byte[] avatarBytes = null;
        if (avatarSize > 0) {
            avatarBytes = new byte[(int) avatarSize];
            input.readFully(avatarBytes);
        }

        if (username.isEmpty() || email.isEmpty() || password.isEmpty()) {
            writeStatus(output, false, Protocol.AUTH_INVALID_INPUT, "Dữ liệu nhập vào không được để trống.");
            return;
        }
        String validationError = PasswordValidator.validate(password);
        if (validationError != null) {
            writeStatus(output, false, Protocol.AUTH_INVALID_INPUT, validationError);
            return;
        }
        if (authRepository.existsByUsernameOrEmail(username, email)) {
            writeStatus(output, false, Protocol.AUTH_USER_EXISTS, "Tên đăng nhập hoặc email đã được sử dụng!");
            return;
        }

        String savedMediaId = "";
        if (avatarBytes != null) {
            try {
                savedMediaId = mediaStorageService.saveImage(avatarFileName, avatarBytes);
            } catch (MediaValidationException e) {
                writeStatus(output, false, e.getCode(), e.getMessage());
                return;
            }
        }

        String hashedPass = SHA256Example.toSHA256(password);
        boolean inserted;
        try {
            inserted = authRepository.insertUser(username, hashedPass, email, savedMediaId);
        } catch (SQLException e) {
            mediaStorageService.deleteQuietly(savedMediaId);
            throw e;
        }
        if (!inserted) {
            mediaStorageService.deleteQuietly(savedMediaId);
            writeStatus(output, false, Protocol.AUTH_USER_EXISTS,
                    "Đăng ký thất bại! Tên đăng nhập hoặc email có thể đã tồn tại.");
            return;
        }

        UserRecord created = authRepository.findUserByUsernameOrEmail(username);
        if (created == null) {
            created = new UserRecord("", username, email, savedMediaId);
        }
        writeUserSuccess(output, created);
    }

    private void handleSendOtp(DataInputStream input, DataOutputStream output)
            throws IOException, SQLException {
        String loginInput = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES).trim();
        if (loginInput.isEmpty()) {
            writeStatus(output, false, Protocol.AUTH_USER_NOT_FOUND, "Không tìm thấy tài khoản!");
            return;
        }
        String email = authRepository.findEmailByUsernameOrEmail(loginInput);
        if (email == null || email.trim().isEmpty()) {
            writeStatus(output, false, Protocol.AUTH_USER_NOT_FOUND, "Không tìm thấy tài khoản!");
            return;
        }

        String otpCode = otpService.generateAndStoreOtp(email);
        try {
            mailService.sendOtpEmail(email, otpCode);
        } catch (Exception e) {
            otpService.removeOtp(email);
            System.err.println("[AUTH] Lỗi gửi email OTP: " + e.getMessage());
            writeStatus(output, false, Protocol.AUTH_MAIL_ERROR,
                    "Không thể gửi email đặt lại mật khẩu: " + (e.getMessage() != null ? e.getMessage() : ""));
            return;
        }

        output.writeBoolean(true);
        output.writeUTF(Protocol.AUTH_OK);
        output.writeUTF("");
        output.writeUTF(email);
        output.flush();
    }

    private void handleVerifyOtp(DataInputStream input, DataOutputStream output, String clientIp)
            throws IOException {
        if (rateLimiter.isBlocked(clientIp)) {
            writeStatus(output, false, Protocol.AUTH_RATE_LIMITED,
                    "Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau 1 phút.");
            return;
        }
        String email = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES).trim();
        String enteredOtp = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES).trim();

        VerifyStatus status = otpService.verifyOtp(email, enteredOtp);
        switch (status) {
            case OK -> {
                rateLimiter.recordSuccess(clientIp);
                writeStatus(output, true, Protocol.AUTH_OK, "");
            }
            case EXPIRED -> writeStatus(output, false, Protocol.AUTH_OTP_EXPIRED,
                    "Mã OTP đã hết hạn. Vui lòng thử lại.");
            case INVALID -> {
                rateLimiter.recordFailure(clientIp);
                writeStatus(output, false, Protocol.AUTH_INVALID_OTP, "Mã OTP không đúng.");
            }
        }
    }

    private void handleResetPassword(DataInputStream input, DataOutputStream output)
            throws IOException, NoSuchAlgorithmException, SQLException {
        String email = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES).trim();
        String newPassword = readBoundedUTF(input, Constants.MAX_AUTH_FIELD_BYTES);

        VerifyStatus resetStatus = otpService.checkResetAuthorized(email);
        if (resetStatus == VerifyStatus.EXPIRED) {
            writeStatus(output, false, Protocol.AUTH_OTP_EXPIRED, "Mã OTP đã hết hạn. Vui lòng thử lại.");
            return;
        }
        if (resetStatus != VerifyStatus.OK) {
            writeStatus(output, false, Protocol.AUTH_INVALID_OTP, "Mã OTP không đúng.");
            return;
        }

        if (newPassword.isEmpty()) {
            writeStatus(output, false, Protocol.AUTH_INVALID_INPUT, "Mật khẩu mới không được để trống.");
            return;
        }
        String validationError = PasswordValidator.validate(newPassword);
        if (validationError != null) {
            writeStatus(output, false, Protocol.AUTH_INVALID_INPUT, validationError);
            return;
        }

        String hashedPass = SHA256Example.toSHA256(newPassword);
        boolean updated = authRepository.updatePasswordByEmail(email, hashedPass);
        if (!updated) {
            writeStatus(output, false, Protocol.AUTH_SERVER_ERROR, "Không thể cập nhật mật khẩu.");
            return;
        }
        otpService.consumeOtp(email);
        writeStatus(output, true, Protocol.AUTH_OK, "Cập nhật mật khẩu thành công.");
    }

    private static void writeUserSuccess(DataOutputStream output, UserRecord user) throws IOException {
        output.writeBoolean(true);
        output.writeUTF(Protocol.AUTH_OK);
        output.writeUTF("");
        output.writeUTF(user.id());
        output.writeUTF(user.username());
        output.writeUTF(user.email());
        output.writeUTF(user.avatarUrl());
        output.flush();
    }

    private static void writeStatus(DataOutputStream output, boolean ok, String code, String message) throws IOException {
        output.writeBoolean(ok);
        output.writeUTF(code != null ? code : "");
        output.writeUTF(message != null ? message : "");
        output.flush();
    }
}
