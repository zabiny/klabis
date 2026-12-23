package com.klabis.membershipfees.infrastructure.scheduler;

import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.membershipfees.application.FeeYearLifecyclePort;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.context.event.EventListener;

@Service
class FeeSelectionDeadlineScheduler {

    private final FeeYearLifecyclePort feeYearLifecyclePort;

    FeeSelectionDeadlineScheduler(FeeYearLifecyclePort feeYearLifecyclePort) {
        this.feeYearLifecyclePort = feeYearLifecyclePort;
    }

    @ScheduledJob(id = "fee-selection-deadline", cron = "${klabis.membership-fees.selection-deadline-cron}")
    void processMissedSelections() {
        feeYearLifecyclePort.processCampaignEnd();
    }

    // Synchronous on purpose: the shifted day is processed before the time-travel request answers (tm-03 D3).
    @EventListener(ApplicationTimeAdvanced.class)
    void on() {
        feeYearLifecyclePort.processCampaignEnd();
    }
}
