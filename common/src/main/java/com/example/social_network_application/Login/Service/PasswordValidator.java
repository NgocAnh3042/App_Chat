package com.example.social_network_application.Login.Service;

/**
 * Kiểm tra điều kiện hợp lệ cho mật khẩu khi đăng ký hoặc đặt lại mật khẩu.
 */
public final class PasswordValidator {
    private PasswordValidator() {}

    /**
     * @return {@code null} nếu hợp lệ, hoặc thông báo lỗi tiếng Việt đầu tiên không đạt.
     */
    public static String validate(String password) {
        if (password.length() < 6) {
            return "Mật khẩu phải có ít nhất 6 ký tự.";
        }
        if (!password.matches(".*[A-Z].*")) {
            return "Mật khẩu phải có ít nhất 1 ký tự hoa.";
        }
        if (!password.matches(".*[!@#$%^&*()].*")) {
            return "Mật khẩu phải có ít nhất 1 ký tự đặc biệt.";
        }
        if (!password.matches(".*[0-9].*")) {
            return "Mật khẩu phải có ít nhất 1 chữ số.";
        }
        return null;
    }
}
