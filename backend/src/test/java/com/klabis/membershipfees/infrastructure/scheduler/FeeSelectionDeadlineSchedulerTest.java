package com.klabis.membershipfees.infrastructure.scheduler;

import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.common.timetravel.domain.TimeOffset;
import com.klabis.membershipfees.application.FeeYearLifecyclePort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.LocalDate;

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
}
