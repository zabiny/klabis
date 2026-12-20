package com.klabis.events.application;

import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.Excuse;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.events.domain.Substitutes;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportOffer;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistrationRequestingTransport;
import static com.klabis.events.EventTestDataBuilder.aRegistrationWithSharedServices;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("EventTransportService Unit Tests")
class EventTransportServiceTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    @Mock
    private EventManagementPort eventManagement;

    private EventTransportPort service;

    private final MemberId first = new MemberId(UUID.randomUUID());
    private final MemberId second = new MemberId(UUID.randomUUID());
    private final MemberId excused = new MemberId(UUID.randomUUID());
    private final MemberId notWanting = new MemberId(UUID.randomUUID());

    @BeforeEach
    void setUp() {
        service = new EventTransportService(eventManagement);
    }

    private Event eventIn(TransportMode mode, Capacity capacity) {
        Event event = EventTestDataBuilder.anEvent()
                .withTransportOffer(TransportOffer.of(mode, capacity))
                .addRegistrations(List.of(
                        aRegistrationRequestingTransport(second, T0.plusSeconds(60)),
                        aRegistrationRequestingTransport(first, T0),
                        aRegistrationRequestingTransport(excused, T0.plusSeconds(30),
                                new Excuse(ExcuseReason.of("Nemoc"), T0)),
                        aRegistrationWithSharedServices(notWanting, SiCardNumber.of("4444"), false, false)))
                .buildPublished();
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
        return event;
    }

    @Test
    @DisplayName("lists members who want transport in the order of requests, not excused ones and not those who do not want it")
    void listsWantingMembers() {
        Event event = eventIn(TransportMode.CARPOOL, Capacity.unlimited());

        TransportOverview overview = service.getTransportOverview(event.getId());

        assertThat(overview.members()).extracting(EventRegistration::memberId).containsExactly(first, second);
    }

    @Test
    @DisplayName("derives the seating of the event")
    void derivesSeating() {
        Event event = eventIn(TransportMode.COMBINED, Capacity.limited(1, Substitutes.none()));

        TransportOverview overview = service.getTransportOverview(event.getId());

        assertThat(overview.seating().totals().seats()).isEqualTo(1);
        assertThat(overview.event()).isSameAs(event);
    }

    @Test
    @DisplayName("is not found for an event without transport")
    void notFoundWithoutTransport() {
        Event event = eventIn(TransportMode.NONE, Capacity.unlimited());

        assertThatThrownBy(() -> service.getTransportOverview(event.getId()))
                .isInstanceOf(EventNotFoundException.class);
    }
}
