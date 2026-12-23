package com.klabis.events.infrastructure.scheduler;

import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.events.application.EventManagementPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("EventCompletionScheduler")
class EventCompletionSchedulerTest {

    @Mock
    private EventManagementPort eventManagementPort;

    @Test
    @DisplayName("should delegate to EventManagementPort.finishExpiredActiveEvents()")
    void shouldDelegateToPort() {
        new EventCompletionScheduler(eventManagementPort).completeExpiredEvents();

        verify(eventManagementPort).finishExpiredActiveEvents();
    }

    @Test
    @DisplayName("should run the job when application time advances")
    void shouldRunOnTimeAdvanced() {
        new EventCompletionScheduler(eventManagementPort).on();

        verify(eventManagementPort).finishExpiredActiveEvents();
    }

    @Test
    @DisplayName("is the scheduled job 'event-completion' with a configurable schedule")
    void isScheduledJobWithConfigurableSchedule() throws NoSuchMethodException {
        ScheduledJob job = EventCompletionScheduler.class.getDeclaredMethod("completeExpiredEvents")
                .getAnnotation(ScheduledJob.class);

        assertThat(job.id()).isEqualTo("event-completion");
        assertThat(job.cron()).isEqualTo("${klabis.events.completion-cron}");
    }
}
