package com.klabis.events.infrastructure.scheduler;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.events.application.DisciplineDiscoveryPort;

@OrisIntegrationComponent
class DisciplineDiscoveryTrigger {

    private final DisciplineDiscoveryPort discoveryPort;

    DisciplineDiscoveryTrigger(DisciplineDiscoveryPort discoveryPort) {
        this.discoveryPort = discoveryPort;
    }

    @ScheduledJob(id = "discipline-discovery", cron = "${klabis.disciplines.discovery-cron}",
            runAfterStart = "PT10S")
    void discoverNewDisciplines() {
        discoveryPort.discoverNewDisciplines();
    }
}
