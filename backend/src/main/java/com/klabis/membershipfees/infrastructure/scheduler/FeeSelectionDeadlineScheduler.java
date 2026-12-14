package com.klabis.membershipfees.infrastructure.scheduler;

import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.membershipfees.application.FeeYearLifecyclePort;
import io.micrometer.observation.annotation.Observed;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;

@Service
class FeeSelectionDeadlineScheduler {

    private final FeeYearLifecyclePort feeYearLifecyclePort;

    FeeSelectionDeadlineScheduler(FeeYearLifecyclePort feeYearLifecyclePort) {
        this.feeYearLifecyclePort = feeYearLifecyclePort;
    }

    @Observed(name = "klabis.job", contextualName = "FeeSelectionDeadlineScheduler.processMissedSelections")
    @Scheduled(cron = "0 0 3 * * *")
    void processMissedSelections() {
        feeYearLifecyclePort.processCampaignEnd();
    }

    // Synchronous on purpose: the shifted day is processed before the time-travel request answers (tm-03 D3).
    @EventListener(ApplicationTimeAdvanced.class)
    void on() {
        feeYearLifecyclePort.processCampaignEnd();
    }
}
