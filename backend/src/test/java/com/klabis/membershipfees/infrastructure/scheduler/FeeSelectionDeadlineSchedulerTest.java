package com.klabis.membershipfees.infrastructure.scheduler;

import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.common.timetravel.domain.TimeOffset;
import com.klabis.membershipfees.application.FeeYearLifecyclePort;
import com.klabis.common.scheduling.ScheduledJob;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("FeeSelectionDeadlineScheduler")
class FeeSelectionDeadlineSchedulerTest {

    @Mock
    private FeeYearLifecyclePort feeYearLifecyclePort;

    @Test
    @DisplayName("should run the job when application time advances")
    void shouldRunOnTimeAdvanced() {
        new ApplicationContextRunner()
                .withBean(FeeYearLifecyclePort.class, () -> feeYearLifecyclePort)
                .withUserConfiguration(FeeSelectionDeadlineScheduler.class)
                .run(context -> {
                    context.publishEvent(new ApplicationTimeAdvanced(LocalDate.of(2026, 4, 1), new TimeOffset(1)));

                    verify(feeYearLifecyclePort).processCampaignEnd();
                });
    }

    @Test
    @DisplayName("is the scheduled job 'fee-selection-deadline' with a configurable schedule")
    void isScheduledJobWithConfigurableSchedule() throws NoSuchMethodException {
        ScheduledJob job = FeeSelectionDeadlineScheduler.class.getDeclaredMethod("processMissedSelections")
                .getAnnotation(ScheduledJob.class);

        assertThat(job.id()).isEqualTo("fee-selection-deadline");
        assertThat(job.cron()).isEqualTo("${klabis.membership-fees.selection-deadline-cron}");
    }
}
