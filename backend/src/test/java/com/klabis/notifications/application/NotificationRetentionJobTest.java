package com.klabis.notifications.application;

import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.notifications.domain.NotificationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationRetentionJob")
class NotificationRetentionJobTest {

    private static final Instant NOW = Instant.parse("2026-06-01T03:15:00Z");

    @Mock
    private NotificationRepository repository;

    private NotificationRetentionJob job() {
        return new NotificationRetentionJob(repository, Clock.fixed(NOW, ZoneOffset.UTC),
                new NotificationProperties("https://localhost:8443", Duration.ofDays(90)));
    }

    @Test
    @DisplayName("deletes notifications older than 90 days")
    void deletesOlderThanNinetyDays() {
        when(repository.deleteOccurredBefore(Instant.parse("2026-03-03T03:15:00Z"))).thenReturn(4);

        assertThat(job().deleteExpiredNotifications()).isEqualTo(4);
    }

    @Test
    @DisplayName("propagates a failure so the transaction rolls back and the scheduler logs it")
    void propagatesFailure() {
        when(repository.deleteOccurredBefore(org.mockito.ArgumentMatchers.any())).thenThrow(new IllegalStateException("db down"));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> job().deleteExpiredNotifications())
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("is the scheduled job 'notification-retention' with a configurable schedule")
    void isScheduledJobWithConfigurableSchedule() throws NoSuchMethodException {
        ScheduledJob job = NotificationRetentionJob.class.getDeclaredMethod("deleteExpiredNotifications")
                .getAnnotation(ScheduledJob.class);

        assertThat(job.id()).isEqualTo("notification-retention");
        assertThat(job.cron()).isEqualTo("${klabis.notifications.retention-cron}");
    }
}
