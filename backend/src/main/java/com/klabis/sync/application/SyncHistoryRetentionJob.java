package com.klabis.sync.application;

import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.sync.domain.SyncAttemptRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/**
 * Prunes {@code sync_attempt} rows older than {@code history-retention} (design.md
 * D19). Never deletes {@code sync_record} rows — the record's own
 * {@code last_successful_sync_at} carries the information a caller needs after its
 * attempt history has been pruned. Modeled on
 * {@link com.klabis.common.users.infrastructure.TokenCleanupJob}.
 */
@Component
class SyncHistoryRetentionJob {

    private static final Logger log = LoggerFactory.getLogger(SyncHistoryRetentionJob.class);

    private final SyncAttemptRepository syncAttemptRepository;
    private final SyncProperties properties;
    private final Clock clock;

    SyncHistoryRetentionJob(SyncAttemptRepository syncAttemptRepository, SyncProperties properties, Clock clock) {
        this.syncAttemptRepository = syncAttemptRepository;
        this.properties = properties;
        this.clock = clock;
    }

    @ScheduledJob(id = "sync-history-retention", cron = "${klabis.sync.history-retention-cron}")
    @Transactional
    int cleanupExpiredAttempts() {
        log.info("Starting sync attempt history retention cleanup");
        Instant olderThan = clock.instant().minus(properties.getHistoryRetention());
        int deletedCount = syncAttemptRepository.deleteAttemptsStartedBefore(olderThan);
        if (deletedCount > 0) {
            log.info("Sync attempt history cleanup completed: {} attempt(s) deleted", deletedCount);
        } else {
            log.info("Sync attempt history cleanup completed: no expired attempts found");
        }
        return deletedCount;
    }
}
