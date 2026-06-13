package com.az.gitember.service.avatar;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitExceptionTest {

    @Test
    void carriesRetryAfterSeconds() {
        RateLimitException ex = new RateLimitException(30);
        assertEquals(30, ex.getRetryAfterSeconds());
    }

    @Test
    void zeroRetryAfterIsClampedToZero() {
        RateLimitException ex = new RateLimitException(0);
        assertEquals(0, ex.getRetryAfterSeconds());
    }

    @Test
    void negativeRetryAfterIsClampedToZero() {
        RateLimitException ex = new RateLimitException(-5);
        assertEquals(0, ex.getRetryAfterSeconds());
    }

    @Test
    void messageIncludesRetryAfter() {
        RateLimitException ex = new RateLimitException(120);
        assertTrue(ex.getMessage().contains("120"));
    }

    @Test
    void isRuntimeException() {
        RateLimitException ex = new RateLimitException(10);
        assertTrue(ex instanceof RuntimeException);
    }
}
