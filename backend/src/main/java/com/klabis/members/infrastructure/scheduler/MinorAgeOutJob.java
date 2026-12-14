package com.klabis.members.infrastructure.scheduler;

import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.members.application.MemberAgeOutPort;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;

@Service
class MinorAgeOutJob {

    private final MemberAgeOutPort memberAgeOutPort;

    MinorAgeOutJob(MemberAgeOutPort memberAgeOutPort) {
        this.memberAgeOutPort = memberAgeOutPort;
    }

    @Scheduled(cron = "0 5 0 * * *")
    void processMembersComingOfAge() {
        memberAgeOutPort.processMembersComingOfAge();
    }

    // Synchronous on purpose: the shifted day is processed before the time-travel request answers (tm-03 D3).
    @EventListener(ApplicationTimeAdvanced.class)
    void on() {
        memberAgeOutPort.processMembersComingOfAge();
    }
}
