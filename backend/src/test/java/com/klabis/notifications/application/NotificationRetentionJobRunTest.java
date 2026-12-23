package com.klabis.notifications.application;

import com.klabis.common.scheduling.application.RunTrigger;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.email.EmailService;
import com.klabis.common.scheduling.application.ScheduledJobExecutor;
import com.klabis.events.application.EventDataProvider;
import com.klabis.members.LegalGuardians;
import com.klabis.members.Members;
import com.klabis.notifications.TestNotificationConfiguration;
import com.klabis.notifications.domain.NotificationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@KlabisModuleTest(module = "notifications")
@Import({TestApplicationConfiguration.class, TestNotificationConfiguration.class})
@DisplayName("NotificationRetentionJob run by the scheduler")
class NotificationRetentionJobRunTest {

    @MockitoBean
    private EventDataProvider eventDataProvider;
    @MockitoBean
    private Members members;
    @MockitoBean
    private LegalGuardians legalGuardians;
    @MockitoBean
    private EmailService emailService;
    @MockitoBean
    private PushNotifications pushNotifications;
    @MockitoSpyBean
    private NotificationRepository notificationRepository;

    @Autowired
    private ScheduledJobExecutor scheduledJobExecutor;

    @Test
    @DisplayName("deletes in a transaction")
    void deletesInTransaction() {
        AtomicReference<Boolean> inTransaction = new AtomicReference<>();
        doAnswer(invocation -> {
            inTransaction.set(TransactionSynchronizationManager.isActualTransactionActive());
            return 0;
        }).when(notificationRepository).deleteOccurredBefore(any());

        scheduledJobExecutor.execute("notification-retention", RunTrigger.SCHEDULE);

        assertThat(inTransaction).hasValue(true);
    }
}
