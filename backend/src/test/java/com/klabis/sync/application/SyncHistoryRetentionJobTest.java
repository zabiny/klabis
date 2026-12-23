package com.klabis.sync.application;

import com.klabis.common.scheduling.application.RunTrigger;
import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.common.scheduling.application.ScheduledJobExecutor;
import com.klabis.sync.SyncRecordId;
import com.klabis.sync.domain.*;
import com.klabis.sync.fixtures.FixedClockTestSupport;
import com.klabis.sync.fixtures.MutableClock;
import com.klabis.sync.fixtures.TestAdapterConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

/**
 * Tests the history retention cleanup job (tasks.md 5.5): deletes {@code sync_attempt}
 * rows older than {@code history-retention}, never touches {@code sync_record}, and
 * leaves the record's last-successful-sync information intact.
 */
@KlabisModuleTest
@CleanupTestData
@Import({TestApplicationConfiguration.class, TestAdapterConfiguration.class})
@DisplayName("SyncHistoryRetentionJob")
class SyncHistoryRetentionJobTest {

    private static final Instant NOW = FixedClockTestSupport.FIXED_NOW;

    /**
     * Replaces the production {@code java.time.Clock} bean (the one
     * {@link SyncHistoryRetentionJob} reads its cut-off from) with a fixed clock at
     * {@link FixedClockTestSupport#FIXED_NOW}, so the appended attempt rows below age
     * relative to a known instant rather than the wall clock. {@code enforceOverride} makes a
     * missing production bean a hard failure.
     */
    @TestBean(methodName = "com.klabis.sync.fixtures.FixedClockTestSupport#fixedClock", enforceOverride = true)
    private Clock clock;

    @Autowired
    private SyncHistoryRetentionJob job;

    @Autowired
    private ScheduledJobExecutor scheduledJobExecutor;

    @Autowired
    private SyncRecordRepository syncRecordRepository;

    @MockitoSpyBean
    private SyncAttemptRepository syncAttemptRepository;

    @Autowired
    private SyncProjectionHasher hasher;

    /**
     * The clock is shared with {@code SyncSchedulerTest} through the cached context, which
     * advances it — pin it back so the cut-off is computed from {@link #NOW}.
     */
    @BeforeEach
    void resetClock() {
        ((MutableClock) clock).setInstant(NOW);
    }

    @Test
    @DisplayName("removes only expired attempt rows, leaves sync_record and its last-success info intact")
    void removesOnlyExpiredAttempts() {
        SyncRecord record = SyncRecord.enroll(SyncRecordId.newId(),
                new SyncTarget(SyncEntityType.EVENT, "retention-1"), new ExternalReference(ExternalSystem.ORIS, "8900"));
        SyncSnapshot agreed = SyncSnapshot.of(new com.klabis.sync.fixtures.TestSyncProjection("Sprint", "Brno"), hasher);
        record.recordSuccess(SyncDirection.INWARD, agreed, agreed, NOW);
        SyncRecord saved = syncRecordRepository.save(record);
        Instant lastSuccess = saved.getLastSuccessfulSyncAt();

        appendAttemptStartedAt(saved.getId(), NOW.minus(40, ChronoUnit.DAYS));
        appendAttemptStartedAt(saved.getId(), NOW.minus(1, ChronoUnit.DAYS));

        int deleted = job.cleanupExpiredAttempts();

        assertThat(deleted).isEqualTo(1);
        List<SyncAttempt> remaining = syncAttemptRepository.findByRecordIdOrderByStartedAtDesc(saved.getId());
        assertThat(remaining).hasSize(1);

        // H2's TIMESTAMP column rounds sub-millisecond precision on write rather than
        // truncating it, so comparing at microsecond precision can still differ by 1µs
        // on a rounding boundary — millisecond precision is comfortably coarser than
        // any such rounding and is all this assertion needs (the value round-tripped,
        // not any particular sub-millisecond digit).
        SyncRecord stillThere = syncRecordRepository.findById(saved.getId()).orElseThrow();
        assertThat(stillThere.getLastSuccessfulSyncAt().truncatedTo(ChronoUnit.MILLIS))
                .isEqualTo(lastSuccess.truncatedTo(ChronoUnit.MILLIS));
    }

    @Test
    @DisplayName("is the scheduled job 'sync-history-retention' with a configurable schedule")
    void isScheduledJobWithConfigurableSchedule() throws NoSuchMethodException {
        ScheduledJob scheduledJob = SyncHistoryRetentionJob.class.getDeclaredMethod("cleanupExpiredAttempts")
                .getAnnotation(ScheduledJob.class);

        assertThat(scheduledJob.id()).isEqualTo("sync-history-retention");
        assertThat(scheduledJob.cron()).isEqualTo("${klabis.sync.history-retention-cron}");
    }

    @Test
    @DisplayName("deletes in a transaction when the job is run by the scheduler")
    void deletesInTransactionWhenRunByScheduler() {
        AtomicReference<Boolean> inTransaction = new AtomicReference<>();
        doAnswer(invocation -> {
            inTransaction.set(TransactionSynchronizationManager.isActualTransactionActive());
            return 0;
        }).when(syncAttemptRepository).deleteAttemptsStartedBefore(any());

        scheduledJobExecutor.execute("sync-history-retention", RunTrigger.SCHEDULE);

        assertThat(inTransaction).hasValue(true);
    }

    @Test
    @DisplayName("passes a failure on, so that the job run is recorded as failed")
    void propagatesFailure() {
        doThrow(new IllegalStateException("db down"))
                .when(syncAttemptRepository).deleteAttemptsStartedBefore(any());

        assertThatThrownBy(() -> job.cleanupExpiredAttempts())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("db down");
    }

    private void appendAttemptStartedAt(SyncRecordId recordId, Instant startedAt) {
        syncAttemptRepository.save(SyncAttempt.record(
                recordId, startedAt, SyncTriggerKind.SCHEDULED, null, SyncOutcome.SUCCESS,
                SyncHash.of("h"), SyncHash.of("h"), null, null));
    }
}
