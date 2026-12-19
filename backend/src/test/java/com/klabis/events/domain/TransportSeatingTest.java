package com.klabis.events.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TransportSeating")
class TransportSeatingTest {

    @Test
    @DisplayName("hints what a member asking now would get")
    void hintsProspectiveStatus() {
        Instant now = Instant.parse("2026-06-01T10:00:00Z");
        TransportSeating seating = new TransportSeating(CapacityAllocation.of(
                Capacity.limited(2, Substitutes.none()),
                List.of(new CapacityAllocation.Entry(UUID.randomUUID(), now, () -> now))));

        assertThat(seating.prospectiveHint()).contains(new ServiceHint(1, AllocationStatus.PLACE));
    }

    @Test
    @DisplayName("has no hint without a bus")
    void noHintWithoutBus() {
        assertThat(TransportSeating.empty().prospectiveHint()).isEmpty();
    }
}
