package com.klabis.members;

import com.klabis.common.FixedApplicationClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MemberCreatedEvent")
class MemberCreatedEventTest {

    @Test
    @FixedApplicationClock("2025-06-15T10:00:00Z")
    @DisplayName("stamps occurredAt from the application clock")
    void stampsOccurredAtFromApplicationClock() {
        MemberCreatedEvent event = new MemberCreatedEvent(
                new MemberId(UUID.randomUUID()), LocalDate.of(1990, 5, 15));

        assertThat(event.occurredAt()).isEqualTo(Instant.parse("2025-06-15T10:00:00Z"));
    }
}
