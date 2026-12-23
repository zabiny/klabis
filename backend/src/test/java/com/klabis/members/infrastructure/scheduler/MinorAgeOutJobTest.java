package com.klabis.members.infrastructure.scheduler;

import com.klabis.members.application.MemberAgeOutPort;
import com.klabis.common.scheduling.ScheduledJob;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("MinorAgeOutJob")
class MinorAgeOutJobTest {

    @Mock
    private MemberAgeOutPort memberAgeOutPort;

    @Test
    @DisplayName("should delegate to MemberAgeOutPort")
    void shouldDelegateToPort() {
        new MinorAgeOutJob(memberAgeOutPort).processMembersComingOfAge();

        verify(memberAgeOutPort).processMembersComingOfAge();
    }

    @Test
    @DisplayName("should run the job when application time advances")
    void shouldRunOnTimeAdvanced() {
        new MinorAgeOutJob(memberAgeOutPort).on();

        verify(memberAgeOutPort).processMembersComingOfAge();
    }

    @Test
    @DisplayName("is the scheduled job 'minor-age-out' with a configurable schedule")
    void isScheduledJobWithConfigurableSchedule() throws NoSuchMethodException {
        ScheduledJob job = MinorAgeOutJob.class.getDeclaredMethod("processMembersComingOfAge")
                .getAnnotation(ScheduledJob.class);

        assertThat(job.id()).isEqualTo("minor-age-out");
        assertThat(job.cron()).isEqualTo("${klabis.members.age-out-cron}");
    }
}
