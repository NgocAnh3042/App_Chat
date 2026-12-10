package com.example.social_network_application;

import com.example.social_network_application.Server.Service.AuthRateLimiter;
import com.example.social_network_application.Server.Service.OtpService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class OtpServiceTest {

    private static class MutableClock extends Clock {
        private final AtomicLong millis;

        MutableClock(long initialMillis) {
            this.millis = new AtomicLong(initialMillis);
        }

        void advanceMillis(long delta) {
            millis.addAndGet(delta);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(millis.get());
        }
    }

    @Test
    void generatedOtpMatchesComplexityAndLength() {
        OtpService otpService = new OtpService();
        String otp = otpService.generateAndStoreOtp("User@Example.com");

        assertNotNull(otp);
        assertTrue(otp.length() >= 6 && otp.length() <= 8);
        assertTrue(otp.matches(".*[A-Z].*"));
        assertTrue(otp.matches(".*[a-z].*"));
        assertTrue(otp.matches(".*[0-9].*"));
        assertTrue(otp.matches(".*[!@#$%^&*()].*"));
    }

    @Test
    void otpVerifyAndResetFlowRespectsExpiryAndSingleUse() {
        MutableClock clock = new MutableClock(1_000_000L);
        OtpService otpService = new OtpService(clock, 5 * 60 * 1000L);

        String otp = otpService.generateAndStoreOtp("tester@example.com");
        assertEquals(OtpService.VerifyStatus.INVALID, otpService.checkResetAuthorized("tester@example.com"));
        assertEquals(OtpService.VerifyStatus.INVALID, otpService.verifyOtp("tester@example.com", "WRONG"));
        assertEquals(OtpService.VerifyStatus.OK, otpService.verifyOtp("TESTER@example.com", otp));
        assertEquals(OtpService.VerifyStatus.OK, otpService.checkResetAuthorized("tester@example.com"));

        clock.advanceMillis(5 * 60 * 1000L);
        assertEquals(OtpService.VerifyStatus.OK, otpService.checkResetAuthorized("tester@example.com"));

        otpService.consumeOtp("tester@example.com");
        assertEquals(OtpService.VerifyStatus.INVALID, otpService.checkResetAuthorized("tester@example.com"));
    }

    @Test
    void otpExpiresAfterFiveMinutes() {
        MutableClock clock = new MutableClock(1_000_000L);
        OtpService otpService = new OtpService(clock, 5 * 60 * 1000L);

        String otp = otpService.generateAndStoreOtp("expired@example.com");
        clock.advanceMillis(5 * 60 * 1000L + 1);
        assertEquals(OtpService.VerifyStatus.EXPIRED, otpService.verifyOtp("expired@example.com", otp));
        assertEquals(OtpService.VerifyStatus.INVALID, otpService.verifyOtp("expired@example.com", otp));
    }

    @Test
    void resetWindowExpiresFiveMinutesAfterVerify() {
        MutableClock clock = new MutableClock(1_000_000L);
        OtpService otpService = new OtpService(clock, 5 * 60 * 1000L);

        String otp = otpService.generateAndStoreOtp("reset@example.com");
        clock.advanceMillis(4 * 60 * 1000L);
        assertEquals(OtpService.VerifyStatus.OK, otpService.verifyOtp("reset@example.com", otp));

        clock.advanceMillis(5 * 60 * 1000L + 1);
        assertEquals(OtpService.VerifyStatus.EXPIRED, otpService.checkResetAuthorized("reset@example.com"));
    }

    @Test
    void rateLimiterBlocksAfterFiveFailuresAndClearsOnExpiryOrSuccess() {
        MutableClock clock = new MutableClock(1_000_000L);
        AuthRateLimiter limiter = new AuthRateLimiter(5, 60_000L, 60_000L, clock);
        String ip = "192.168.1.50";

        for (int i = 0; i < 4; i++) {
            limiter.recordFailure(ip);
            assertFalse(limiter.isBlocked(ip));
        }
        limiter.recordFailure(ip);
        assertTrue(limiter.isBlocked(ip));

        clock.advanceMillis(60_000L);
        assertFalse(limiter.isBlocked(ip));

        limiter.recordFailure(ip);
        limiter.recordSuccess(ip);
        for (int i = 0; i < 4; i++) {
            limiter.recordFailure(ip);
            assertFalse(limiter.isBlocked(ip));
        }
    }
}
