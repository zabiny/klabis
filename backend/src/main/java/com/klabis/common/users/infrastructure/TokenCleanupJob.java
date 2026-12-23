package com.klabis.common.users.infrastructure;

import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.common.users.application.PasswordSetupService;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.stereotype.Component;

/**
 * Scheduled job to clean up expired password setup tokens.
 *
 * <p>Runs daily to delete expired tokens from the database.
 * This prevents the token table from growing indefinitely.
 */
@PrimaryAdapter
@Component
public class TokenCleanupJob {

    private final PasswordSetupService passwordSetupService;

    public TokenCleanupJob(PasswordSetupService passwordSetupService) {
        this.passwordSetupService = passwordSetupService;
    }

    /**
     * Scheduled cleanup task, by default at midnight ({@code klabis.users.token-cleanup-cron}).
     *
     * @return the number of deleted tokens
     */
    @ScheduledJob(id = "password-token-cleanup", cron = "${klabis.users.token-cleanup-cron}")
    public int cleanupExpiredTokens() {
        return passwordSetupService.cleanupExpiredTokens();
    }
}
