package com.klabis.events.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.users.Authority;
import com.klabis.events.EventDetailStubs;
import com.klabis.events.EventId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.EventsWebMvcTest;
import com.klabis.events.application.AccommodationOverview;
import com.klabis.events.application.EventAccommodationPort;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventNotFoundException;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.Substitutes;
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

import static com.klabis.events.EventTestDataBuilder.aRegistrationRequestingAccommodation;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Event accommodation API")
@EventsWebMvcTest
class EventAccommodationControllerTest {

    private static final String EVENT_ID = "00000000-0000-0000-0000-0000000000e1";
    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private EventManagementPort eventManagement;
    @Autowired
    private EventRegistrationPort registrationService;
    @Autowired
    private EventAccommodationPort accommodationPort;
    @Autowired
    private SyncPairingLookup pairingLookup;

    private final EventId eventId = new EventId(UUID.fromString(EVENT_ID));
    private final MemberId first = new MemberId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private final MemberId second = new MemberId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private final MemberId third = new MemberId(UUID.fromString("33333333-3333-3333-3333-333333333333"));

    @BeforeEach
    void setUp() {
        EventDetailStubs.delegateToGetEvent(eventManagement);
        when(pairingLookup.pairingOf(any())).thenReturn(SyncPairing.NONE);
        when(registrationService.listRegistrations(any())).thenReturn(List.of());
    }

    private Event stubEvent(boolean offered, Capacity capacity, boolean published) {
        EventTestDataBuilder builder = EventTestDataBuilder.anEventWithId(eventId)
                .withSharedAccommodationEnabled(offered)
                .withAccommodationCapacity(capacity)
                .addRegistrations(List.of(
                        aRegistrationRequestingAccommodation(second, T0.plusSeconds(60)),
                        aRegistrationRequestingAccommodation(first, T0),
                        aRegistrationRequestingAccommodation(third, T0.plusSeconds(120))));
        Event event = published ? builder.buildPublished() : builder.build();
        when(eventManagement.getEvent(eq(eventId), anyBoolean())).thenReturn(event);
        when(accommodationPort.getAccommodationOverview(eq(eventId), any())).thenAnswer(inv -> {
            var allocation = event.accommodationAllocation();
            List<EventRegistration> members = allocation.order().stream()
                    .map(id -> event.getRegistrations().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow())
                    .toList();
            return new AccommodationOverview(event, allocation, members);
        });
        return event;
    }

    private ResultActions getAccommodation() throws Exception {
        return mockMvc.perform(get("/api/events/{eventId}/accommodation", EVENT_ID)
                .accept(MediaTypes.HAL_FORMS_JSON_VALUE));
    }

    @Nested
    @DisplayName("GET /api/events/{eventId}/accommodation")
    class AccommodationEndpoint {

        @Test
        @DisplayName("lists members in bed order with status and member link, and the totals")
        @WithKlabisMockUser(authorities = {Authority.EVENTS_READ})
        void readsLimited() throws Exception {
            stubEvent(true, Capacity.limited(1, Substitutes.limited(1)), true);

            getAccommodation()
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.members.length()").value(3))
                    .andExpect(jsonPath("$.members[0].allocationStatus").value("PLACE"))
                    .andExpect(jsonPath("$.members[0].memberId").doesNotExist())
                    .andExpect(jsonPath("$.members[0]._links.member.href").value(endsWith("/api/users/" + first.uuid())))
                    .andExpect(jsonPath("$.members[1].allocationStatus").value("SUBSTITUTE"))
                    .andExpect(jsonPath("$.members[2].allocationStatus").value("NONE"))
                    .andExpect(jsonPath("$.totals.count").value(1))
                    .andExpect(jsonPath("$.totals.capacity").value(1))
                    .andExpect(jsonPath("$.totals.free").value(0))
                    .andExpect(jsonPath("$.totals.missing").value(2))
                    .andExpect(jsonPath("$.totals.interested").value(3))
                    .andExpect(jsonPath("$.totals.substitutesWaiting").value(1))
                    .andExpect(jsonPath("$._links.self.href").exists())
                    .andExpect(jsonPath("$._links.event.href").exists());
        }

        @Test
        @DisplayName("an unlimited capacity has no capacity, no free beds and no missing beds")
        @WithKlabisMockUser(authorities = {})
        void unlimited() throws Exception {
            stubEvent(true, Capacity.unlimited(), true);

            getAccommodation()
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totals.count").value(3))
                    .andExpect(jsonPath("$.totals.capacity").doesNotExist())
                    .andExpect(jsonPath("$.totals.interested").value(3))
                    .andExpect(jsonPath("$.totals.free").doesNotExist())
                    .andExpect(jsonPath("$.totals.missing").value(0));
        }

        @Test
        @DisplayName("free beds are reported while capacity is not used up")
        @WithKlabisMockUser(authorities = {})
        void freeBeds() throws Exception {
            stubEvent(true, Capacity.limited(5, Substitutes.limited(0)), true);

            getAccommodation()
                    .andExpect(jsonPath("$.totals.count").value(3))
                    .andExpect(jsonPath("$.totals.free").value(2))
                    .andExpect(jsonPath("$.totals.missing").value(0));
        }

        @Test
        @DisplayName("is not found when the offer is off or the event is a draft")
        @WithKlabisMockUser(authorities = {})
        void notFound() throws Exception {
            when(accommodationPort.getAccommodationOverview(eq(eventId), any())).thenThrow(new EventNotFoundException(eventId));

            getAccommodation().andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("requires authentication")
        void unauthorized() throws Exception {
            getAccommodation().andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("accommodation link on the event detail")
    class AccommodationLink {

        private ResultActions getDetail() throws Exception {
            return mockMvc.perform(get("/api/events/{id}", EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE));
        }

        @Test
        @DisplayName("is present when the offer is on")
        @WithKlabisMockUser(authorities = {Authority.EVENTS_READ})
        void present() throws Exception {
            stubEvent(true, Capacity.unlimited(), true);

            getDetail().andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.accommodation.href")
                            .value(endsWith("/api/events/" + EVENT_ID + "/accommodation")));
        }

        @Test
        @DisplayName("is absent when the offer is off")
        @WithKlabisMockUser(authorities = {Authority.EVENTS_READ})
        void absentWithoutOffer() throws Exception {
            stubEvent(false, Capacity.unlimited(), true);

            getDetail().andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.accommodation").doesNotExist());
        }

        @Test
        @DisplayName("is absent on a draft event")
        @WithKlabisMockUser(authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void absentOnDraft() throws Exception {
            stubEvent(true, Capacity.unlimited(), false);

            getDetail().andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.accommodation").doesNotExist());
        }
    }
}
