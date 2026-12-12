package com.klabis.membershipfees.infrastructure.listeners;

import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.membershipfees.application.FeeYearLifecyclePort;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Deliberately synchronous: the shifted day must be fully processed before the time-travel request is answered.
 */
@Component
@Profile("time-travel")
class TimeTravelMembershipFeesListener {

    private final FeeYearLifecyclePort feeYearLifecyclePort;

    TimeTravelMembershipFeesListener(FeeYearLifecyclePort feeYearLifecyclePort) {
        this.feeYearLifecyclePort = feeYearLifecyclePort;
    }

    @EventListener
    void on(ApplicationTimeAdvanced event) {
        feeYearLifecyclePort.processCampaignEnd();
    }
}
