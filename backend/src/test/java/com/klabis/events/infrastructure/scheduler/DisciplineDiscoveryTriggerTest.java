package com.klabis.events.infrastructure.scheduler;

import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.events.application.DisciplineDiscoveryPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("DisciplineDiscoveryTrigger")
class DisciplineDiscoveryTriggerTest {

    @Mock
    private DisciplineDiscoveryPort discoveryPort;

    @Test
    @DisplayName("should delegate to DisciplineDiscoveryPort.discoverNewDisciplines()")
    void shouldDelegateToPort() {
        new DisciplineDiscoveryTrigger(discoveryPort).discoverNewDisciplines();

        verify(discoveryPort).discoverNewDisciplines();
    }

    @Test
    @DisplayName("is the scheduled job 'discipline-discovery' with a configurable schedule and a run after start")
    void isScheduledJobWithConfigurableSchedule() throws NoSuchMethodException {
        ScheduledJob job = DisciplineDiscoveryTrigger.class.getDeclaredMethod("discoverNewDisciplines")
                .getAnnotation(ScheduledJob.class);

        assertThat(job.id()).isEqualTo("discipline-discovery");
        assertThat(job.cron()).isEqualTo("${klabis.disciplines.discovery-cron}");
        assertThat(job.runAfterStart()).isEqualTo("PT10S");
    }
}
