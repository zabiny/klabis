package com.klabis.events.infrastructure.scheduler;

import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.events.application.EventManagementPort;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.context.event.EventListener;

/**
 * Scheduled job for automatically completing events after their event date has passed.
 * <p>
 * Runs daily (2:00 AM by default) and delegates to {@link EventManagementPort} to transition
 * ACTIVE events with past dates to FINISHED status.
 */
@Service
class EventCompletionScheduler {

    private final EventManagementPort eventManagementPort;

    EventCompletionScheduler(EventManagementPort eventManagementPort) {
        this.eventManagementPort = eventManagementPort;
    }

    @ScheduledJob(id = "event-completion", cron = "${klabis.events.completion-cron}")
    void completeExpiredEvents() {
        eventManagementPort.finishExpiredActiveEvents();
    }

    // Synchronous on purpose: the shifted day is processed before the time-travel request answers (tm-03 D3).
    @EventListener(ApplicationTimeAdvanced.class)
    void on() {
        eventManagementPort.finishExpiredActiveEvents();
    }
}
