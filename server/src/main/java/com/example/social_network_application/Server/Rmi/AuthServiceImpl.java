package com.example.social_network_application.Server.Rmi;

import com.example.social_network_application.Login.Ma_Hoa.SHA256Example;
import com.example.social_network_application.Login.Service.PasswordValidator;
import com.example.social_network_application.Rmi.Api.AuthService;
import com.example.social_network_application.Rmi.Dto.AuthResponseDto;
import com.example.social_network_application.Rmi.Dto.UserInfoDto;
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

import java.nio.charset.StandardCharsets;
import java.rmi.RemoteException;
import java.rmi.server.RemoteServer;
import java.rmi.server.ServerNotActiveException;
import java.sql.SQLException;
import java.util.regex.Pattern;

/**
 * Cài đặt RMI cho nghiệp vụ xác thực (đăng nhập, đăng ký, OTP, đặt lại mật khẩu).
 * Không log mật khẩu rõ hay mã OTP ra console.
 */
public class AuthServiceImpl implements AuthService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    private final AuthRepository authRepository;
    private final OtpService otpService;
    private final MailService mailService;
    private final AuthRateLimiter rateLimiter;
    private final MediaStorageService mediaStorageService;
    private final SessionRegistry sessionRegistry;

    public AuthServiceImpl(
            AuthRepository authRepository,
            OtpService otpService,
            MailService mailService,
            AuthRateLimiter rateLimiter,
            MediaStorageService mediaStorageService,
            SessionRegistry sessionRegistry) {
        this.authRepository = authRepository;
        this.otpService = otpService;
        this.mailService = mailService != null ? mailService : MailService.defaultSmtp();
        this.rateLimiter = rateLimiter;
        this.mediaStorageService = mediaStorageService != null ? mediaStorageService : new MediaStorageService();
        this.sessionRegistry = sessionRegistry;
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

    private static String safeTrim(String value) {
        return value != null ? value.trim() : "";
    }

    private static String validateUsernameAndEmail(String username, String email) {
        if (username.isEmpty() || email.isEmpty()) {
            return "Dữ liệu nhập vào không được để trống.";
        }
        if (username.length() < 3 || username.length() > 50) {
            return "Tên đăng nhập phải từ 3 đến 50 ký tự.";
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            return "Định dạng email không hợp lệ.";
        }
        return null;
    }

    private static AuthResponseDto fail(String code, String message) {
        return new AuthResponseDto(false, code != null ? code : "", message != null ? message : "", null, "", "", false);
    }

    private static AuthResponseDto handleSqlException(String action, SQLException ex) {
        int code = ex.getErrorCode();
        String state = ex.getSQLState() != null ? ex.getSQLState() : "";
        if (code == 1062 || state.startsWith("23")) {
            return fail(Protocol.AUTH_USER_EXISTS, "Tên đăng nhập hoặc email đã được sử dụng!");
        }
        if (code == 1146 || "42S02".equalsIgnoreCase(state)) {
            System.err.println("[RMI AUTH] Thiếu bảng cơ sở dữ liệu khi " + action + ": " + ex.getMessage()
                    + " -> Hãy chạy script database/init_wavetalk.sql.");
            return fail(Protocol.AUTH_SERVER_ERROR,
                    "Cơ sở dữ liệu chưa được khởi tạo đầy đủ (thiếu bảng). Vui lòng chạy script database/init_wavetalk.sql trên máy chủ.");
        }
        System.err.println("[RMI AUTH] Lỗi cơ sở dữ liệu khi " + action + ": " + ex.getMessage());
        return fail(Protocol.AUTH_SERVER_ERROR,
                "Không thể kết nối cơ sở dữ liệu trên máy chủ. Vui lòng kiểm tra MySQL và thử lại.");
    }

    private AuthResponseDto userSuccess(UserRecord user) {
        if (user == null || user.id() == null || user.id().isBlank()) {
            return fail(Protocol.AUTH_SERVER_ERROR, "Không thể tạo phiên đăng nhập cho tài khoản.");
        }
        String token = sessionRegistry.createSession(user.id(), user.username());
        if (token.isBlank()) {
            return fail(Protocol.AUTH_SERVER_ERROR, "Không thể cấp mã phiên đăng nhập.");
        }
        UserInfoDto info = new UserInfoDto(user.id(), user.username(), user.email(), user.avatarUrl());
        return new AuthResponseDto(true, Protocol.AUTH_OK, "", info, token, user.email(), false);
    }

    @Override
    public AuthResponseDto login(String loginInput, String password) throws RemoteException {
        try {
            if (exceedsLimit(loginInput, Constants.MAX_AUTH_FIELD_BYTES)
                    || exceedsLimit(password, Constants.MAX_AUTH_FIELD_BYTES)) {
                return fail(Protocol.AUTH_INVALID_INPUT, "Dữ liệu gửi lên vượt quá giới hạn cho phép.");
            }
            String clientIp = resolveClientIp();
            if (rateLimiter.isBlocked(clientIp)) {
                return fail(Protocol.AUTH_RATE_LIMITED,
                        "Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau 1 phút.");
            }
            String trimmedLogin = safeTrim(loginInput);
            String rawPassword = password != null ? password : "";
            if (trimmedLogin.isEmpty() || rawPassword.isEmpty()) {
                return fail(Protocol.AUTH_INVALID_INPUT, "Dữ liệu nhập vào không được để trống.");
            }

            String hashedPass = SHA256Example.toSHA256(rawPassword);
            UserRecord user = authRepository.verifyLogin(trimmedLogin, hashedPass);
            if (user == null) {
                rateLimiter.recordFailure(clientIp);
                return fail(Protocol.AUTH_INVALID_CREDENTIALS, "Tên đăng nhập hoặc mật khẩu không đúng.");
            }
            rateLimiter.recordSuccess(clientIp);
            return userSuccess(user);
        } catch (SQLException e) {
            return handleSqlException("login", e);
        } catch (Exception e) {
            System.err.println("[RMI AUTH] Lỗi xử lý login: " + e.getMessage());
            return fail(Protocol.AUTH_SERVER_ERROR, "Lỗi máy chủ khi xử lý xác thực.");
        }
    }

    @Override
    public AuthResponseDto checkExists(String username, String email) throws RemoteException {
        try {
            if (exceedsLimit(username, Constants.MAX_AUTH_FIELD_BYTES)
                    || exceedsLimit(email, Constants.MAX_AUTH_FIELD_BYTES)) {
                return fail(Protocol.AUTH_INVALID_INPUT, "Dữ liệu gửi lên vượt quá giới hạn cho phép.");
            }
            String u = safeTrim(username);
            String e = safeTrim(email);
            String inputError = validateUsernameAndEmail(u, e);
            if (inputError != null) {
                return fail(Protocol.AUTH_INVALID_INPUT, inputError);
            }
            boolean exists = authRepository.existsByUsernameOrEmail(u, e);
            return new AuthResponseDto(
                    true,
                    exists ? Protocol.AUTH_USER_EXISTS : Protocol.AUTH_OK,
                    exists ? "Tên đăng nhập hoặc email đã được sử dụng!" : "",
                    null,
                    "",
                    e,
                    exists
            );
        } catch (SQLException e) {
            return handleSqlException("checkExists", e);
        } catch (Exception e) {
            System.err.println("[RMI AUTH] Lỗi xử lý checkExists: " + e.getMessage());
            return fail(Protocol.AUTH_SERVER_ERROR, "Lỗi máy chủ khi xử lý xác thực.");
        }
    }

    @Override
    public AuthResponseDto register(String username, String password, String email, String avatarUrl)
            throws RemoteException {
        try {
            if (exceedsLimit(username, Constants.MAX_AUTH_FIELD_BYTES)
                    || exceedsLimit(password, Constants.MAX_AUTH_FIELD_BYTES)
                    || exceedsLimit(email, Constants.MAX_AUTH_FIELD_BYTES)
                    || exceedsLimit(avatarUrl, Constants.MAX_AUTH_AVATAR_BYTES)) {
                return fail(Protocol.AUTH_INVALID_INPUT, "Dữ liệu gửi lên vượt quá giới hạn cho phép.");
            }
            String u = safeTrim(username);
            String e = safeTrim(email);
            String p = password != null ? password : "";
            String av = avatarUrl != null ? avatarUrl : "";

            String inputError = validateUsernameAndEmail(u, e);
            if (inputError != null) {
                return fail(Protocol.AUTH_INVALID_INPUT, inputError);
            }
            if (p.isEmpty()) {
                return fail(Protocol.AUTH_INVALID_INPUT, "Dữ liệu nhập vào không được để trống.");
            }
            String validationError = PasswordValidator.validate(p);
            if (validationError != null) {
                return fail(Protocol.AUTH_INVALID_INPUT, validationError);
            }
            if (authRepository.existsByUsernameOrEmail(u, e)) {
                return fail(Protocol.AUTH_USER_EXISTS, "Tên đăng nhập hoặc email đã được sử dụng!");
            }

            String hashedPass = SHA256Example.toSHA256(p);
            UserRecord created = authRepository.insertUserAndReturn(u, hashedPass, e, av);
            if (created == null || created.id().isBlank()) {
                return fail(Protocol.AUTH_USER_EXISTS,
                        "Đăng ký thất bại! Tên đăng nhập hoặc email có thể đã tồn tại.");
            }
            return userSuccess(created);
        } catch (SQLException e) {
            return handleSqlException("register", e);
        } catch (Exception e) {
            System.err.println("[RMI AUTH] Lỗi xử lý register: " + e.getMessage());
            return fail(Protocol.AUTH_SERVER_ERROR, "Lỗi máy chủ khi xử lý xác thực.");
        }
    }

    @Override
    public AuthResponseDto registerWithAvatar(
            String username,
            String password,
            String email,
            String avatarFileName,
            byte[] avatarBytes) throws RemoteException {
        String savedMediaId = "";
        try {
            String clientIp = resolveClientIp();
            if (rateLimiter.isBlocked(clientIp)) {
                return fail(Protocol.AUTH_RATE_LIMITED,
                        "Bạn đã thao tác sai quá nhiều lần. Vui lòng thử lại sau 1 phút.");
            }
            if (exceedsLimit(username, Constants.MAX_AUTH_FIELD_BYTES)
                    || exceedsLimit(password, Constants.MAX_AUTH_FIELD_BYTES)
                    || exceedsLimit(email, Constants.MAX_AUTH_FIELD_BYTES)
                    || exceedsLimit(avatarFileName, Constants.MAX_AUTH_FIELD_BYTES)) {
                return fail(Protocol.AUTH_INVALID_INPUT, "Dữ liệu gửi lên vượt quá giới hạn cho phép.");
            }
            if (avatarBytes != null && avatarBytes.length > Constants.MAX_MEDIA_IMAGE_SIZE) {
                return fail(Protocol.MEDIA_TOO_LARGE, "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.");
            }

            String u = safeTrim(username);
            String e = safeTrim(email);
            String p = password != null ? password : "";
            String inputError = validateUsernameAndEmail(u, e);
            if (inputError != null) {
                return fail(Protocol.AUTH_INVALID_INPUT, inputError);
            }
            if (p.isEmpty()) {
                return fail(Protocol.AUTH_INVALID_INPUT, "Dữ liệu nhập vào không được để trống.");
            }
            String validationError = PasswordValidator.validate(p);
            if (validationError != null) {
                return fail(Protocol.AUTH_INVALID_INPUT, validationError);
            }
            if (authRepository.existsByUsernameOrEmail(u, e)) {
                return fail(Protocol.AUTH_USER_EXISTS, "Tên đăng nhập hoặc email đã được sử dụng!");
            }

            if (avatarBytes != null && avatarBytes.length > 0) {
                try {
                    savedMediaId = mediaStorageService.saveImage(avatarFileName, avatarBytes);
                } catch (MediaValidationException ex) {
                    return fail(ex.getCode(), ex.getMessage());
                }
            }

            String hashedPass = SHA256Example.toSHA256(p);
            UserRecord created = authRepository.insertUserAndReturn(u, hashedPass, e, savedMediaId);
            if (created == null || created.id().isBlank()) {
                mediaStorageService.deleteQuietly(savedMediaId);
                return fail(Protocol.AUTH_USER_EXISTS,
                        "Đăng ký thất bại! Tên đăng nhập hoặc email có thể đã tồn tại.");
            }
            return userSuccess(created);
        } catch (SQLException e) {
            mediaStorageService.deleteQuietly(savedMediaId);
            return handleSqlException("registerWithAvatar", e);
        } catch (Exception e) {
            mediaStorageService.deleteQuietly(savedMediaId);
            System.err.println("[RMI AUTH] Lỗi xử lý registerWithAvatar: " + e.getMessage());
            return fail(Protocol.AUTH_SERVER_ERROR, "Lỗi máy chủ khi xử lý xác thực.");
        }
    }

    @Override
    public AuthResponseDto sendOtp(String loginInput) throws RemoteException {
        try {
            String clientIp = resolveClientIp();
            if (rateLimiter.isBlocked(clientIp)) {
                return fail(Protocol.AUTH_RATE_LIMITED,
                        "Bạn đã thao tác quá nhiều lần. Vui lòng thử lại sau 1 phút.");
            }
            if (exceedsLimit(loginInput, Constants.MAX_AUTH_FIELD_BYTES)) {
                return fail(Protocol.AUTH_INVALID_INPUT, "Dữ liệu gửi lên vượt quá giới hạn cho phép.");
            }
            String trimmed = safeTrim(loginInput);
            if (trimmed.isEmpty()) {
                return fail(Protocol.AUTH_INVALID_INPUT, "Vui lòng nhập tên đăng nhập hoặc email.");
            }
            String email = authRepository.findEmailByUsernameOrEmail(trimmed);
            if (email == null || email.trim().isEmpty()) {
                rateLimiter.recordFailure(clientIp);
                return fail(Protocol.AUTH_USER_NOT_FOUND, "Không tìm thấy tài khoản!");
            }

            String otpCode = otpService.generateAndStoreOtp(email);
            try {
                mailService.sendOtpEmail(email, otpCode);
            } catch (Exception ex) {
                otpService.removeOtp(email);
                System.err.println("[RMI AUTH] Lỗi gửi email OTP: " + ex.getMessage());
                return fail(Protocol.AUTH_MAIL_ERROR,
                        "Không thể gửi email đặt lại mật khẩu. Vui lòng kiểm tra cấu hình SMTP hoặc thử lại sau.");
            }
            return new AuthResponseDto(true, Protocol.AUTH_OK, "", null, "", email, false);
        } catch (SQLException e) {
            return handleSqlException("sendOtp", e);
        } catch (Exception e) {
            System.err.println("[RMI AUTH] Lỗi xử lý sendOtp: " + e.getMessage());
            return fail(Protocol.AUTH_SERVER_ERROR, "Lỗi máy chủ khi xử lý xác thực.");
        }
    }

    @Override
    public AuthResponseDto verifyOtp(String email, String otp) throws RemoteException {
        try {
            String clientIp = resolveClientIp();
            if (rateLimiter.isBlocked(clientIp)) {
                return fail(Protocol.AUTH_RATE_LIMITED,
                        "Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau 1 phút.");
            }
            if (exceedsLimit(email, Constants.MAX_AUTH_FIELD_BYTES)
                    || exceedsLimit(otp, Constants.MAX_AUTH_FIELD_BYTES)) {
                return fail(Protocol.AUTH_INVALID_INPUT, "Dữ liệu gửi lên vượt quá giới hạn cho phép.");
            }
            String trimmedEmail = safeTrim(email);
            String enteredOtp = safeTrim(otp);
            if (enteredOtp.isEmpty()) {
                return fail(Protocol.AUTH_INVALID_INPUT, "Vui lòng nhập mã OTP.");
            }

            VerifyStatus status = otpService.verifyOtp(trimmedEmail, enteredOtp);
            return switch (status) {
                case OK -> {
                    rateLimiter.recordSuccess(clientIp);
                    yield new AuthResponseDto(true, Protocol.AUTH_OK, "", null, "", trimmedEmail, false);
                }
                case EXPIRED -> fail(Protocol.AUTH_OTP_EXPIRED, "Mã OTP đã hết hạn. Vui lòng thử lại.");
                case INVALID -> {
                    rateLimiter.recordFailure(clientIp);
                    yield fail(Protocol.AUTH_INVALID_OTP, "Mã OTP không đúng.");
                }
            };
        } catch (Exception e) {
            System.err.println("[RMI AUTH] Lỗi xử lý verifyOtp: " + e.getMessage());
            return fail(Protocol.AUTH_SERVER_ERROR, "Lỗi máy chủ khi xử lý xác thực.");
        }
    }

    @Override
    public AuthResponseDto resetPassword(String email, String newPassword) throws RemoteException {
        try {
            if (exceedsLimit(email, Constants.MAX_AUTH_FIELD_BYTES)
                    || exceedsLimit(newPassword, Constants.MAX_AUTH_FIELD_BYTES)) {
                return fail(Protocol.AUTH_INVALID_INPUT, "Dữ liệu gửi lên vượt quá giới hạn cho phép.");
            }
            String trimmedEmail = safeTrim(email);
            String rawPass = newPassword != null ? newPassword : "";

            VerifyStatus resetStatus = otpService.checkResetAuthorized(trimmedEmail);
            if (resetStatus == VerifyStatus.EXPIRED) {
                return fail(Protocol.AUTH_OTP_EXPIRED, "Mã OTP đã hết hạn. Vui lòng thử lại.");
            }
            if (resetStatus != VerifyStatus.OK) {
                return fail(Protocol.AUTH_INVALID_OTP, "Mã OTP chưa được xác minh hoặc không đúng.");
            }

            if (rawPass.isEmpty()) {
                return fail(Protocol.AUTH_INVALID_INPUT, "Mật khẩu mới không được để trống.");
            }
            String validationError = PasswordValidator.validate(rawPass);
            if (validationError != null) {
                return fail(Protocol.AUTH_INVALID_INPUT, validationError);
            }

            String hashedPass = SHA256Example.toSHA256(rawPass);
            boolean updated = authRepository.updatePasswordByEmail(trimmedEmail, hashedPass);
            if (!updated) {
                return fail(Protocol.AUTH_SERVER_ERROR, "Không thể cập nhật mật khẩu.");
            }
            otpService.consumeOtp(trimmedEmail);
            return new AuthResponseDto(true, Protocol.AUTH_OK, "Cập nhật mật khẩu thành công.", null, "", trimmedEmail, false);
        } catch (SQLException e) {
            return handleSqlException("resetPassword", e);
        } catch (Exception e) {
            System.err.println("[RMI AUTH] Lỗi xử lý resetPassword: " + e.getMessage());
            return fail(Protocol.AUTH_SERVER_ERROR, "Lỗi máy chủ khi xử lý xác thực.");
        }
    }
}
