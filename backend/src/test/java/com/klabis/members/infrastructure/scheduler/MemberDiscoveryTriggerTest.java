package com.klabis.members.infrastructure.scheduler;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MemberDiscoveryTrigger")
class MemberDiscoveryTriggerTest {

    @Test
    @DisplayName("discoverNewMembers is scheduled off klabis.members.oris-discovery-cron, not klabis.sync's cron properties")
    void scheduledOffOwnCronProperty() throws NoSuchMethodException {
        Scheduled scheduled = MemberDiscoveryTrigger.class
                .getDeclaredMethod("discoverNewMembers")
                .getAnnotation(Scheduled.class);

        assertThat(scheduled).isNotNull();
        assertThat(scheduled.cron()).isEqualTo("${klabis.members.oris-discovery-cron}");
    }
}
