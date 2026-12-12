package com.klabis.members.infrastructure.scheduler;

import com.klabis.members.application.MemberAgeOutPort;
import org.jmolecules.ddd.annotation.Service;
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
}
