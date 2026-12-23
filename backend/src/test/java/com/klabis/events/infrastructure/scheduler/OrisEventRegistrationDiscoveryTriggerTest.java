package com.klabis.events.infrastructure.scheduler;

import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.events.application.OrisEventRegistrationDiscoveryPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrisEventRegistrationDiscoveryTrigger")
class OrisEventRegistrationDiscoveryTriggerTest {

    @Mock
    private OrisEventRegistrationDiscoveryPort discoveryPort;

    @Test
    @DisplayName("should delegate to OrisEventRegistrationDiscoveryPort.discoverForAllEvents()")
    void shouldDelegateToPort() {
        new OrisEventRegistrationDiscoveryTrigger(discoveryPort).discover();

        verify(discoveryPort).discoverForAllEvents();
    }

    @Test
    @DisplayName("is the scheduled job 'event-registration-discovery' with a configurable schedule and a run after start")
    void isScheduledJobWithConfigurableSchedule() throws NoSuchMethodException {
        ScheduledJob job = OrisEventRegistrationDiscoveryTrigger.class.getDeclaredMethod("discover")
                .getAnnotation(ScheduledJob.class);

        assertThat(job.id()).isEqualTo("event-registration-discovery");
        assertThat(job.cron()).isEqualTo("${klabis.events.oris-entries-discovery-cron}");
        assertThat(job.runAfterStart()).isEqualTo("PT30S");
    }
}
