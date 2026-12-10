package com.example.social_network_application.Server.Rmi;

import com.example.social_network_application.Rmi.Api.ClientCallback;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Quản lý sessionToken trong bộ nhớ Server cho phép 1 tài khoản đăng nhập nhiều thiết bị đồng thời.
 */
public final class SessionRegistry {

    public static final class SessionEntry {
        private final String token;
        private final String userId;
        private final String username;
        private final long createdAtMillis;
        private volatile long lastSeenMillis;
        private volatile ClientCallback callback;
        private volatile ExecutorService dispatchExecutor;

        SessionEntry(String token, String userId, String username, long now) {
            this.token = token;
            this.userId = userId;
            this.username = username;
            this.createdAtMillis = now;
            this.lastSeenMillis = now;
        }

        public String token() {
            return token;
        }

        public String userId() {
            return userId;
        }

        public String username() {
            return username;
        }

        public long createdAtMillis() {
            return createdAtMillis;
        }

        public long lastSeenMillis() {
            return lastSeenMillis;
        }

        public ClientCallback callback() {
            return callback;
        }

        public void touch() {
            this.lastSeenMillis = System.currentTimeMillis();
        }

        public void submitDispatch(Runnable task) {
            ExecutorService exec = this.dispatchExecutor;
            if (exec != null && !exec.isShutdown()) {
                try {
                    exec.execute(task);
                } catch (Exception ignored) {
                }
            }
        }

        synchronized void attachCallback(ClientCallback cb) {
            this.callback = cb;
            this.lastSeenMillis = System.currentTimeMillis();
            if (this.dispatchExecutor == null || this.dispatchExecutor.isShutdown()) {
                this.dispatchExecutor = Executors.newSingleThreadExecutor(r -> {
                    Thread t = new Thread(r, "rmi-dispatch-" + userId);
                    t.setDaemon(true);
                    return t;
                });
            }
        }

        synchronized void closeDispatch() {
            this.callback = null;
            if (this.dispatchExecutor != null) {
                this.dispatchExecutor.shutdownNow();
                this.dispatchExecutor = null;
            }
        }
    }

    public record AttachResult(SessionEntry session, boolean becameOnline) {}

    public record RemoveResult(SessionEntry session, boolean becameOffline) {}

    private static final SecureRandom RANDOM = new SecureRandom();
    private final ConcurrentHashMap<String, SessionEntry> sessionsByToken = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Set<String>> onlineTokensByUser = new ConcurrentHashMap<>();
    private final Object onlineStateLock = new Object();

    public String createSession(String userId, String username) {
        if (userId == null || userId.isEmpty()) {
            return "";
        }
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        SessionEntry entry = new SessionEntry(token, userId, username != null ? username : "", System.currentTimeMillis());
        sessionsByToken.put(token, entry);
        return token;
    }

    public SessionEntry validate(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return sessionsByToken.get(token);
    }

    public AttachResult attachCallback(String token, ClientCallback callback) {
        if (token == null || token.isBlank() || callback == null) {
            return null;
        }
        SessionEntry entry = sessionsByToken.get(token);
        if (entry == null) {
            return null;
        }
        synchronized (onlineStateLock) {
            entry.attachCallback(callback);
            Set<String> userTokens = onlineTokensByUser.computeIfAbsent(
                    entry.userId(), k -> ConcurrentHashMap.newKeySet()
            );
            boolean becameOnline = userTokens.isEmpty();
            userTokens.add(token);
            return new AttachResult(entry, becameOnline);
        }
    }

    public RemoveResult removeSession(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        SessionEntry entry = sessionsByToken.remove(token);
        if (entry == null) {
            return null;
        }
        synchronized (onlineStateLock) {
            boolean becameOffline = false;
            Set<String> userTokens = onlineTokensByUser.get(entry.userId());
            if (userTokens != null) {
                boolean removedOnline = userTokens.remove(token);
                if (removedOnline && userTokens.isEmpty()) {
                    onlineTokensByUser.remove(entry.userId());
                    becameOffline = true;
                }
            }
            entry.closeDispatch();
            return new RemoveResult(entry, becameOffline);
        }
    }

    public boolean isUserOnline(String userId) {
        if (userId == null || userId.isEmpty()) {
            return false;
        }
        Set<String> tokens = onlineTokensByUser.get(userId);
        return tokens != null && !tokens.isEmpty();
    }

    public List<SessionEntry> getOnlineSessionsForUser(String userId) {
        if (userId == null || userId.isEmpty()) {
            return List.of();
        }
        Set<String> tokens = onlineTokensByUser.get(userId);
        if (tokens == null || tokens.isEmpty()) {
            return List.of();
        }
        List<SessionEntry> result = new ArrayList<>();
        for (String t : tokens) {
            SessionEntry entry = sessionsByToken.get(t);
            if (entry != null && entry.callback() != null) {
                result.add(entry);
            }
        }
        return result;
    }

    public List<SessionEntry> getAllOnlineSessions() {
        List<SessionEntry> result = new ArrayList<>();
        for (SessionEntry entry : sessionsByToken.values()) {
            if (entry.callback() != null) {
                result.add(entry);
            }
        }
        return result;
    }

    public List<SessionEntry> getStaleOnlineSessions(long maxIdleMillis) {
        long cutoff = System.currentTimeMillis() - maxIdleMillis;
        List<SessionEntry> stale = new ArrayList<>();
        for (SessionEntry entry : sessionsByToken.values()) {
            if (entry.callback() != null && entry.lastSeenMillis() < cutoff) {
                stale.add(entry);
            }
        }
        return stale;
    }

    public void shutdownAll() {
        synchronized (onlineStateLock) {
            for (SessionEntry entry : sessionsByToken.values()) {
                entry.closeDispatch();
            }
            sessionsByToken.clear();
            onlineTokensByUser.clear();
        }
    }
}
