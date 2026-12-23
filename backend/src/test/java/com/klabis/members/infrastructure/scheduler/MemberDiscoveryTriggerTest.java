package com.klabis.members.infrastructure.scheduler;

import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.members.application.MemberDiscoveryPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("MemberDiscoveryTrigger")
class MemberDiscoveryTriggerTest {

    @Mock
    private MemberDiscoveryPort discoveryPort;

    @Test
    @DisplayName("should delegate to MemberDiscoveryPort.discoverNewMembers()")
    void shouldDelegateToPort() {
        new MemberDiscoveryTrigger(discoveryPort).discoverNewMembers();

        verify(discoveryPort).discoverNewMembers();
    }

    @Test
    @DisplayName("is the scheduled job 'member-discovery' with a configurable schedule and a run after start")
    void isScheduledJobWithConfigurableSchedule() throws NoSuchMethodException {
        ScheduledJob job = MemberDiscoveryTrigger.class.getDeclaredMethod("discoverNewMembers")
                .getAnnotation(ScheduledJob.class);

        assertThat(job.id()).isEqualTo("member-discovery");
        assertThat(job.cron()).isEqualTo("${klabis.members.oris-discovery-cron}");
        assertThat(job.runAfterStart()).isEqualTo("PT10S");
    }
}
