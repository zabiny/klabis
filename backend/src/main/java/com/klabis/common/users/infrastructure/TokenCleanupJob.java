package com.klabis.common.users.infrastructure;

import com.klabis.common.users.application.PasswordSetupService;
import io.micrometer.observation.annotation.Observed;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled job to clean up expired password setup tokens.
 *
 * <p>Runs daily at midnight to delete expired tokens from the database.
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
     * Scheduled cleanup task that runs daily at midnight (cron {@code 0 0 0 * * *}).
     *
     * @return the number of deleted tokens
     */
    @Observed(name = "klabis.job", contextualName = "TokenCleanupJob.cleanupExpiredTokens")
    @Scheduled(cron = "0 0 0 * * *")
    public int cleanupExpiredTokens() {
        return passwordSetupService.cleanupExpiredTokens();
    }
}
