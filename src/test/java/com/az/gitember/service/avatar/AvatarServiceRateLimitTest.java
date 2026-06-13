package com.az.gitember.service.avatar;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AvatarServiceRateLimitTest {

    private static final class ThrowingClient implements AvatarClient {
        private final String supportedHost;
        private final String apiHost;
        private final RuntimeException toThrow;

        ThrowingClient(String supportedHost, String apiHost, RuntimeException toThrow) {
            this.supportedHost = supportedHost;
            this.apiHost = apiHost;
            this.toThrow = toThrow;
        }

        @Override
        public boolean supports(String remoteUrl) {
            return remoteUrl != null && remoteUrl.contains(supportedHost);
        }

        @Override
        public String getApiHost(String remoteUrl) {
            return apiHost;
        }

        @Override
        public BufferedImage fetchAvatar(String email, String authorName,
                                          String remoteUrl, String accessToken) {
            throw toThrow;
        }
    }

    private static final class SuccessClient implements AvatarClient {
        private final String supportedHost;
        private final String apiHost;
        private final BufferedImage image;

        SuccessClient(String supportedHost, String apiHost, BufferedImage image) {
            this.supportedHost = supportedHost;
            this.apiHost = apiHost;
            this.image = image;
        }

        @Override
        public boolean supports(String remoteUrl) {
            return remoteUrl != null && remoteUrl.contains(supportedHost);
        }

        @Override
        public String getApiHost(String remoteUrl) {
            return apiHost;
        }

        @Override
        public BufferedImage fetchAvatar(String email, String authorName,
                                          String remoteUrl, String accessToken) {
            return image;
        }
    }

    private static final class UniversalFallbackClient implements AvatarClient {
        private final String apiHost;
        private final BufferedImage image;

        UniversalFallbackClient(String apiHost, BufferedImage image) {
            this.apiHost = apiHost;
            this.image = image;
        }

        @Override
        public boolean supports(String remoteUrl) {
            return true;
        }

        @Override
        public String getApiHost(String remoteUrl) {
            return apiHost;
        }

        @Override
        public BufferedImage fetchAvatar(String email, String authorName,
                                          String remoteUrl, String accessToken) {
            return image;
        }
    }

    @BeforeEach
    void setUp() {
        AvatarService.clearCache();
        RateLimitTracker.clear();
    }

    @AfterEach
    void tearDown() {
        AvatarService.resetClients();
        AvatarService.clearCache();
        RateLimitTracker.clear();
    }

    @Test
    void rateLimitedClientDoesNotCacheNegativeResult() {
        AvatarService.setClients(List.of(
                new ThrowingClient("github.com", "api.github.com",
                        new RateLimitException(300))
        ));

        BufferedImage result = AvatarService.getAvatar(
                "test@example.com", "testuser",
                "https://github.com/repo", null);
        assertNull(result);
        assertTrue(RateLimitTracker.isRateLimited("api.github.com"));

        BufferedImage result2 = AvatarService.getAvatar(
                "other@example.com", "otheruser",
                "https://github.com/repo", null);
        assertNull(result2);
    }

    @Test
    void rateLimitedProviderIsSkippedOnSubsequentRequests() {
        RateLimitTracker.recordRateLimit("api.github.com", 300);
        BufferedImage img = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        AvatarService.setClients(List.of(
                new SuccessClient("github.com", "api.github.com", img)
        ));

        BufferedImage result = AvatarService.getAvatar(
                "test@example.com", "testuser",
                "https://github.com/repo", null);
        assertNull(result);
    }

    @Test
    void nonRateLimitedProviderStillWorks() {
        BufferedImage img = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        AvatarService.setClients(List.of(
                new SuccessClient("github.com", "api.github.com", img)
        ));

        BufferedImage result = AvatarService.getAvatar(
                "test@example.com", "testuser",
                "https://github.com/repo", null);
        assertNotNull(result);
        assertSame(img, result);
    }

    @Test
    void clearCacheAlsoClearsRateLimits() {
        RateLimitTracker.recordRateLimit("api.github.com", 300);
        assertTrue(RateLimitTracker.isRateLimited("api.github.com"));
        AvatarService.clearCache();
        assertFalse(RateLimitTracker.isRateLimited("api.github.com"));
    }

    @Test
    void fallbackProviderUsedWhenPrimaryIsRateLimited() {
        RateLimitTracker.recordRateLimit("api.github.com", 300);
        BufferedImage img = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        AvatarService.setClients(List.of(
                new SuccessClient("github.com", "api.github.com", img),
                new UniversalFallbackClient("www.gravatar.com", img)
        ));

        BufferedImage result = AvatarService.getAvatar(
                "test@example.com", "testuser",
                "https://github.com/repo", null);
        assertNotNull(result);
        assertSame(img, result);
    }

    @Test
    void rateLimitExceptionRecordsCorrectHost() {
        AvatarService.setClients(List.of(
                new ThrowingClient("gitlab.myco.com", "gitlab.myco.com",
                        new RateLimitException(60))
        ));

        AvatarService.getAvatar(
                "test@example.com", "testuser",
                "https://gitlab.myco.com/repo", null);
        assertTrue(RateLimitTracker.isRateLimited("gitlab.myco.com"));
    }

    @Test
    void negativeResultNotCachedWhenRateLimited() {
        AvatarService.setClients(List.of(
                new ThrowingClient("github.com", "api.github.com",
                        new RateLimitException(0))
        ));

        AvatarService.getAvatar(
                "test@example.com", "testuser",
                "https://github.com/repo", null);

        RateLimitTracker.clear();

        BufferedImage img = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        AvatarService.setClients(List.of(
                new SuccessClient("github.com", "api.github.com", img)
        ));

        BufferedImage result = AvatarService.getAvatar(
                "test@example.com", "testuser",
                "https://github.com/repo", null);
        assertNotNull(result);
    }
}
