package com.klabis.events.infrastructure.scheduler;

import com.klabis.events.application.EventManagementPort;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Scheduled job for automatically completing events after their event date has passed.
 * <p>
 * Runs daily at 2:00 AM and delegates to {@link EventManagementPort} to transition
 * ACTIVE events with past dates to FINISHED status.
 */
@Service
class EventCompletionScheduler {

    private final EventManagementPort eventManagementPort;

    EventCompletionScheduler(EventManagementPort eventManagementPort) {
        this.eventManagementPort = eventManagementPort;
    }

    @Scheduled(cron = "0 0 2 * * *")
    void completeExpiredEvents() {
        eventManagementPort.finishExpiredActiveEvents();
    }
}
