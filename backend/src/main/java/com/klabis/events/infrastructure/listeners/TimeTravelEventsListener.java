package com.klabis.events.infrastructure.listeners;

import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.events.application.EventManagementPort;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Deliberately synchronous: the shifted day must be fully processed before the time-travel request is answered.
 */
@Component
@Profile("time-travel")
class TimeTravelEventsListener {

    private final EventManagementPort eventManagementPort;

    TimeTravelEventsListener(EventManagementPort eventManagementPort) {
        this.eventManagementPort = eventManagementPort;
    }

    @EventListener
    void on(ApplicationTimeAdvanced event) {
        eventManagementPort.finishExpiredActiveEvents();
    }
}
