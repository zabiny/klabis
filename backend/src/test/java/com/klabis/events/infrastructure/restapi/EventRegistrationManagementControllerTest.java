package com.klabis.events.infrastructure.restapi;

import com.klabis.common.SelfGrants;
import com.klabis.common.TargetGrant;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.events.EventCategory;
import com.klabis.events.EventId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.EventsWebMvcTest;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.MemberRegistrationSanctionPort;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.events.domain.SiPolicy;
import com.klabis.events.domain.SiUsage;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.application.LedFreeGroups;
import com.klabis.groups.freegroup.application.LedFreeGroups.LedFreeGroup;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.application.TrainingGroupOfMembers;
import com.klabis.groups.traininggroup.application.TrainingGroupOfMembers.TrainingGroupSummary;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Registration management API Tests")
@EventsWebMvcTest
class EventRegistrationManagementControllerTest {

    private static final String EVENT_ID = "00000000-0000-0000-0000-0000000000e1";
    private static final String OTHER_EVENT_ID = "00000000-0000-0000-0000-0000000000e2";
    private static final String ACTOR_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String WARD_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
    private static final String TRAINEE_1_ID = "cccccccc-cccc-cccc-cccc-cccccccccc01";
    private static final String TRAINEE_2_ID = "cccccccc-cccc-cccc-cccc-cccccccccc02";
    private static final String TRAINING_GROUP_ID = "dddddddd-dddd-dddd-dddd-dddddddddd01";
    private static final String URL = "/api/events/{eventId}/registration-management";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventManagementPort eventManagementMock;

    @Autowired
    private Members membersMock;

    @Autowired
    private MemberRegistrationSanctionPort sanctionMock;

    @Autowired
    private LegalGuardians legalGuardiansMock;

    @Autowired
    private TrainingGroupOfMembers trainingGroupOfMembersMock;

    @Autowired
    private LedFreeGroups ledFreeGroupsMock;

    @BeforeEach
    void resetStubs() {
        com.klabis.events.EventDetailStubs.delegateToGetEvent(eventManagementMock);
        reset(membersMock, sanctionMock, legalGuardiansMock, trainingGroupOfMembersMock, ledFreeGroupsMock);
        when(trainingGroupOfMembersMock.trainingGroupsOf(any())).thenReturn(Map.of());
        when(legalGuardiansMock.wardsOf(any())).thenReturn(Set.of());
    }

    private static MemberId id(String uuid) {
        return new MemberId(UUID.fromString(uuid));
    }

    private static MemberDto member(String uuid, String firstName, String lastName) {
        return new MemberDto(UUID.fromString(uuid), firstName, lastName, null, null, LocalDateTime.now(), "123456");
    }

    private static final String NOVAK_ID = "11111111-1111-1111-1111-111111111111";
    private static final String ADAMEC_ID = "22222222-2222-2222-2222-222222222222";
    private static final String CERMAK_ID = "33333333-3333-3333-3333-333333333333";

    private Event stubEvent(LocalDate deadline, MemberId... registered) {
        EventTestDataBuilder builder = EventTestDataBuilder.anEventWithId(new EventId(UUID.fromString(EVENT_ID)))
                .withDate(LocalDate.now().plusDays(30))
                .withRegistrationDeadline(deadline)
                .withCategories(List.of(EventCategory.create("H12"), EventCategory.create("H14")));
        for (MemberId memberId : registered) {
            builder.addRegistration(aRegistration(memberId, SiCardNumber.of("654321")));
        }
        Event event = builder.build();
        event.publish();
        when(eventManagementMock.getEvent(new EventId(UUID.fromString(EVENT_ID)), false)).thenReturn(event);
        when(eventManagementMock.getEvent(any(), anyBoolean())).thenReturn(event);
        return event;
    }

    private Event stubOpenEvent(MemberId... registered) {
        return stubEvent(LocalDate.now().plusDays(10), registered);
    }

    private void stubAllActiveMembers() {
        when(membersMock.findAllActive()).thenReturn(Map.of(
                id(NOVAK_ID), member(NOVAK_ID, "Jan", "Novák"),
                id(ADAMEC_ID), member(ADAMEC_ID, "Petr", "Adamec"),
                id(CERMAK_ID), member(CERMAK_ID, "Eva", "Čermák")));
    }

    @Nested
    @DisplayName("registrations manager")
    class RegistrationsManager {

        @Test
        @DisplayName("sees every active member sorted by last name with the allowed window")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void listsEveryActiveMemberSortedByLastName() throws Exception {
            stubOpenEvent();
            stubAllActiveMembers();

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.allowedRegistrationWindow").value("UNTIL_EVENT_DATE"))
                    .andExpect(jsonPath("$.deadlinePassed").value(false))
                    .andExpect(jsonPath("$.rows", hasSize(3)))
                    .andExpect(jsonPath("$.rows[0].lastName").value("Adamec"))
                    .andExpect(jsonPath("$.rows[1].lastName").value("Čermák"))
                    .andExpect(jsonPath("$.rows[2].lastName").value("Novák"))
                    .andExpect(jsonPath("$.rows[2].memberId").value(NOVAK_ID))
                    .andExpect(jsonPath("$.rows[2].profileSiCardNumber").value("123456"));
        }

        @Test
        @DisplayName("tells the transport mode of the event")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void tellsTransportMode() throws Exception {
            Event event = EventTestDataBuilder.anEventWithId(new EventId(UUID.fromString(EVENT_ID)))
                    .withDate(LocalDate.now().plusDays(30))
                    .withRegistrationDeadline(LocalDate.now().plusDays(10))
                    .withTransportMode(com.klabis.events.domain.TransportMode.COMBINED)
                    .build();
            event.publish();
            when(eventManagementMock.getEvent(any(), anyBoolean())).thenReturn(event);
            stubAllActiveMembers();

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportMode").value("COMBINED"));
        }

        @ParameterizedTest(name = "shared accommodation {0}, SI card rental {1}")
        @CsvSource({"true, false", "false, true"})
        @DisplayName("tells whether the event offers shared accommodation and SI card rental")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void tellsOfferedServices(boolean sharedAccommodation, boolean siRental) throws Exception {
            Event event = EventTestDataBuilder.anEventWithId(new EventId(UUID.fromString(EVENT_ID)))
                    .withDate(LocalDate.now().plusDays(30))
                    .withRegistrationDeadline(LocalDate.now().plusDays(10))
                    .withSharedAccommodationEnabled(sharedAccommodation)
                    .withSiPolicy(SiPolicy.of(SiUsage.REQUIRED, siRental))
                    .build();
            event.publish();
            when(eventManagementMock.getEvent(any(), anyBoolean())).thenReturn(event);
            stubAllActiveMembers();

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.sharedAccommodationEnabled").value(sharedAccommodation))
                    .andExpect(jsonPath("$.siRentalAllowed").value(siRental));
        }

        @Test
        @DisplayName("an unregistered row offers registerForEvent with the event's categories and no registration link")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER, Authority.MEMBERS_READ})
        void unregisteredRowOffersRegistration() throws Exception {
            stubOpenEvent();
            stubAllActiveMembers();

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.rows[0].registration").doesNotExist())
                    .andExpect(jsonPath("$.rows[0]._links.registration").doesNotExist())
                    .andExpect(jsonPath("$.rows[0]._links.member.href", containsString("/api/members/" + ADAMEC_ID)))
                    .andExpect(jsonPath("$.rows[0]._templates.registerForEvent.method").value("POST"))
                    .andExpect(jsonPath("$.rows[0]._templates.registerForEvent.target",
                            containsString("/registrations/" + ADAMEC_ID)))
                    .andExpect(jsonPath("$.rows[0]._templates.registerForEvent.properties[?(@.name=='categoryId')].options.inline",
                            hasSize(1)))
                    .andExpect(jsonPath("$.rows[0]._templates.editRegistration").doesNotExist())
                    .andExpect(jsonPath("$.rows[0]._templates.unregisterFromEvent").doesNotExist());
        }

        @Test
        @DisplayName("a registered row carries the registration, the registration link and edit and unregister templates")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void registeredRowOffersEditAndUnregister() throws Exception {
            stubOpenEvent(id(NOVAK_ID));
            stubAllActiveMembers();

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.rows[2].registration.siCardNumber").value("654321"))
                    .andExpect(jsonPath("$.rows[2].registration.wantsToRentSi").value(false))
                    .andExpect(jsonPath("$.rows[2].registration.registeredAt").exists())
                    .andExpect(jsonPath("$.rows[2]._links.registration.href",
                            containsString("/api/events/" + EVENT_ID + "/registrations/" + NOVAK_ID)))
                    .andExpect(jsonPath("$.rows[2]._templates.editRegistration.method").value("PUT"))
                    .andExpect(jsonPath("$.rows[2]._templates.editRegistration.properties[?(@.name=='categoryId')].options.inline",
                            hasSize(1)))
                    .andExpect(jsonPath("$.rows[2]._templates.unregisterFromEvent.method").value("DELETE"))
                    .andExpect(jsonPath("$.rows[2]._templates.unregisterFromEvent.properties[?(@.name=='reason')].required")
                            .value(true))
                    .andExpect(jsonPath("$.rows[2]._templates.registerForEvent").doesNotExist());
        }

        @Test
        @DisplayName("row templates of an event without categories and SI cards omit those fields")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void rowTemplatesOmitFieldsTheEventDoesNotUse() throws Exception {
            Event event = EventTestDataBuilder.anEventWithId(new EventId(UUID.fromString(EVENT_ID)))
                    .withDate(LocalDate.now().plusDays(30))
                    .withRegistrationDeadline(LocalDate.now().plusDays(10))
                    .withSiPolicy(SiPolicy.of(SiUsage.NOT_USED, false))
                    .addRegistration(aRegistration(id(NOVAK_ID), SiCardNumber.of("654321")))
                    .build();
            event.publish();
            when(eventManagementMock.getEvent(any(), anyBoolean())).thenReturn(event);
            stubAllActiveMembers();

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.rows[0]._templates.registerForEvent").exists())
                    .andExpect(jsonPath("$.rows[0]._templates.registerForEvent.properties[?(@.name=='categoryId')]").isEmpty())
                    .andExpect(jsonPath("$.rows[0]._templates.registerForEvent.properties[?(@.name=='siCardNumber')]").isEmpty())
                    .andExpect(jsonPath("$.rows[2]._templates.editRegistration").exists())
                    .andExpect(jsonPath("$.rows[2]._templates.editRegistration.properties[?(@.name=='categoryId')]").isEmpty())
                    .andExpect(jsonPath("$.rows[2]._templates.editRegistration.properties[?(@.name=='siCardNumber')]").isEmpty());
        }

        @Test
        @DisplayName("the templates of a driver's row carry the car offer read-only")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void driverRowCarriesReadOnlyCarOffer() throws Exception {
            Event event = EventTestDataBuilder.anEventWithId(new EventId(UUID.fromString(EVENT_ID)))
                    .withDate(LocalDate.now().plusDays(30))
                    .withRegistrationDeadline(LocalDate.now().plusDays(10))
                    .withTransportMode(com.klabis.events.domain.TransportMode.CARPOOL)
                    .addRegistration(aRegistration(id(NOVAK_ID), SiCardNumber.of("654321")))
                    .build();
            event.publish();
            event.offerCar(id(NOVAK_ID).toUserId(), new com.klabis.events.domain.CarSeats(3), null);
            when(eventManagementMock.getEvent(any(), anyBoolean())).thenReturn(event);
            stubAllActiveMembers();

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.rows[2].registration.transportChoice").value("OFFERS_CAR"))
                    .andExpect(jsonPath("$.rows[2]._templates.editRegistration.properties[?(@.name=='transportChoice')].readOnly")
                            .value(true))
                    .andExpect(jsonPath("$.rows[2]._templates.editRegistration.properties[?(@.name=='offeredCarSeats')].readOnly")
                            .value(true));
        }

        @Test
        @DisplayName("a blocked member's row names the reason and offers no registration")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void blockedRowOffersNoRegistration() throws Exception {
            stubOpenEvent();
            stubAllActiveMembers();
            when(sanctionMock.isMemberBlocked(id(NOVAK_ID))).thenReturn(true);

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.rows[2].blockedReason").value("MEMBERSHIP_FEE_SELECTION_MISSED"))
                    .andExpect(jsonPath("$.rows[2]._templates.registerForEvent").doesNotExist())
                    .andExpect(jsonPath("$.rows[0].blockedReason").doesNotExist())
                    .andExpect(jsonPath("$.rows[0]._templates.registerForEvent").exists());
        }

        @Test
        @DisplayName("is still offered registration after the deadline and the page says so")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void changesAfterDeadline() throws Exception {
            stubEvent(LocalDate.now().minusDays(1), id(NOVAK_ID));
            stubAllActiveMembers();

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.deadlinePassed").value(true))
                    .andExpect(jsonPath("$.rows[0]._templates.registerForEvent").exists());
        }
    }

    @Nested
    @DisplayName("event coordinator")
    class Coordinator {

        @Test
        @DisplayName("sees every active member of their event")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_READ}, targetGrants = @TargetGrant(
                authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void listsEveryActiveMember() throws Exception {
            stubOpenEvent();
            stubAllActiveMembers();

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.allowedRegistrationWindow").value("UNTIL_EVENT_DATE"))
                    .andExpect(jsonPath("$.rows", hasSize(3)))
                    .andExpect(jsonPath("$.rows[0]._templates.registerForEvent").exists());
        }

        @Test
        @DisplayName("is refused on an event they do not coordinate")
        @WithKlabisMockUser(memberId = ACTOR_ID, selfGrants = SelfGrants.MEMBER, targetGrants = @TargetGrant(
                authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = OTHER_EVENT_ID))
        void refusedOnAnotherEvent() throws Exception {
            stubOpenEvent();

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("legal guardian")
    class LegalGuardian {

        @Test
        @DisplayName("sees themself and their wards only")
        @WithKlabisMockUser(userId = ACTOR_ID, memberId = ACTOR_ID, authorities = {Authority.EVENTS_READ},
                targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER,
                        ids = {ACTOR_ID, WARD_ID}))
        void listsSelfAndWards() throws Exception {
            stubOpenEvent(id(WARD_ID));
            when(membersMock.findActiveByIds(any())).thenReturn(Map.of(
                    id(ACTOR_ID), member(ACTOR_ID, "Marie", "Dlouhá"),
                    id(WARD_ID), member(WARD_ID, "Adam", "Dlouhý")));
            when(legalGuardiansMock.wardsOf(new UserId(UUID.fromString(ACTOR_ID)))).thenReturn(Set.of(id(WARD_ID)));

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.allowedRegistrationWindow").value("REGULAR"))
                    .andExpect(jsonPath("$.rows", hasSize(2)))
                    .andExpect(jsonPath("$.rows[0].memberId").value(ACTOR_ID))
                    .andExpect(jsonPath("$.rows[1].memberId").value(WARD_ID));

            ArgumentCaptor<Collection<MemberId>> requested = ArgumentCaptor.forClass(Collection.class);
            verify(membersMock).findActiveByIds(requested.capture());
            assertThat(requested.getValue()).containsExactlyInAnyOrder(id(ACTOR_ID), id(WARD_ID));
        }

        @Test
        @DisplayName("is offered no change after the deadline")
        @WithKlabisMockUser(userId = ACTOR_ID, memberId = ACTOR_ID, authorities = {Authority.EVENTS_READ},
                targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER,
                        ids = {ACTOR_ID, WARD_ID}))
        void noChangeAfterDeadline() throws Exception {
            stubEvent(LocalDate.now().minusDays(1), id(WARD_ID));
            when(membersMock.findActiveByIds(any())).thenReturn(Map.of(
                    id(ACTOR_ID), member(ACTOR_ID, "Marie", "Dlouhá"),
                    id(WARD_ID), member(WARD_ID, "Adam", "Dlouhý")));

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.deadlinePassed").value(true))
                    .andExpect(jsonPath("$.allowedRegistrationWindow").value("REGULAR"))
                    .andExpect(jsonPath("$.rows", hasSize(2)))
                    .andExpect(jsonPath("$.rows[0]._templates").doesNotExist())
                    .andExpect(jsonPath("$.rows[1]._templates").doesNotExist());
        }
    }

    @Nested
    @DisplayName("trainer or free group leader")
    class DelegatedManager {

        @Test
        @DisplayName("sees themself and the members they manage, filterable by their groups")
        @WithKlabisMockUser(userId = ACTOR_ID, memberId = ACTOR_ID, authorities = {Authority.EVENTS_READ}, targetGrants = {
                @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER,
                        ids = {ACTOR_ID, TRAINEE_1_ID, TRAINEE_2_ID}),
                @TargetGrant(authority = Authority.GROUPS_OWNER, type = TargetType.GROUP, ids = TRAINING_GROUP_ID)})
        void listsSelfAndManagedMembers() throws Exception {
            stubOpenEvent(id(TRAINEE_1_ID));
            when(membersMock.findActiveByIds(any())).thenReturn(Map.of(
                    id(ACTOR_ID), member(ACTOR_ID, "Tomáš", "Trenér"),
                    id(TRAINEE_1_ID), member(TRAINEE_1_ID, "Anna", "Žák"),
                    id(TRAINEE_2_ID), member(TRAINEE_2_ID, "Boris", "Žák")));
            UUID groupId = UUID.fromString(TRAINING_GROUP_ID);
            UUID freeGroupId = UUID.randomUUID();
            when(ledFreeGroupsMock.ledBy(id(ACTOR_ID), Authority.EVENTS_REGISTER_MEMBER)).thenReturn(List.of(
                    new LedFreeGroup(new FreeGroupId(freeGroupId), "Rodiče", Set.of(id(TRAINEE_2_ID)))));
            when(trainingGroupOfMembersMock.trainingGroupsOf(any())).thenReturn(Map.of(
                    id(TRAINEE_1_ID), new TrainingGroupSummary(new TrainingGroupId(groupId), "Žáci"),
                    id(TRAINEE_2_ID), new TrainingGroupSummary(new TrainingGroupId(groupId), "Žáci")));

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.allowedRegistrationWindow").value("REGULAR"))
                    .andExpect(jsonPath("$.rows", hasSize(3)))
                    .andExpect(jsonPath("$.rows[0].memberId").value(ACTOR_ID))
                    .andExpect(jsonPath("$.groupFilters", hasSize(2)))
                    .andExpect(jsonPath("$.groupFilters[0].id").value(TRAINING_GROUP_ID))
                    .andExpect(jsonPath("$.groupFilters[0].name").value("Žáci"))
                    .andExpect(jsonPath("$.groupFilters[1].id").value(freeGroupId.toString()))
                    .andExpect(jsonPath("$.groupFilters[1].name").value("Rodiče"))
                    .andExpect(jsonPath("$.rows[0].groupFilterIds", hasSize(0)))
                    .andExpect(jsonPath("$.rows[2].groupFilterIds", hasSize(2)))
                    .andExpect(jsonPath("$.rows[1].memberId").value(TRAINEE_1_ID))
                    .andExpect(jsonPath("$.rows[1].groupFilterIds[0]").value(TRAINING_GROUP_ID))
                    .andExpect(jsonPath("$.rows[1]._templates.editRegistration").exists())
                    .andExpect(jsonPath("$.rows[2].memberId").value(TRAINEE_2_ID))
                    .andExpect(jsonPath("$.rows[2]._templates.registerForEvent").exists());
        }
    }

    @Nested
    @DisplayName("member who manages nobody but themself")
    class PlainMember {

        @Test
        @DisplayName("is refused")
        @WithKlabisMockUser(memberId = ACTOR_ID, selfGrants = SelfGrants.MEMBER)
        void isRefused() throws Exception {
            stubOpenEvent();

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("registrationManagement link on the event detail")
    class EventDetailLink {

        private static final String DETAIL = "/api/events/{id}";

        @Test
        @DisplayName("is hidden from a member who may change only their own registration")
        @WithKlabisMockUser(memberId = ACTOR_ID, selfGrants = SelfGrants.MEMBER, authorities = {Authority.EVENTS_READ})
        void hiddenFromPlainMember() throws Exception {
            stubOpenEvent();

            mockMvc.perform(get(DETAIL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.registrationManagement").doesNotExist());
        }

        @Test
        @DisplayName("is offered to a legal guardian while registrations are open")
        @WithKlabisMockUser(userId = ACTOR_ID, memberId = ACTOR_ID, authorities = {Authority.EVENTS_READ},
                targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER,
                        ids = {ACTOR_ID, WARD_ID}))
        void offeredToGuardian() throws Exception {
            stubOpenEvent();

            mockMvc.perform(get(DETAIL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.registrationManagement.href",
                            containsString("/api/events/" + EVENT_ID + "/registration-management")));
        }

        @Test
        @DisplayName("is hidden from a guardian once the deadline has passed")
        @WithKlabisMockUser(userId = ACTOR_ID, memberId = ACTOR_ID, authorities = {Authority.EVENTS_READ},
                targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER,
                        ids = {ACTOR_ID, WARD_ID}))
        void hiddenFromGuardianAfterDeadline() throws Exception {
            stubEvent(LocalDate.now().minusDays(1));

            mockMvc.perform(get(DETAIL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.registrationManagement").doesNotExist());
        }

        @Test
        @DisplayName("is offered to the event coordinator after the deadline")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_READ}, targetGrants = @TargetGrant(
                authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void offeredToCoordinatorAfterDeadline() throws Exception {
            stubEvent(LocalDate.now().minusDays(1));

            mockMvc.perform(get(DETAIL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.registrationManagement").exists());
        }

        @Test
        @DisplayName("is hidden from a coordinator of another event")
        @WithKlabisMockUser(memberId = ACTOR_ID, selfGrants = SelfGrants.MEMBER, authorities = {Authority.EVENTS_READ},
                targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT,
                        ids = OTHER_EVENT_ID))
        void hiddenFromCoordinatorOfAnotherEvent() throws Exception {
            stubOpenEvent();

            mockMvc.perform(get(DETAIL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.registrationManagement").doesNotExist());
        }
    }

    @Nested
    @DisplayName("transport seat status")
    class TransportSeatStatus {

        private void stubBusEvent(com.klabis.events.domain.Capacity capacity) {
            Event event = EventTestDataBuilder.anEventWithId(new EventId(UUID.fromString(EVENT_ID)))
                    .withDate(LocalDate.now().plusDays(30))
                    .withRegistrationDeadline(LocalDate.now().plusDays(10))
                    .withTransportOffer(com.klabis.events.domain.TransportOffer.of(
                            com.klabis.events.domain.TransportMode.CLUB_BUS, capacity))
                    .addRegistration(EventTestDataBuilder.aRegistrationRequestingTransport(
                            id(ADAMEC_ID), java.time.Instant.parse("2026-06-01T10:00:00Z")))
                    .addRegistration(EventTestDataBuilder.aRegistrationRequestingTransport(
                            id(NOVAK_ID), java.time.Instant.parse("2026-06-01T11:00:00Z")))
                    .build();
            event.publish();
            when(eventManagementMock.getEvent(any(), anyBoolean())).thenReturn(event);
            stubAllActiveMembers();
        }

        @Test
        @DisplayName("registered rows carry the seat status when the bus capacity is limited")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void rowsCarryStatus() throws Exception {
            stubBusEvent(com.klabis.events.domain.Capacity.limited(1, com.klabis.events.domain.Substitutes.none()));

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.rows[0].registration.transportChoice").value("WANTS_TRANSPORT"))
                    .andExpect(jsonPath("$.rows[0].registration.transportStatus").value("PLACE"))
                    .andExpect(jsonPath("$.rows[2].registration.transportStatus").value("NONE"))
                    .andExpect(jsonPath("$.rows[1].registration").doesNotExist());
        }

        @Test
        @DisplayName("registered rows carry no seat status without a capacity")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void rowsCarryNoStatusWithoutCapacity() throws Exception {
            stubBusEvent(com.klabis.events.domain.Capacity.unlimited());

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.rows[0].registration.transportChoice").value("WANTS_TRANSPORT"))
                    .andExpect(jsonPath("$.rows[0].registration.transportStatus").doesNotExist());
        }
    }

    @Nested
    @DisplayName("accommodation bed status")
    class AccommodationBedStatus {

        private void stubAccommodationEvent(com.klabis.events.domain.Capacity capacity) {
            Event event = EventTestDataBuilder.anEventWithId(new EventId(UUID.fromString(EVENT_ID)))
                    .withDate(LocalDate.now().plusDays(30))
                    .withRegistrationDeadline(LocalDate.now().plusDays(10))
                    .withSharedAccommodationEnabled(true)
                    .withAccommodationCapacity(capacity)
                    .addRegistration(EventTestDataBuilder.aRegistrationRequestingAccommodation(
                            id(ADAMEC_ID), java.time.Instant.parse("2026-06-01T10:00:00Z")))
                    .addRegistration(EventTestDataBuilder.aRegistrationRequestingAccommodation(
                            id(NOVAK_ID), java.time.Instant.parse("2026-06-01T11:00:00Z")))
                    .build();
            event.publish();
            when(eventManagementMock.getEvent(any(), anyBoolean())).thenReturn(event);
            stubAllActiveMembers();
        }

        @Test
        @DisplayName("registered rows carry the bed status when the accommodation capacity is limited")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void rowsCarryStatus() throws Exception {
            stubAccommodationEvent(com.klabis.events.domain.Capacity.limited(1, com.klabis.events.domain.Substitutes.none()));

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.rows[0].registration.accommodationChoice").value("WANTS_ACCOMMODATION"))
                    .andExpect(jsonPath("$.rows[0].registration.accommodationStatus").value("PLACE"))
                    .andExpect(jsonPath("$.rows[2].registration.accommodationStatus").value("NONE"));
        }

        @Test
        @DisplayName("registered rows carry no bed status without a capacity")
        @WithKlabisMockUser(memberId = ACTOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void rowsCarryNoStatusWithoutCapacity() throws Exception {
            stubAccommodationEvent(com.klabis.events.domain.Capacity.unlimited());

            mockMvc.perform(get(URL, EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.rows[0].registration.accommodationStatus").doesNotExist());
        }
    }
}
