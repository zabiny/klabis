package com.klabis.events.infrastructure.scheduler;

import com.klabis.events.application.EventManagementPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("EventCompletionScheduler")
class EventCompletionSchedulerTest {

    private static final LocalDate TODAY = LocalDate.of(2025, 2, 1);

    @Mock
    private EventManagementPort eventManagementPort;

    private EventCompletionScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new EventCompletionScheduler(eventManagementPort,
                Clock.fixed(Instant.parse("2025-02-01T23:30:00Z"), ZoneOffset.UTC));
    }

    @Test
    @DisplayName("should delegate to EventManagementPort.finishExpiredActiveEvents() with given date")
    void shouldDelegateToPortWithGivenDate() {
        LocalDate date = LocalDate.of(2025, 3, 15);

        scheduler.completeExpiredEvents(date);

        verify(eventManagementPort).finishExpiredActiveEvents(date);
    }

    @Test
    @DisplayName("should delegate to EventManagementPort.finishExpiredActiveEvents() with the clock's date when called without parameters")
    void shouldDelegateToPortWithClockDate() {
        scheduler.completeExpiredEvents();

        verify(eventManagementPort).finishExpiredActiveEvents(TODAY);
    }
}
