package com.klabis.members.infrastructure.scheduler;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.members.application.MemberDiscoveryPort;
import io.micrometer.observation.annotation.Observed;
import org.springframework.scheduling.annotation.Scheduled;

@OrisIntegrationComponent
class MemberDiscoveryTrigger {

    private final MemberDiscoveryPort discoveryPort;

    MemberDiscoveryTrigger(MemberDiscoveryPort discoveryPort) {
        this.discoveryPort = discoveryPort;
    }

    @Observed(name = "klabis.job", contextualName = "MemberDiscoveryTrigger.onStartup")
    @Scheduled(initialDelayString = "PT10S")
    void onStartup() {
        discoveryPort.discoverNewMembers();
    }

    @Observed(name = "klabis.job", contextualName = "MemberDiscoveryTrigger.discoverNewMembers")
    @Scheduled(cron = "${klabis.members.oris-discovery-cron}")
    void discoverNewMembers() {
        discoveryPort.discoverNewMembers();
    }
}
