package com.klabis.events.infrastructure.listeners;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.common.timetravel.domain.TimeOffset;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRepository;
import com.klabis.events.domain.EventStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@KlabisModuleTest(mode = ApplicationModuleTest.BootstrapMode.ALL_DEPENDENCIES, extraIncludes = "sync")
@ActiveProfiles({"test", "time-travel"})
@CleanupTestData
@Import(TestApplicationConfiguration.class)
@DisplayName("Events reaction to time travel")
class TimeTravelEventsListenerTest {

    @Autowired
    private ApplicationEventPublisher publisher;
    @Autowired
    private EventRepository eventRepository;

    @Test
    @FixedApplicationClock("2026-06-15T10:00:00Z")
    @DisplayName("finishes an active event dated before the new day before publishEvent returns")
    void finishesExpiredActiveEventSynchronously() {
        Event event = eventRepository.save(EventTestDataBuilder.anEvent()
                .withDate(LocalDate.of(2026, 6, 14))
                .withOrganizer("OOB")
                .buildPublished());

        publisher.publishEvent(new ApplicationTimeAdvanced(LocalDate.of(2026, 6, 15), TimeOffset.none()));

        assertThat(eventRepository.findById(event.getId()).orElseThrow().getStatus())
                .isEqualTo(EventStatus.FINISHED);
    }
}
