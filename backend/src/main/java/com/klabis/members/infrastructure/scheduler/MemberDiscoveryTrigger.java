package com.klabis.members.infrastructure.scheduler;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.members.application.MemberDiscoveryPort;
import org.springframework.scheduling.annotation.Scheduled;

@OrisIntegrationComponent
class MemberDiscoveryTrigger {

    private final MemberDiscoveryPort discoveryPort;

    MemberDiscoveryTrigger(MemberDiscoveryPort discoveryPort) {
        this.discoveryPort = discoveryPort;
    }

    @Scheduled(initialDelayString = "PT10S")
    void onStartup() {
        discoveryPort.discoverNewMembers();
    }

    @Scheduled(cron = "${klabis.members.oris-discovery-cron}")
    void discoverNewMembers() {
        discoveryPort.discoverNewMembers();
    }
}
