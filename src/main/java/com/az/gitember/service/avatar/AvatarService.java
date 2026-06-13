package com.az.gitember.service.avatar;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Orchestrates avatar retrieval across multiple {@link AvatarClient}
 * implementations and caches the results in memory.
 *
 * <p>Resolution order for a given remote URL:</p>
 * <ol>
 *   <li>{@link GitHubAvatarClient}       — for {@code github.com} remotes</li>
 *   <li>{@link GitLabAvatarClient}       — for {@code gitlab.*} remotes</li>
 *   <li>{@link BitbucketAvatarClient}    — for {@code bitbucket.org} remotes</li>
 *   <li>{@link AzureDevOpsAvatarClient}  — for {@code dev.azure.com} / {@code visualstudio.com} remotes</li>
 *   <li>{@link GravatarClient}           — universal fallback (any remote)</li>
 * </ol>
 *
 * <p>Each client's {@link AvatarClient#supports} gate ensures that only
 * the appropriate clients are tried for a given repository. {@link GravatarClient}
 * always returns {@code true} from {@code supports}, acting as a final fallback.</p>
 *
 * <p>A failed lookup ({@code null}) is cached so that the same author is not
 * queried again during the session. Call {@link #clearCache()} when switching
 * repositories.</p>
 */
public final class AvatarService {

    private static final Logger log = Logger.getLogger(AvatarService.class.getName());

    private static final List<AvatarClient> DEFAULT_CLIENTS = List.of(
            new GitHubAvatarClient(),
            new GitLabAvatarClient(),
            new BitbucketAvatarClient(),
            new AzureDevOpsAvatarClient(),
            new GravatarClient()
    );

    private static volatile List<AvatarClient> clients = DEFAULT_CLIENTS;

    private static final Map<String, Optional<BufferedImage>> CACHE =
            new ConcurrentHashMap<>();

    private AvatarService() {}

    static void setClients(List<AvatarClient> testClients) {
        clients = testClients != null ? testClients : DEFAULT_CLIENTS;
    }

    static void resetClients() {
        clients = DEFAULT_CLIENTS;
    }

    // ── public API ────────────────────────────────────────────────────────

    public static BufferedImage getAvatar(String email,
                                          String authorName,
                                          String remoteUrl,
                                          String accessToken) {
        String cacheKey = cacheKey(email, authorName);
        if (cacheKey == null) return null;

        Optional<BufferedImage> cached = CACHE.get(cacheKey);
        if (cached != null) return cached.orElse(null);

        boolean anyRateLimited = false;

        for (AvatarClient client : clients) {
            if (!client.supports(remoteUrl)) continue;

            String host = client.getApiHost(remoteUrl);
            if (host != null && RateLimitTracker.isRateLimited(host)) {
                log.log(Level.FINE,
                        "Skipping {0}; host {1} is rate-limited",
                        new Object[]{client.getClass().getSimpleName(), host});
                anyRateLimited = true;
                continue;
            }

            try {
                BufferedImage img = client.fetchAvatar(email, authorName, remoteUrl, accessToken);
                if (img != null) {
                    CACHE.put(cacheKey, Optional.of(img));
                    return img;
                }
            } catch (RateLimitException rle) {
                String limitedHost = host != null ? host : "unknown";
                RateLimitTracker.recordRateLimit(limitedHost, rle.getRetryAfterSeconds());
                anyRateLimited = true;
                log.log(Level.WARNING,
                        "Rate limit hit on {0} via {1}; retry after {2}s",
                        new Object[]{limitedHost, client.getClass().getSimpleName(),
                                rle.getRetryAfterSeconds()});
            } catch (Exception e) {
                log.log(Level.FINE,
                        "Avatar client " + client.getClass().getSimpleName() + " failed", e);
            }
        }

        if (!anyRateLimited) {
            CACHE.put(cacheKey, Optional.empty());
        }
        return null;
    }

    public static void clearCache() {
        CACHE.clear();
        RateLimitTracker.clear();
    }

    // ── private helpers ───────────────────────────────────────────────────

    private static String cacheKey(String email, String authorName) {
        if (email != null && !email.isBlank()) return email.trim().toLowerCase();
        if (authorName != null && !authorName.isBlank()) return authorName.trim().toLowerCase();
        return null;
    }
}
