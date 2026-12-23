package com.klabis.events.infrastructure.scheduler;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.events.application.OrisEventRegistrationDiscoveryPort;

@OrisIntegrationComponent
class OrisEventRegistrationDiscoveryTrigger {

    private final OrisEventRegistrationDiscoveryPort discoveryPort;

    OrisEventRegistrationDiscoveryTrigger(OrisEventRegistrationDiscoveryPort discoveryPort) {
        this.discoveryPort = discoveryPort;
    }

    @ScheduledJob(id = "event-registration-discovery", cron = "${klabis.events.oris-entries-discovery-cron}",
            runAfterStart = "PT30S")
    void discover() {
        discoveryPort.discoverForAllEvents();
    }
}
