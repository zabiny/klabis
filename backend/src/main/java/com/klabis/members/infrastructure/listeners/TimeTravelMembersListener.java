package com.klabis.members.infrastructure.listeners;

import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.members.application.MemberAgeOutPort;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Deliberately synchronous: the shifted day must be fully processed before the time-travel request is answered.
 */
@Component
@Profile("time-travel")
class TimeTravelMembersListener {

    private final MemberAgeOutPort memberAgeOutPort;

    TimeTravelMembersListener(MemberAgeOutPort memberAgeOutPort) {
        this.memberAgeOutPort = memberAgeOutPort;
    }

    @EventListener
    void on(ApplicationTimeAdvanced event) {
        memberAgeOutPort.processMembersComingOfAge();
    }
}
