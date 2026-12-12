package com.klabis.membershipfees.infrastructure.scheduler;

import com.klabis.membershipfees.application.FeeYearLifecyclePort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("FeeSelectionDeadlineScheduler")
class FeeSelectionDeadlineSchedulerTest {

    @Mock
    private FeeYearLifecyclePort feeYearLifecyclePort;

    @Test
    @DisplayName("should run the job when application time advances")
    void shouldRunOnTimeAdvanced() {
        new FeeSelectionDeadlineScheduler(feeYearLifecyclePort)
                .on();

        verify(feeYearLifecyclePort).processCampaignEnd();
    }
}
