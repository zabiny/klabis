package com.klabis.events.infrastructure.restapi;

import com.klabis.common.TargetGrant;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.users.Authority;
import com.klabis.events.EventId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.EventsWebMvcTest;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.application.RollCall;
import com.klabis.events.application.RollCallPort;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.PresenceNotAllowedException;
import com.klabis.events.domain.SiCardNumber;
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

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistration;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Event roll-call API")
@EventsWebMvcTest
class EventRollCallControllerTest {

    private static final String MEMBER_ID = "11111111-1111-1111-1111-111111111111";
    private static final String TRAINER_ID = "44444444-4444-4444-4444-444444444444";
    private static final String COORDINATOR_ID = "cccccccc-cccc-cccc-cccc-cccccccccccc";
    private static final String MANAGER_ID = "dddddddd-dddd-dddd-dddd-dddddddddddd";
    private static final String EVENT_ID = "00000000-0000-0000-0000-0000000000e1";
    private static final String OTHER_EVENT_ID = "00000000-0000-0000-0000-0000000000e2";
    private static final String BODY = "{\"present\":true}";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private EventRegistrationPort registrationServiceMock;
    @Autowired
    private EventManagementPort eventManagementServiceMock;
    @Autowired
    private RollCallPort rollCallPortMock;
    @Autowired
    private SyncPairingLookup pairingLookup;

    private final EventId eventId = new EventId(UUID.fromString(EVENT_ID));
    private final MemberId memberId = new MemberId(UUID.fromString(MEMBER_ID));

    @BeforeEach
    void stubPairingNone() {
        com.klabis.events.EventDetailStubs.delegateToGetEvent(eventManagementServiceMock);
        when(pairingLookup.pairingOf(any())).thenReturn(SyncPairing.NONE);
    }

    private void stubRollCall() {
        when(rollCallPortMock.getRollCall(eventId)).thenReturn(new RollCall(eventId,
                List.of(new RollCall.Row(memberId, "Jane", "Smith", "+420777888999", true))));
    }

    @Nested
    @DisplayName("GET /api/events/{eventId}/roll-call")
    class GetRollCall {

        @Test
        @DisplayName("event coordinator reads the rows, each with the markPresence template")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void coordinatorReadsRollCall() throws Exception {
            stubRollCall();

            mockMvc.perform(get("/api/events/{eventId}/roll-call", EVENT_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.rollCallItems[0].memberId").value(MEMBER_ID))
                    .andExpect(jsonPath("$._embedded.rollCallItems[0].firstName").value("Jane"))
                    .andExpect(jsonPath("$._embedded.rollCallItems[0].lastName").value("Smith"))
                    .andExpect(jsonPath("$._embedded.rollCallItems[0].telephone").value("+420777888999"))
                    .andExpect(jsonPath("$._embedded.rollCallItems[0].present").value(true))
                    .andExpect(jsonPath("$._embedded.rollCallItems[0]._templates.markPresence").exists());
        }

        @Test
        @DisplayName("registrations manager reads the roll-call")
        @WithKlabisMockUser(memberId = MANAGER_ID, authorities = {Authority.EVENTS_READ, Authority.EVENTS_REGISTER_MEMBER})
        void managerReadsRollCall() throws Exception {
            stubRollCall();

            mockMvc.perform(get("/api/events/{eventId}/roll-call", EVENT_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.rollCallItems[0]._templates.markPresence").exists());
        }

        @Test
        @DisplayName("coordinator of another event is refused")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = OTHER_EVENT_ID))
        void coordinatorOfOtherEventRefused() throws Exception {
            mockMvc.perform(get("/api/events/{eventId}/roll-call", EVENT_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(rollCallPortMock);
        }

        @Test
        @DisplayName("trainer holding the registration authority over a trainee only is refused")
        @WithKlabisMockUser(memberId = TRAINER_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = MEMBER_ID))
        void trainerRefused() throws Exception {
            mockMvc.perform(get("/api/events/{eventId}/roll-call", EVENT_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(rollCallPortMock);
        }
    }

    @Nested
    @DisplayName("PUT /api/events/{eventId}/roll-call/{memberId}")
    class MarkPresence {

        private org.springframework.test.web.servlet.ResultActions markPresence(String body) throws Exception {
            return mockMvc.perform(put("/api/events/{eventId}/roll-call/{memberId}", EVENT_ID, MEMBER_ID)
                    .contentType("application/json")
                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    .content(body));
        }

        @Test
        @DisplayName("event coordinator marks a member present")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void coordinatorMarksPresence() throws Exception {
            markPresence(BODY).andExpect(status().isNoContent());

            verify(registrationServiceMock).markPresence(eventId, memberId, true);
        }

        @Test
        @DisplayName("registrations manager unchecks a member")
        @WithKlabisMockUser(memberId = MANAGER_ID, authorities = {Authority.EVENTS_READ, Authority.EVENTS_REGISTER_MEMBER})
        void managerUnchecksPresence() throws Exception {
            markPresence("{\"present\":false}").andExpect(status().isNoContent());

            verify(registrationServiceMock).markPresence(eventId, memberId, false);
        }

        @Test
        @DisplayName("coordinator of another event is refused")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = OTHER_EVENT_ID))
        void coordinatorOfOtherEventRefused() throws Exception {
            markPresence(BODY).andExpect(status().isForbidden());

            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("trainer holding the registration authority over the member only is refused")
        @WithKlabisMockUser(memberId = TRAINER_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = MEMBER_ID))
        void trainerRefused() throws Exception {
            markPresence(BODY).andExpect(status().isForbidden());

            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("a missing present flag is a 400")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void missingFlagRejected() throws Exception {
            markPresence("{}").andExpect(status().isBadRequest());

            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("presence before the event date is a 400 with the presence error type")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void beforeEventDateIsBadRequest() throws Exception {
            doThrow(PresenceNotAllowedException.beforeEventDate())
                    .when(registrationServiceMock).markPresence(any(), any(), anyBoolean());

            markPresence(BODY)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/presence-before-event-date"));
        }
    }

    @Nested
    @DisplayName("rollCall link on the event detail")
    class RollCallLink {

        private Event eventOn(LocalDate date, boolean finished) {
            EventTestDataBuilder builder = EventTestDataBuilder.anEventWithId(eventId)
                    .withDate(date)
                    .withRegistrationDeadline(date.minusDays(10))
                    .addRegistration(aRegistration(memberId, SiCardNumber.of("123456")));
            return finished ? builder.buildFinished() : builder.buildPublished();
        }

        private org.springframework.test.web.servlet.ResultActions getDetail(Event event) throws Exception {
            when(eventManagementServiceMock.getEvent(eq(eventId), anyBoolean())).thenReturn(event);
            when(registrationServiceMock.listRegistrations(any())).thenReturn(List.of());
            return mockMvc.perform(get("/api/events/{id}", EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE));
        }

        @Test
        @DisplayName("coordinator sees the link on the event day")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, authorities = {Authority.EVENTS_READ}, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void coordinatorSeesLinkOnEventDay() throws Exception {
            getDetail(eventOn(LocalDate.now(), false))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.rollCall.href").exists());
        }

        @Test
        @DisplayName("registrations manager sees the link on a finished event")
        @WithKlabisMockUser(memberId = MANAGER_ID, authorities = {Authority.EVENTS_READ, Authority.EVENTS_REGISTER_MEMBER})
        void managerSeesLinkOnFinishedEvent() throws Exception {
            getDetail(eventOn(LocalDate.now().minusDays(3), true))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.rollCall.href").exists());
        }

        @Test
        @DisplayName("the link is hidden before the event date")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, authorities = {Authority.EVENTS_READ}, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void hiddenBeforeEventDate() throws Exception {
            getDetail(eventOn(LocalDate.now().plusDays(1), false))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.rollCall").doesNotExist());
        }

        @Test
        @DisplayName("the link is hidden from a trainer holding the registration authority over trainees only")
        @WithKlabisMockUser(memberId = TRAINER_ID, authorities = {Authority.EVENTS_READ}, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = MEMBER_ID))
        void hiddenFromTrainer() throws Exception {
            getDetail(eventOn(LocalDate.now(), false))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.rollCall").doesNotExist());
        }
    }
}
