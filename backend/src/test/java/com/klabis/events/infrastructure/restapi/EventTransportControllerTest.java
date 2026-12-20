package com.klabis.events.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.events.EventDetailStubs;
import com.klabis.events.EventId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.EventsWebMvcTest;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventNotFoundException;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.application.EventTransportPort;
import com.klabis.events.application.TransportOverview;
import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.Substitutes;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportOffer;
import com.klabis.members.MemberId;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.domain.SyncPairing;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistrationRequestingTransport;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Event transport API")
@EventsWebMvcTest
class EventTransportControllerTest {

    private static final String EVENT_ID = "00000000-0000-0000-0000-0000000000e1";
    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private EventManagementPort eventManagement;
    @Autowired
    private EventRegistrationPort registrationService;
    @Autowired
    private EventTransportPort transportPort;
    @Autowired
    private SyncPairingLookup pairingLookup;

    private final EventId eventId = new EventId(UUID.fromString(EVENT_ID));
    private final MemberId first = new MemberId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private final MemberId second = new MemberId(UUID.fromString("22222222-2222-2222-2222-222222222222"));

    @BeforeEach
    void setUp() {
        EventDetailStubs.delegateToGetEvent(eventManagement);
        when(pairingLookup.pairingOf(any())).thenReturn(SyncPairing.NONE);
        when(registrationService.listRegistrations(any())).thenReturn(List.of());
    }

    private Event stubEvent(TransportMode mode, Capacity capacity, boolean published) {
        EventTestDataBuilder builder = EventTestDataBuilder.anEventWithId(eventId)
                .withTransportOffer(TransportOffer.of(mode, capacity))
                .addRegistrations(List.of(
                        aRegistrationRequestingTransport(second, T0.plusSeconds(60)),
                        aRegistrationRequestingTransport(first, T0)));
        Event event = published ? builder.buildPublished() : builder.build();
        when(eventManagement.getEvent(eq(eventId), anyBoolean())).thenReturn(event);
        when(transportPort.getTransportOverview(eventId)).thenAnswer(inv -> overviewOf(event));
        return event;
    }

    private static TransportOverview overviewOf(Event event) {
        List<EventRegistration> members = event.transportSeating().registrationIds().stream()
                .map(id -> event.getRegistrations().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow())
                .toList();
        return new TransportOverview(event, event.transportSeating(), members);
    }

    private ResultActions getTransport() throws Exception {
        return mockMvc.perform(get("/api/events/{eventId}/transport", EVENT_ID)
                .accept(MediaTypes.HAL_FORMS_JSON_VALUE));
    }

    @Nested
    @DisplayName("GET /api/events/{eventId}/transport")
    class TransportEndpoint {

        @Test
        @DisplayName("a reader of events gets the mode, members with status and member link, and the totals of a bus event")
        @WithKlabisMockUser(authorities = {com.klabis.common.users.Authority.EVENTS_READ})
        void readsBusEvent() throws Exception {
            stubEvent(TransportMode.COMBINED, Capacity.limited(1, Substitutes.limited(1)), true);

            getTransport()
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportMode").value("COMBINED"))
                    .andExpect(jsonPath("$.members.length()").value(2))
                    .andExpect(jsonPath("$.members[0].transportStatus").value("PLACE"))
                    .andExpect(jsonPath("$.members[0].carId").doesNotExist())
                    .andExpect(jsonPath("$.members[0].memberId").doesNotExist())
                    .andExpect(jsonPath("$.members[0]._links.member.href").value(endsWith("/api/users/" + first.uuid())))
                    .andExpect(jsonPath("$.members[1].transportStatus").value("SUBSTITUTE"))
                    .andExpect(jsonPath("$.members[1]._links.member.href").value(endsWith("/api/users/" + second.uuid())))
                    .andExpect(jsonPath("$.totals.count").value(1))
                    .andExpect(jsonPath("$.totals.capacity").value(1))
                    .andExpect(jsonPath("$.totals.free").value(0))
                    .andExpect(jsonPath("$.totals.missing").value(1))
                    .andExpect(jsonPath("$.totals.substitutesWaiting").value(1))
                    .andExpect(jsonPath("$._links.self.href").exists())
                    .andExpect(jsonPath("$._links.event.href").exists());
        }

        @Test
        @DisplayName("members of a carpool event are not seated and there are no seats")
        @WithKlabisMockUser(authorities = {})
        void readsCarpoolEvent() throws Exception {
            stubEvent(TransportMode.CARPOOL, Capacity.unlimited(), true);

            getTransport()
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportMode").value("CARPOOL"))
                    .andExpect(jsonPath("$.members[0].transportStatus").value("NONE"))
                    .andExpect(jsonPath("$.members[1].transportStatus").value("NONE"))
                    .andExpect(jsonPath("$.totals.count").value(0))
                    .andExpect(jsonPath("$.totals.capacity").value(0))
                    .andExpect(jsonPath("$.totals.free").value(0))
                    .andExpect(jsonPath("$.totals.missing").value(2));
        }

        @Test
        @DisplayName("an unlimited bus has no capacity, no free seats and no missing seats")
        @WithKlabisMockUser(authorities = {})
        void unlimitedBus() throws Exception {
            stubEvent(TransportMode.CLUB_BUS, Capacity.unlimited(), true);

            getTransport()
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totals.count").value(2))
                    .andExpect(jsonPath("$.totals.capacity").doesNotExist())
                    .andExpect(jsonPath("$.totals.free").doesNotExist())
                    .andExpect(jsonPath("$.totals.missing").value(0));
        }

        @Test
        @DisplayName("is not found when the event has no transport or is a draft")
        @WithKlabisMockUser(authorities = {})
        void notFound() throws Exception {
            when(transportPort.getTransportOverview(eventId)).thenThrow(new EventNotFoundException(eventId));

            getTransport().andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("requires authentication")
        void unauthorized() throws Exception {
            getTransport().andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("transport link on the event detail")
    class TransportLink {

        private ResultActions getDetail() throws Exception {
            return mockMvc.perform(get("/api/events/{id}", EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE));
        }

        @Test
        @DisplayName("is present for every mode with transport")
        @WithKlabisMockUser(authorities = {com.klabis.common.users.Authority.EVENTS_READ})
        void presentPerMode() throws Exception {
            for (TransportMode mode : List.of(TransportMode.CLUB_BUS, TransportMode.CARPOOL, TransportMode.COMBINED)) {
                stubEvent(mode, Capacity.unlimited(), true);

                getDetail().andExpect(status().isOk())
                        .andExpect(jsonPath("$._links.transport.href").value(endsWith("/api/events/" + EVENT_ID + "/transport")));
            }
        }

        @Test
        @DisplayName("is absent without transport")
        @WithKlabisMockUser(authorities = {com.klabis.common.users.Authority.EVENTS_READ})
        void absentWithoutTransport() throws Exception {
            stubEvent(TransportMode.NONE, Capacity.unlimited(), true);

            getDetail().andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.transport").doesNotExist());
        }

        @Test
        @DisplayName("is absent on a draft event")
        @WithKlabisMockUser(authorities = {com.klabis.common.users.Authority.EVENTS_READ, com.klabis.common.users.Authority.EVENTS_MANAGE})
        void absentOnDraft() throws Exception {
            stubEvent(TransportMode.CARPOOL, Capacity.unlimited(), false);

            getDetail().andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.transport").doesNotExist());
        }
    }
}
