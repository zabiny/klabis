package com.klabis.events.infrastructure.restapi;

import com.klabis.common.TargetGrant;
import com.klabis.common.SelfGrants;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.users.Authority;
import com.klabis.events.EventId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.EventsWebMvcTest;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.ExcuseNotAllowedException;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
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
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistration;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Event registration excuse API")
@EventsWebMvcTest
class EventRegistrationExcuseControllerTest {

    private static final String MEMBER_ID = "11111111-1111-1111-1111-111111111111";
    private static final String OTHER_MEMBER_ID = "22222222-2222-2222-2222-222222222222";
    private static final String GUARDIAN_ID = "33333333-3333-3333-3333-333333333333";
    private static final String TRAINER_ID = "44444444-4444-4444-4444-444444444444";
    private static final String COORDINATOR_ID = "cccccccc-cccc-cccc-cccc-cccccccccccc";
    private static final String EVENT_ID = "00000000-0000-0000-0000-0000000000e1";
    private static final String OTHER_EVENT_ID = "00000000-0000-0000-0000-0000000000e2";
    private static final String BODY = "{\"reason\":\"Nemoc\"}";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private EventRegistrationPort registrationServiceMock;
    @Autowired
    private EventManagementPort eventManagementServiceMock;
    @Autowired
    private Members membersMock;
    @Autowired
    private SyncPairingLookup pairingLookup;

    private final EventId eventId = new EventId(UUID.fromString(EVENT_ID));
    private final MemberId memberId = new MemberId(UUID.fromString(MEMBER_ID));

    @BeforeEach
    void stubPairingNone() {
        when(pairingLookup.pairingOf(any())).thenReturn(SyncPairing.NONE);
        com.klabis.events.RegistrationReadStubs.delegateToStubbedEventAndMembers(registrationServiceMock,
                eventManagementServiceMock, membersMock);
    }

    private Event eventAfterDeadline() {
        Event event = EventTestDataBuilder.anEventWithId(eventId)
                .withDate(LocalDate.now().plusDays(30))
                .withRegistrationDeadline(LocalDate.now().minusDays(1))
                .addRegistration(aRegistration(memberId, SiCardNumber.of("123456")))
                .buildPublished();
        return event;
    }

    private void stubEventAndMember(Event event) {
        when(eventManagementServiceMock.getEvent(eq(eventId), anyBoolean())).thenReturn(event);
        when(membersMock.findById(memberId)).thenReturn(Optional.of(
                new MemberDto(memberId.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)));
        when(membersMock.findByIds(any())).thenReturn(Map.of(memberId,
                new MemberDto(memberId.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)));
    }

    @Nested
    @DisplayName("PUT /api/events/{eventId}/registrations/{memberId}/excuse")
    class Excuse {

        private void expectExcused() throws Exception {
            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}/excuse", EVENT_ID, MEMBER_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(BODY))
                    .andExpect(status().isNoContent());
            verify(registrationServiceMock).excuseRegistration(eventId, memberId, ExcuseReason.of("Nemoc"));
        }

        @Test
        @DisplayName("member excuses themself")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_ID)
        void memberExcusesThemself() throws Exception {
            expectExcused();
        }

        @Test
        @DisplayName("guardian excuses their child")
        @WithKlabisMockUser(memberId = GUARDIAN_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = MEMBER_ID))
        void guardianExcusesChild() throws Exception {
            expectExcused();
        }

        @Test
        @DisplayName("trainer holding the registration authority over a trainee excuses them")
        @WithKlabisMockUser(memberId = TRAINER_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = MEMBER_ID))
        void trainerExcusesTrainee() throws Exception {
            expectExcused();
        }

        @Test
        @DisplayName("event coordinator excuses a member")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void coordinatorExcuses() throws Exception {
            expectExcused();
        }

        @Test
        @DisplayName("unrelated member is refused")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = OTHER_MEMBER_ID)
        void unrelatedMemberRefused() throws Exception {
            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}/excuse", EVENT_ID, MEMBER_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(BODY))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("coordinator of another event is refused")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = OTHER_EVENT_ID))
        void coordinatorOfOtherEventRefused() throws Exception {
            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}/excuse", EVENT_ID, MEMBER_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(BODY))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("blank reason is a 400")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_ID)
        void blankReasonRejected() throws Exception {
            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}/excuse", EVENT_ID, MEMBER_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"reason\":\"  \"}"))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("reason longer than 500 characters is a 400")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_ID)
        void tooLongReasonRejected() throws Exception {
            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}/excuse", EVENT_ID, MEMBER_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"reason\":\"" + "x".repeat(501) + "\"}"))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("excuse outside the window is a 400 with the excuse error type")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_ID)
        void outsideWindowIsBadRequest() throws Exception {
            Event beforeDeadline = EventTestDataBuilder.anEventWithId(eventId)
                    .withDate(LocalDate.now().plusDays(30))
                    .withRegistrationDeadline(LocalDate.now().plusDays(5))
                    .addRegistration(aRegistration(memberId, SiCardNumber.of("123456")))
                    .buildPublished();
            ExcuseNotAllowedException refusal = org.assertj.core.api.Assertions.catchThrowableOfType(
                    ExcuseNotAllowedException.class,
                    () -> beforeDeadline.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), LocalDate.now()));
            doThrow(refusal).when(registrationServiceMock).excuseRegistration(any(), any(), any());

            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}/excuse", EVENT_ID, MEMBER_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(BODY))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/excuse-before-registration-deadline"));
        }

        @Test
        @DisplayName("unauthenticated is a 401")
        void unauthenticated() throws Exception {
            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}/excuse", EVENT_ID, MEMBER_ID)
                            .contentType("application/json")
                            .content(BODY))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("DELETE /api/events/{eventId}/registrations/{memberId}/excuse")
    class WithdrawExcuse {

        @Test
        @DisplayName("member takes back their excuse")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_ID)
        void memberWithdraws() throws Exception {
            mockMvc.perform(delete("/api/events/{eventId}/registrations/{memberId}/excuse", EVENT_ID, MEMBER_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNoContent());
            verify(registrationServiceMock).withdrawExcuse(eventId, memberId);
        }

        @Test
        @DisplayName("guardian takes back the excuse of their child")
        @WithKlabisMockUser(memberId = GUARDIAN_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = MEMBER_ID))
        void guardianWithdraws() throws Exception {
            mockMvc.perform(delete("/api/events/{eventId}/registrations/{memberId}/excuse", EVENT_ID, MEMBER_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("coordinator takes back an excuse")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void coordinatorWithdraws() throws Exception {
            mockMvc.perform(delete("/api/events/{eventId}/registrations/{memberId}/excuse", EVENT_ID, MEMBER_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("coordinator of another event is refused")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = OTHER_EVENT_ID))
        void coordinatorOfOtherEventRefused() throws Exception {
            mockMvc.perform(delete("/api/events/{eventId}/registrations/{memberId}/excuse", EVENT_ID, MEMBER_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("unrelated member is refused")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = OTHER_MEMBER_ID)
        void unrelatedMemberRefused() throws Exception {
            mockMvc.perform(delete("/api/events/{eventId}/registrations/{memberId}/excuse", EVENT_ID, MEMBER_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(registrationServiceMock);
        }
    }

    @Nested
    @DisplayName("affordances")
    class Affordances {

        private void excuseOnDetail(Event event) {
            stubEventAndMember(event);
        }

        @Test
        @DisplayName("registration detail offers excuse and no withdrawal to the member after the deadline")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_ID)
        void detailOffersExcuse() throws Exception {
            excuseOnDetail(eventAfterDeadline());

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", EVENT_ID, MEMBER_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.excuseRegistration.method").value("PUT"))
                    .andExpect(jsonPath("$._templates.withdrawExcuse").doesNotExist())
                    .andExpect(jsonPath("$._templates.unregisterFromEvent").doesNotExist());
        }

        @Test
        @DisplayName("registration detail offers withdrawal and no excuse once excused")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_ID)
        void detailOffersWithdrawalWhenExcused() throws Exception {
            Event event = eventAfterDeadline();
            event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), LocalDate.now());
            excuseOnDetail(event);

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", EVENT_ID, MEMBER_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.withdrawExcuse.method").value("DELETE"))
                    .andExpect(jsonPath("$._templates.excuseRegistration").doesNotExist());
        }

        @Test
        @DisplayName("registration detail offers no excuse while registrations are open")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_ID)
        void detailOffersNoExcuseBeforeDeadline() throws Exception {
            excuseOnDetail(EventTestDataBuilder.anEventWithId(eventId)
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistration(aRegistration(memberId, SiCardNumber.of("123456")))
                    .buildPublished());

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", EVENT_ID, MEMBER_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.excuseRegistration").doesNotExist())
                    .andExpect(jsonPath("$._templates.unregisterFromEvent.method").value("DELETE"));
        }

        @Test
        @DisplayName("coordinator sees the excuse template on the registration detail")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void coordinatorSeesExcuseOnDetail() throws Exception {
            excuseOnDetail(eventAfterDeadline());

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", EVENT_ID, MEMBER_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.excuseRegistration.method").value("PUT"));
        }

        @Test
        @DisplayName("guardian sees the excuse template on the child's row")
        @WithKlabisMockUser(memberId = GUARDIAN_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = MEMBER_ID))
        void guardianSeesExcuseOnRow() throws Exception {
            excuseOnDetail(eventAfterDeadline());

            mockMvc.perform(get("/api/events/{eventId}/registrations", EVENT_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0]._templates.excuseRegistration.method").value("PUT"));
        }

        @Test
        @DisplayName("unrelated member sees no excuse template on another member's row")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = OTHER_MEMBER_ID)
        void unrelatedMemberSeesNoExcuseOnRow() throws Exception {
            excuseOnDetail(eventAfterDeadline());

            mockMvc.perform(get("/api/events/{eventId}/registrations", EVENT_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0]._templates").doesNotExist());
        }
    }
}
