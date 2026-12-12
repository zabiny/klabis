package com.klabis.events.infrastructure.scheduler;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("DisciplineDiscoveryTrigger")
class DisciplineDiscoveryTriggerTest {

    @Test
    @DisplayName("discoverNewDisciplines is scheduled off klabis.disciplines.discovery-cron, not klabis.sync's cron properties")
    void scheduledOffOwnCronProperty() throws NoSuchMethodException {
        Scheduled scheduled = DisciplineDiscoveryTrigger.class
                .getDeclaredMethod("discoverNewDisciplines")
                .getAnnotation(Scheduled.class);

        assertThat(scheduled).isNotNull();
        assertThat(scheduled.cron()).isEqualTo("${klabis.disciplines.discovery-cron}");
    }
}
