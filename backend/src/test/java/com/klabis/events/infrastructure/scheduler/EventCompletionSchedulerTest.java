package com.klabis.events.infrastructure.scheduler;

import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.common.timetravel.domain.TimeOffset;
import com.klabis.events.application.EventManagementPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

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
        new EventCompletionScheduler(eventManagementPort).on(new ApplicationTimeAdvanced(LocalDate.now(), TimeOffset.none()));

        verify(eventManagementPort).finishExpiredActiveEvents();
    }
}
