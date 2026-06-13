package com.az.gitember.service.avatar;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

final class RateLimitTracker {

    private static final Logger log = Logger.getLogger(RateLimitTracker.class.getName());

    private static final ConcurrentHashMap<String, Instant> COOLDOWNS =
            new ConcurrentHashMap<>();

    private static final long DEFAULT_RETRY_SECONDS = 60;

    private RateLimitTracker() {}

    static boolean isRateLimited(String host) {
        Instant expiry = COOLDOWNS.get(host);
        if (expiry == null) return false;
        if (Instant.now().isAfter(expiry)) {
            COOLDOWNS.remove(host, expiry);
            return false;
        }
        return true;
    }

    static void recordRateLimit(String host, long retryAfterSeconds) {
        long seconds = retryAfterSeconds > 0 ? retryAfterSeconds : DEFAULT_RETRY_SECONDS;
        Instant expiry = Instant.now().plusSeconds(seconds);
        COOLDOWNS.put(host, expiry);
        log.log(Level.INFO,
                "Rate limit recorded for {0}; cooldown until {1}",
                new Object[]{host, expiry});
    }

    static void clear() {
        COOLDOWNS.clear();
    }

    static Instant getExpiry(String host) {
        return COOLDOWNS.get(host);
    }
}
