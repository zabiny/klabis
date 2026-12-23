package com.klabis.members.infrastructure.scheduler;

import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.members.application.MemberAgeOutPort;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.context.event.EventListener;

@Service
class MinorAgeOutJob {

    private final MemberAgeOutPort memberAgeOutPort;

    MinorAgeOutJob(MemberAgeOutPort memberAgeOutPort) {
        this.memberAgeOutPort = memberAgeOutPort;
    }

    @ScheduledJob(id = "minor-age-out", cron = "${klabis.members.age-out-cron}")
    void processMembersComingOfAge() {
        memberAgeOutPort.processMembersComingOfAge();
    }

    // Synchronous on purpose: the shifted day is processed before the time-travel request answers (tm-03 D3).
    @EventListener(ApplicationTimeAdvanced.class)
    void on() {
        memberAgeOutPort.processMembersComingOfAge();
    }
}
