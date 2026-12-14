package com.klabis.events.infrastructure.scheduler;

import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.events.application.EventManagementPort;
import io.micrometer.observation.annotation.Observed;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.context.event.EventListener;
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

    @Observed(name = "klabis.job", contextualName = "EventCompletionScheduler.completeExpiredEvents")
    @Scheduled(cron = "0 0 2 * * *")
    void completeExpiredEvents() {
        eventManagementPort.finishExpiredActiveEvents();
    }

    // Synchronous on purpose: the shifted day is processed before the time-travel request answers (tm-03 D3).
    @EventListener(ApplicationTimeAdvanced.class)
    void on() {
        eventManagementPort.finishExpiredActiveEvents();
    }
}
