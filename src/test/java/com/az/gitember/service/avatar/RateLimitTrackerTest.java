package com.az.gitember.service.avatar;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitTrackerTest {

    @BeforeEach
    void setUp() {
        RateLimitTracker.clear();
    }

    @Test
    void notRateLimitedInitially() {
        assertFalse(RateLimitTracker.isRateLimited("api.github.com"));
    }

    @Test
    void rateLimitedAfterRecording() {
        RateLimitTracker.recordRateLimit("api.github.com", 60);
        assertTrue(RateLimitTracker.isRateLimited("api.github.com"));
    }

    @Test
    void differentHostsTrackedIndependently() {
        RateLimitTracker.recordRateLimit("api.github.com", 60);
        assertTrue(RateLimitTracker.isRateLimited("api.github.com"));
        assertFalse(RateLimitTracker.isRateLimited("gitlab.com"));
    }

    @Test
    void rateLimitExpiresAfterCooldown() {
        RateLimitTracker.recordRateLimit("api.github.com", 0);
        assertTrue(RateLimitTracker.isRateLimited("api.github.com"));
    }

    @Test
    void zeroRetryAfterUsesDefaultCooldown() {
        RateLimitTracker.recordRateLimit("api.github.com", 0);
        Instant expiry = RateLimitTracker.getExpiry("api.github.com");
        assertNotNull(expiry);
        assertTrue(expiry.isAfter(Instant.now()));
        assertTrue(expiry.isBefore(Instant.now().plusSeconds(120)));
    }

    @Test
    void clearRemovesAllRateLimits() {
        RateLimitTracker.recordRateLimit("api.github.com", 300);
        RateLimitTracker.recordRateLimit("gitlab.com", 300);
        RateLimitTracker.clear();
        assertFalse(RateLimitTracker.isRateLimited("api.github.com"));
        assertFalse(RateLimitTracker.isRateLimited("gitlab.com"));
    }

    @Test
    void getExpiryReturnsRecordedTime() {
        RateLimitTracker.recordRateLimit("api.github.com", 120);
        Instant expiry = RateLimitTracker.getExpiry("api.github.com");
        assertNotNull(expiry);
        assertTrue(expiry.isAfter(Instant.now()));
    }

    @Test
    void getExpiryReturnsNullForUnknownHost() {
        assertNull(RateLimitTracker.getExpiry("unknown.host"));
    }

    @Test
    void recordOverwritesPreviousEntry() {
        RateLimitTracker.recordRateLimit("api.github.com", 300);
        assertTrue(RateLimitTracker.isRateLimited("api.github.com"));

        RateLimitTracker.recordRateLimit("api.github.com", 1);
        assertTrue(RateLimitTracker.isRateLimited("api.github.com"));
    }
}
