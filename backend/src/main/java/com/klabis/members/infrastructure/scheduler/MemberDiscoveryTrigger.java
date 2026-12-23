package com.klabis.members.infrastructure.scheduler;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.members.application.MemberDiscoveryPort;

@OrisIntegrationComponent
class MemberDiscoveryTrigger {

    private final MemberDiscoveryPort discoveryPort;

    MemberDiscoveryTrigger(MemberDiscoveryPort discoveryPort) {
        this.discoveryPort = discoveryPort;
    }

    @ScheduledJob(id = "member-discovery", cron = "${klabis.members.oris-discovery-cron}",
            runAfterStart = "PT10S")
    void discoverNewMembers() {
        discoveryPort.discoverNewMembers();
    }
}
