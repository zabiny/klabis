package com.klabis.events;

import com.klabis.common.FixedApplicationClock;
import com.klabis.events.domain.Event;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("EventFinishedEvent")
@FixedApplicationClock("2020-05-15T10:00:00Z")
class EventFinishedEventTest {

    @Test
    @DisplayName("stamps occurredAt with the application instant")
    void stampsOccurredAtWithApplicationInstant() {
        Event event = EventTestDataBuilder.anEvent().buildPublished();

        EventFinishedEvent finished = EventFinishedEvent.fromAggregate(event);

        assertThat(finished.occurredAt()).isEqualTo(Instant.parse("2020-05-15T10:00:00Z"));
    }
}
