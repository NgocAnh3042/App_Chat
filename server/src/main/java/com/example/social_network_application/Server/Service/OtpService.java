package com.example.social_network_application.Server.Service;

import com.example.social_network_application.Util.Constants;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lưu trữ và xác minh mã OTP tạm thời trong bộ nhớ Server kèm thời hạn sử dụng (mặc định 5 phút).
 */
public class OtpService {

    public enum VerifyStatus {
        OK,
        INVALID,
        EXPIRED
    }

    private static final String UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijklmnopqrstuvwxyz";
    private static final String DIGITS = "0123456789";
    private static final String SPECIAL = "!@#$%^&*()";
    private static final String ALL = UPPER + LOWER + DIGITS + SPECIAL;

    private record OtpEntry(String code, long expiresAtMillis, boolean verified, long resetExpiresAtMillis) {}

    private final Clock clock;
    private final long expiryMillis;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, OtpEntry> otpStore = new ConcurrentHashMap<>();

    public OtpService() {
        this(Clock.systemUTC(), Constants.OTP_EXPIRY_MILLIS);
    }

    public OtpService(Clock clock, long expiryMillis) {
        this.clock = clock;
        this.expiryMillis = expiryMillis;
    }

    public String generateAndStoreOtp(String email) {
        String key = normalizeEmail(email);
        if (key.isEmpty()) {
            throw new IllegalArgumentException("Email must not be empty");
        }
        String code = generateRandomOtp(6, 8);
        long now = clock.millis();
        otpStore.put(key, new OtpEntry(code, now + expiryMillis, false, 0L));
        return code;
    }

    public VerifyStatus verifyOtp(String email, String enteredOtp) {
        String key = normalizeEmail(email);
        if (key.isEmpty() || enteredOtp == null || enteredOtp.isEmpty()) {
            return VerifyStatus.INVALID;
        }
        final VerifyStatus[] result = {VerifyStatus.INVALID};
        otpStore.computeIfPresent(key, (k, entry) -> {
            long now = clock.millis();
            if (now > entry.expiresAtMillis()) {
                result[0] = VerifyStatus.EXPIRED;
                return null;
            }
            if (entry.code().equals(enteredOtp)) {
                result[0] = VerifyStatus.OK;
                return new OtpEntry(entry.code(), entry.expiresAtMillis(), true, now + expiryMillis);
            }
            result[0] = VerifyStatus.INVALID;
            return entry;
        });
        return result[0];
    }

    public VerifyStatus checkResetAuthorized(String email) {
        String key = normalizeEmail(email);
        if (key.isEmpty()) {
            return VerifyStatus.INVALID;
        }
        final VerifyStatus[] result = {VerifyStatus.INVALID};
        otpStore.computeIfPresent(key, (k, entry) -> {
            if (!entry.verified()) {
                result[0] = VerifyStatus.INVALID;
                return entry;
            }
            if (clock.millis() > entry.resetExpiresAtMillis()) {
                result[0] = VerifyStatus.EXPIRED;
                return null;
            }
            result[0] = VerifyStatus.OK;
            return entry;
        });
        return result[0];
    }

    public void consumeOtp(String email) {
        removeOtp(email);
    }

    public void removeOtp(String email) {
        String key = normalizeEmail(email);
        if (!key.isEmpty()) {
            otpStore.remove(key);
        }
    }

    private String generateRandomOtp(int minLength, int maxLength) {
        int length = random.nextInt(maxLength - minLength + 1) + minLength;
        StringBuilder sb = new StringBuilder(length);
        sb.append(UPPER.charAt(random.nextInt(UPPER.length())));
        sb.append(LOWER.charAt(random.nextInt(LOWER.length())));
        sb.append(DIGITS.charAt(random.nextInt(DIGITS.length())));
        sb.append(SPECIAL.charAt(random.nextInt(SPECIAL.length())));
        for (int i = 4; i < length; i++) {
            sb.append(ALL.charAt(random.nextInt(ALL.length())));
        }
        char[] chars = sb.toString().toCharArray();
        for (int i = 0; i < length; i++) {
            int j = random.nextInt(length);
            char tmp = chars[i];
            chars[i] = chars[j];
            chars[j] = tmp;
        }
        return new String(chars);
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
