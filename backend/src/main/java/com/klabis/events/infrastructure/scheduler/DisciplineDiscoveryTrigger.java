package com.klabis.events.infrastructure.scheduler;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.events.application.DisciplineDiscoveryPort;
import io.micrometer.observation.annotation.Observed;
import org.springframework.scheduling.annotation.Scheduled;

@OrisIntegrationComponent
class DisciplineDiscoveryTrigger {

    private final DisciplineDiscoveryPort discoveryPort;

    DisciplineDiscoveryTrigger(DisciplineDiscoveryPort discoveryPort) {
        this.discoveryPort = discoveryPort;
    }

    @Observed(name = "klabis.job", contextualName = "DisciplineDiscoveryTrigger.onStartup")
    @Scheduled(initialDelayString = "PT10S")
    void onStartup() {
        discoveryPort.discoverNewDisciplines();
    }

    @Observed(name = "klabis.job", contextualName = "DisciplineDiscoveryTrigger.discoverNewDisciplines")
    @Scheduled(cron = "${klabis.disciplines.discovery-cron}")
    void discoverNewDisciplines() {
        discoveryPort.discoverNewDisciplines();
    }
}
