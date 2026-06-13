package com.az.gitember.service.avatar;

import java.awt.image.BufferedImage;

/**
 * Strategy interface for fetching a committer's avatar image from a specific
 * hosting provider (GitHub, GitLab, Bitbucket, Gravatar, Azure DevOps PR, …).
 *
 * <p>Implementations must be stateless and thread-safe.</p>
 */
public interface AvatarClient {

    boolean supports(String remoteUrl);

    BufferedImage fetchAvatar(String email,
                              String authorName,
                              String remoteUrl,
                              String accessToken) throws Exception;

    default String getApiHost(String remoteUrl) {
        return null;
    }
}
