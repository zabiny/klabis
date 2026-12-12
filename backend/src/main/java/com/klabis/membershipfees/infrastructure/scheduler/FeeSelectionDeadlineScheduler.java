package com.klabis.membershipfees.infrastructure.scheduler;

import com.klabis.membershipfees.application.FeeYearLifecyclePort;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.scheduling.annotation.Scheduled;

@Service
class FeeSelectionDeadlineScheduler {

    private final FeeYearLifecyclePort feeYearLifecyclePort;

    FeeSelectionDeadlineScheduler(FeeYearLifecyclePort feeYearLifecyclePort) {
        this.feeYearLifecyclePort = feeYearLifecyclePort;
    }

    @Scheduled(cron = "0 0 3 * * *")
    void processMissedSelections() {
        feeYearLifecyclePort.processCampaignEnd();
    }
}
