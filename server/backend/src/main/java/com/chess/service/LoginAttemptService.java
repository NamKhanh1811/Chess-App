package com.chess.service;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

@Service
public class LoginAttemptService {

    static final int MAX_FAILURES = 5;
    static final long LOCK_MILLIS = 5 * 60_000L;
    static final long WINDOW_MILLIS = 15 * 60_000L;
    private static final int MAX_ENTRIES = 10_000;

    private static final class Attempts {
        int failures;
        long lastFailure;
        long lockedUntil;
    }

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final LongSupplier clock;

    public LoginAttemptService() {
        this(System::currentTimeMillis);
    }

    LoginAttemptService(LongSupplier clock) {
        this.clock = clock;
    }

    private static String key(String username, String ip) {
        return (username == null ? "" : username.trim().toLowerCase()) + "|" + (ip == null ? "" : ip);
    }

    public long secondsLocked(String username, String ip) {
        Attempts a = attempts.get(key(username, ip));
        if (a == null) return 0;
        synchronized (a) {
            long left = a.lockedUntil - clock.getAsLong();
            return left > 0 ? (left + 999) / 1000 : 0;
        }
    }

    public void onFailure(String username, String ip) {
        long now = clock.getAsLong();
        if (attempts.size() >= MAX_ENTRIES) cleanup(now);
        Attempts a = attempts.computeIfAbsent(key(username, ip), k -> new Attempts());
        synchronized (a) {
            if (now - a.lastFailure > WINDOW_MILLIS) a.failures = 0;
            a.failures++;
            a.lastFailure = now;
            if (a.failures >= MAX_FAILURES) {
                a.lockedUntil = now + LOCK_MILLIS;
                a.failures = 0;
            }
        }
    }

    public void onSuccess(String username, String ip) {
        attempts.remove(key(username, ip));
    }

    private void cleanup(long now) {
        attempts.entrySet().removeIf(e -> e.getValue().lockedUntil < now
                && now - e.getValue().lastFailure > WINDOW_MILLIS);
        if (attempts.size() >= MAX_ENTRIES) attempts.clear();
    }
}
