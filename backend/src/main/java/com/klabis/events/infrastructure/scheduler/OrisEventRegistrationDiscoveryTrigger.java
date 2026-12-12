package com.klabis.events.infrastructure.scheduler;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.events.application.OrisEventRegistrationDiscoveryPort;
import org.springframework.scheduling.annotation.Scheduled;

@OrisIntegrationComponent
class OrisEventRegistrationDiscoveryTrigger {

    private final OrisEventRegistrationDiscoveryPort discoveryPort;

    OrisEventRegistrationDiscoveryTrigger(OrisEventRegistrationDiscoveryPort discoveryPort) {
        this.discoveryPort = discoveryPort;
    }

    @Scheduled(initialDelayString = "PT30S")
    void onStartup() {
        discoveryPort.discoverForAllEvents();
    }

    @Scheduled(cron = "${klabis.events.oris-entries-discovery-cron}")
    void discover() {
        discoveryPort.discoverForAllEvents();
    }
}
