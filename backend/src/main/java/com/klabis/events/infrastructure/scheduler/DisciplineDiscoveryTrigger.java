package com.klabis.events.infrastructure.scheduler;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.events.application.DisciplineDiscoveryPort;
import org.springframework.scheduling.annotation.Scheduled;

@OrisIntegrationComponent
class DisciplineDiscoveryTrigger {

    private final DisciplineDiscoveryPort discoveryPort;

    DisciplineDiscoveryTrigger(DisciplineDiscoveryPort discoveryPort) {
        this.discoveryPort = discoveryPort;
    }

    @Scheduled(initialDelayString = "PT10S")
    void onStartup() {
        discoveryPort.discoverNewDisciplines();
    }

    @Scheduled(cron = "${klabis.disciplines.discovery-cron}")
    void discoverNewDisciplines() {
        discoveryPort.discoverNewDisciplines();
    }
}
