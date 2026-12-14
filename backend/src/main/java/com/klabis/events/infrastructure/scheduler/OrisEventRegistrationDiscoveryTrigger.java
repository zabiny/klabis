package com.klabis.events.infrastructure.scheduler;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.events.application.OrisEventRegistrationDiscoveryPort;
import io.micrometer.observation.annotation.Observed;
import org.springframework.scheduling.annotation.Scheduled;

@OrisIntegrationComponent
class OrisEventRegistrationDiscoveryTrigger {

    private final OrisEventRegistrationDiscoveryPort discoveryPort;

    OrisEventRegistrationDiscoveryTrigger(OrisEventRegistrationDiscoveryPort discoveryPort) {
        this.discoveryPort = discoveryPort;
    }

    @Observed(name = "klabis.job", contextualName = "OrisEventRegistrationDiscoveryTrigger.onStartup")
    @Scheduled(initialDelayString = "PT30S")
    void onStartup() {
        discoveryPort.discoverForAllEvents();
    }

    @Observed(name = "klabis.job", contextualName = "OrisEventRegistrationDiscoveryTrigger.discover")
    @Scheduled(cron = "${klabis.events.oris-entries-discovery-cron}")
    void discover() {
        discoveryPort.discoverForAllEvents();
    }
}
