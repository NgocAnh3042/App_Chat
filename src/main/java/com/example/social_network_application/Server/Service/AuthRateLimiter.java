package com.example.social_network_application.Server.Service;

import com.example.social_network_application.Util.Constants;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Giới hạn số lần xác thực thất bại liên tiếp từ cùng một địa chỉ IP để chống dò mật khẩu/OTP.
 */
public class AuthRateLimiter {

    private static final class IpAttemptState {
        int failures;
        long windowStartMillis;
        long blockedUntilMillis;
    }

    private final int maxFailures;
    private final long windowMillis;
    private final long blockMillis;
    private final Clock clock;
    private final Map<String, IpAttemptState> states = new ConcurrentHashMap<>();

    public AuthRateLimiter() {
        this(Constants.AUTH_RATE_LIMIT_MAX_FAILURES,
                Constants.AUTH_RATE_LIMIT_WINDOW_MS,
                Constants.AUTH_RATE_LIMIT_BLOCK_MS,
                Clock.systemUTC());
    }

    public AuthRateLimiter(int maxFailures, long windowMillis, long blockMillis, Clock clock) {
        this.maxFailures = maxFailures;
        this.windowMillis = windowMillis;
        this.blockMillis = blockMillis;
        this.clock = clock;
    }

    public boolean isBlocked(String ip) {
        String key = normalizeIp(ip);
        IpAttemptState state = states.get(key);
        if (state == null) {
            return false;
        }
        long now = clock.millis();
        synchronized (state) {
            if (state.blockedUntilMillis > now) {
                return true;
            }
            if (state.blockedUntilMillis > 0 && now >= state.blockedUntilMillis) {
                state.failures = 0;
                state.windowStartMillis = 0;
                state.blockedUntilMillis = 0;
            }
            return false;
        }
    }

    public void recordFailure(String ip) {
        String key = normalizeIp(ip);
        IpAttemptState state = states.computeIfAbsent(key, k -> new IpAttemptState());
        long now = clock.millis();
        synchronized (state) {
            if (state.blockedUntilMillis > now) {
                return;
            }
            if (state.blockedUntilMillis > 0 && now >= state.blockedUntilMillis) {
                state.failures = 0;
                state.blockedUntilMillis = 0;
            }
            if (state.windowStartMillis == 0 || now - state.windowStartMillis > windowMillis) {
                state.windowStartMillis = now;
                state.failures = 1;
            } else {
                state.failures++;
            }
            if (state.failures >= maxFailures) {
                state.blockedUntilMillis = now + blockMillis;
            }
        }
    }

    public void recordSuccess(String ip) {
        states.remove(normalizeIp(ip));
    }

    private static String normalizeIp(String ip) {
        return ip == null || ip.isEmpty() ? "unknown" : ip;
    }
}
