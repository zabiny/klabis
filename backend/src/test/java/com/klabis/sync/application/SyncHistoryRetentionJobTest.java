package com.klabis.sync.application;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.scheduling.application.RunTrigger;
import com.klabis.common.scheduling.application.ScheduledJobExecutor;
import com.klabis.sync.domain.SyncAttemptRepository;
import com.klabis.sync.fixtures.TestAdapterConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@KlabisModuleTest
@CleanupTestData
@Import({TestApplicationConfiguration.class, TestAdapterConfiguration.class})
@DisplayName("SyncHistoryRetentionJob run by the scheduler")
class SyncHistoryRetentionJobTest {

    @Autowired
    private ScheduledJobExecutor scheduledJobExecutor;

    @MockitoSpyBean
    private SyncAttemptRepository syncAttemptRepository;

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
}
