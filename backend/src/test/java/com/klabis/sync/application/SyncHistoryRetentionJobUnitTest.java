package com.klabis.sync.application;

import com.klabis.sync.domain.SyncAttemptRepository;
import com.klabis.sync.fixtures.FixedClockTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("SyncHistoryRetentionJob")
class SyncHistoryRetentionJobUnitTest {

    private static final Instant NOW = FixedClockTestSupport.FIXED_NOW;

    private final SyncAttemptRepository syncAttemptRepository = mock(SyncAttemptRepository.class);
    private final SyncHistoryRetentionJob job = new SyncHistoryRetentionJob(
            syncAttemptRepository, new SyncProperties(), FixedClockTestSupport.fixedClock());

    @Test
    @DisplayName("deletes the attempts older than the history retention")
    void deletesAttemptsOlderThanRetention() {
        when(syncAttemptRepository.deleteAttemptsStartedBefore(NOW.minus(30, ChronoUnit.DAYS))).thenReturn(1);

        assertThat(job.cleanupExpiredAttempts()).isEqualTo(1);
    }

    @Test
    @DisplayName("passes a failure on, so that the job run is recorded as failed")
    void propagatesFailure() {
        when(syncAttemptRepository.deleteAttemptsStartedBefore(any()))
                .thenThrow(new IllegalStateException("db down"));

        assertThatThrownBy(job::cleanupExpiredAttempts)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("db down");
    }
}
