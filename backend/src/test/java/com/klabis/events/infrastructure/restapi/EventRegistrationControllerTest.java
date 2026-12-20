package com.klabis.events.infrastructure.restapi;

import java.time.LocalDateTime;
import com.klabis.common.TargetGrant;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.SelfGrants;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.events.EventsWebMvcTest;
import com.klabis.common.users.Authority;
import com.klabis.events.EventCategory;
import com.klabis.events.EventCategoryId;
import com.klabis.events.EventId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventNotFoundException;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.application.MemberRegistrationBlockedException;
import com.klabis.events.application.MemberRegistrationSanctionPort;
import com.klabis.events.application.RegistrationList;
import com.klabis.events.domain.*;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import com.klabis.sync.domain.SyncPairing;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.domain.SyncTarget;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static com.klabis.events.EventTestDataBuilder.aRegistration;
import static com.klabis.events.EventTestDataBuilder.aRegistrationRequestingTransport;
import static com.klabis.events.EventTestDataBuilder.aRegistrationWithSharedServices;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("Event Registration Controller API Tests")
@EventsWebMvcTest
class EventRegistrationControllerTest {

    @Autowired
    private SyncPairingLookup pairingLookup;

    @org.junit.jupiter.api.BeforeEach
    void stubPairingNoneByDefault() {
        com.klabis.events.EventDetailStubs.delegateToGetEvent(eventManagementServiceMock);
        when(pairingLookup.pairingOf(any())).thenReturn(SyncPairing.NONE);
        com.klabis.events.RegistrationReadStubs.delegateToStubbedEventAndMembers(registrationServiceMock,
                eventManagementServiceMock, membersMock);
    }

    private static final String MEMBER_1_ID = "11111111-1111-1111-1111-111111111111";
    private static final String OTHER_MEMBER_ID = "22222222-2222-2222-2222-222222222222";
    private static final String COORDINATOR_ID = "cccccccc-cccc-cccc-cccc-cccccccccccc";
    private static final String COORDINATED_EVENT_ID = "00000000-0000-0000-0000-0000000000e1";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EventManagementPort eventManagementServiceMock;

    @Autowired
    private EventRegistrationPort registrationServiceMock;

    @Autowired
    private Members membersMock;

    @Autowired
    private MemberRegistrationSanctionPort memberRegistrationSanctionPortMock;

    @Nested
    @DisplayName("POST /api/events/{id}/registrations/{memberId}")
    class RegisterForEventTests {

        @Test
        @DisplayName("should return 201 Created with Location header and no body")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldRegisterMemberForEvent() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(objectMapper.writeValueAsString(command))
                    )
                    .andExpect(status().isCreated());
        }

        @Test
        @DisplayName("2.3 Location header after registration points to /{memberId} not /me")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldReturnLocationHeaderWithMemberIdNotMe() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(objectMapper.writeValueAsString(command))
                    )
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location", containsString(MEMBER_1_ID)))
                    .andExpect(header().string("Location", not(containsString("/me"))));
        }

        @Test
        @DisplayName("member registers themself and Location points to their registration")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void memberRegistersThemselfAndLocationPointsToTheirRegistration() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(objectMapper.writeValueAsString(command))
                    )
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location",
                            containsString("/api/events/" + eventId + "/registrations/" + MEMBER_1_ID)));

            verify(registrationServiceMock).registerMember(eq(new EventId(eventId)),
                    eq(new MemberId(UUID.fromString(MEMBER_1_ID))), any(Event.RegisterCommand.class), any());
        }

        @Test
        @DisplayName("plain member is denied registering another member")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void plainMemberIsDeniedRegisteringAnotherMember() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", eventId, OTHER_MEMBER_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(objectMapper.writeValueAsString(command))
                    )
                    .andExpect(status().isForbidden());

            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("registrations manager registers another member")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void registrationsManagerRegistersAnotherMember() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", eventId, OTHER_MEMBER_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(objectMapper.writeValueAsString(command))
                    )
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location", containsString("/registrations/" + OTHER_MEMBER_ID)));

            verify(registrationServiceMock).registerMember(eq(new EventId(eventId)),
                    eq(new MemberId(UUID.fromString(OTHER_MEMBER_ID))), any(Event.RegisterCommand.class), any());
        }

        @Test
        @DisplayName("sanctioned member is still blocked")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void sanctionedMemberIsStillBlocked() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();

            doThrow(new MemberRegistrationBlockedException(memberId))
                    .when(registrationServiceMock)
                    .registerMember(eq(new EventId(eventId)), eq(memberId), any(Event.RegisterCommand.class), any());

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(objectMapper.writeValueAsString(command))
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 409 Conflict for duplicate registration")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldReturn409ForDuplicateRegistration() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();

            doThrow(new DuplicateRegistrationException(new MemberId(UUID.fromString(MEMBER_1_ID)), new EventId(eventId), "Jarní závod"))
                    .when(registrationServiceMock)
                    .registerMember(eq(new EventId(eventId)), any(MemberId.class), any(Event.RegisterCommand.class), any());

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(objectMapper.writeValueAsString(command))
                    )
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.title").value("Registration Conflict"))
                    .andExpect(jsonPath("$.type").value("/errors/duplicate-registration"))
                    .andExpect(jsonPath("$.eventName").value("Jarní závod"));
        }

        @Test
        @DisplayName("should return 401 for unauthenticated users")
        void shouldReturn401ForUnauthenticatedUser() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(objectMapper.writeValueAsString(command))
                    )
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("should return 403 Forbidden when user has no member profile")
        @WithKlabisMockUser
        void shouldReturn403WhenUserHasNoMemberProfile() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(objectMapper.writeValueAsString(command))
                    )
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.title").value("Forbidden"));
        }

        @Test
        @DisplayName("passes transportChoice / accommodationChoice from the request into the command")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void passesSharedServiceChoicesIntoCommand() throws Exception {
            UUID eventId = UUID.randomUUID();
            String body = """
                    {"siCardNumber":"123456","categoryId":null,"transportChoice":"WANTS_TRANSPORT","accommodationChoice":"WANTS_ACCOMMODATION"}
                    """;

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(body)
                    )
                    .andExpect(status().isCreated());

            ArgumentCaptor<Event.RegisterCommand> captor = ArgumentCaptor.forClass(Event.RegisterCommand.class);
            verify(registrationServiceMock).registerMember(eq(new EventId(eventId)), any(MemberId.class), captor.capture(), any());
            assertThat(captor.getValue().wantsSharedTransport()).isTrue();
            assertThat(captor.getValue().wantsSharedAccommodation()).isTrue();
        }

        @Test
        @DisplayName("defaults both shared-service choices to false when the request omits them")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void defaultsSharedServiceChoicesToFalse() throws Exception {
            UUID eventId = UUID.randomUUID();
            String body = """
                    {"siCardNumber":"123456","categoryId":null}
                    """;

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(body)
                    )
                    .andExpect(status().isCreated());

            ArgumentCaptor<Event.RegisterCommand> captor = ArgumentCaptor.forClass(Event.RegisterCommand.class);
            verify(registrationServiceMock).registerMember(eq(new EventId(eventId)), any(MemberId.class), captor.capture(), any());
            assertThat(captor.getValue().wantsSharedTransport()).isFalse();
            assertThat(captor.getValue().wantsSharedAccommodation()).isFalse();
        }

        @Test
        @DisplayName("passes trimmed notes from the request into the command")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void passesNotesIntoCommand() throws Exception {
            UUID eventId = UUID.randomUUID();
            String body = """
                    {"siCardNumber":"123456","internalNote":"  club note ","orisNote":"oris note"}
                    """;

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(body)
                    )
                    .andExpect(status().isCreated());

            ArgumentCaptor<Event.RegisterCommand> captor = ArgumentCaptor.forClass(Event.RegisterCommand.class);
            verify(registrationServiceMock).registerMember(eq(new EventId(eventId)), any(MemberId.class), captor.capture(), any());
            assertThat(captor.getValue().internalNote().text()).isEqualTo("club note");
            assertThat(captor.getValue().orisNote().text()).isEqualTo("oris note");
        }

        @Test
        @DisplayName("rejects a note longer than 255 characters with 400")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void rejectsOverLengthNote() throws Exception {
            String body = "{\"siCardNumber\":\"123456\",\"orisNote\":\"" + "a".repeat(256) + "\"}";

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(body)
                    )
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.orisNote").exists());

            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("accepts a note of exactly 255 characters")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void acceptsNoteAtMaxLength() throws Exception {
            String body = "{\"siCardNumber\":\"123456\",\"orisNote\":\"" + "a".repeat(255) + "\"}";

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(body)
                    )
                    .andExpect(status().isCreated());
        }
    }

    @Nested
    @DisplayName("DELETE /api/events/{id}/registrations/{memberId}")
    class UnregisterFromEventTests {

        @Test
        @DisplayName("should return 204 No Content when service doesn't throw an exception")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldUnregisterMemberFromEvent() throws Exception {
            UUID eventId = UUID.randomUUID();
            final MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));

            mockMvc.perform(delete("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID))
                    .andExpect(status().isNoContent());

            verify(registrationServiceMock).unregisterMember(eq(new EventId(eventId)), eq(memberId), isNull(), any());
        }

        @Test
        @DisplayName("should return 403 when member unregisters another member without EVENTS:REGISTER_MEMBER")
        @WithKlabisMockUser(memberId = "22222222-2222-2222-2222-222222222222")
        void shouldReturn403WhenMemberUnregistersAnotherMember() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(delete("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("should let user with EVENTS:REGISTER_MEMBER unregister any member")
        @WithKlabisMockUser(memberId = "22222222-2222-2222-2222-222222222222", authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void shouldAllowManagerToUnregisterAnyMember() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(delete("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID))
                    .andExpect(status().isNoContent());

            verify(registrationServiceMock).unregisterMember(eq(new EventId(eventId)), eq(new MemberId(UUID.fromString(MEMBER_1_ID))), isNull(), any());
        }

        @Test
        @DisplayName("should return 404 Not Found when service throws EventNotFoundException")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldRespond404WhenEventNotFoundException() throws Exception {
            UUID eventId = UUID.randomUUID();

            doThrow(new EventNotFoundException(new EventId(eventId))).when(registrationServiceMock)
                    .unregisterMember(any(), any(), any(), any());

            mockMvc.perform(delete("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("should return 401 for unauthenticated users")
        void shouldReturn401ForUnauthenticatedUserOnDelete() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(
                            delete("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                    )
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("should return 403 Forbidden when user has no member profile")
        @WithKlabisMockUser
        void shouldReturn403WhenUserHasNoMemberProfile() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(
                            delete("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                    )
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("GET /api/events/{id}/registrations")
    class ListRegistrationsTests {

        @Test
        @DisplayName("should return list without SI card numbers")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void shouldListRegistrationsWithoutSiCardNumbers() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId member1Id = new MemberId(UUID.randomUUID());
            MemberId member2Id = new MemberId(UUID.randomUUID());
            List<EventRegistration> registrations = List.of(
                    aRegistration(member1Id, SiCardNumber.of("1234")),
                    aRegistration(member2Id, SiCardNumber.of("5678"))
            );
            Event closedEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().minusDays(5))
                    .addRegistrations(registrations)
                    .build();
            closedEvent.publish();
            closedEvent.finish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(closedEvent);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    member1Id, new MemberDto(member1Id.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null),
                    member2Id, new MemberDto(member2Id.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)
            ));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList").isArray())
                    .andExpect(jsonPath("$._embedded.registrationDtoList.length()").value(registrations.size()))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].firstName").value("John"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].siCardNumber").doesNotExist())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[1].siCardNumber").doesNotExist());
        }

        @Test
        @DisplayName("self link href in registration list must not contain URI template syntax")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void selfLinkHrefMustNotContainUriTemplateSyntax() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());
            List<EventRegistration> registrations = List.of(
                    aRegistration(memberId, SiCardNumber.of("1234"))
            );
            Event closedEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().minusDays(5))
                    .addRegistrations(registrations)
                    .build();
            closedEvent.publish();
            closedEvent.finish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(closedEvent);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    memberId, new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)
            ));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.self.href").exists())
                    .andExpect(jsonPath("$._links.self.href").value(not(containsString("{?sort}"))));
        }

        @Test
        @DisplayName("should include category in registration list when registration has category")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void shouldIncludeCategoryInRegistrationList() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());
            EventCategory m21 = EventCategory.create("M21");
            List<EventRegistration> registrations = List.of(
                    aRegistration(memberId, SiCardNumber.of("1234"), m21.id())
            );
            Event closedEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().minusDays(5))
                    .withCategories(List.of(m21))
                    .addRegistrations(registrations)
                    .build();
            closedEvent.publish();
            closedEvent.finish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(closedEvent);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    memberId, new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)
            ));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].category.name").value("M21"));
        }

        @Test
        @DisplayName("should return category as null when registration's categoryId no longer exists on the event (orphaned)")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void shouldReturnNullCategoryWhenOrphaned() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());
            EventCategoryId removedCategoryId = EventCategoryId.generate();
            List<EventRegistration> registrations = List.of(
                    aRegistration(memberId, SiCardNumber.of("1234"), removedCategoryId)
            );
            Event closedEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().minusDays(5))
                    .addRegistrations(registrations)
                    .build();
            closedEvent.publish();
            closedEvent.finish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(closedEvent);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    memberId, new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)
            ));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].category").value(nullValue()));
        }
    }

    @Nested
    @DisplayName("GET /api/events/{id}/registrations — registrationTime privacy (N9)")
    class RegistrationTimePrivacyTests {

        private static final String REGULAR_MEMBER_ID = "eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee";

        @Test
        @DisplayName("coordinator rows carry the registration link, other members' rows of a regular member do not")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = REGULAR_MEMBER_ID)
        void regularMemberRowsOfOthersCarryNoRegistrationLink() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId ownId = new MemberId(UUID.fromString(REGULAR_MEMBER_ID));
            MemberId otherId = new MemberId(UUID.randomUUID());

            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistrations(List.of(
                            aRegistration(ownId, SiCardNumber.of("1234")),
                            aRegistration(otherId, SiCardNumber.of("5678"))))
                    .build();
            event.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    ownId, new MemberDto(ownId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null),
                    otherId, new MemberDto(otherId.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)
            ));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0]._links.self.href").exists())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[1]._links.self").doesNotExist());
        }

        @Test
        @DisplayName("event coordinator rows carry the registration link")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void coordinatorRowsCarryRegistrationLink() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId memberId = new MemberId(UUID.randomUUID());

            Event event = EventTestDataBuilder.anEventWithId(new EventId(eventId))
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistrations(List.of(
                            aRegistration(memberId, SiCardNumber.of("1234"))))
                    .build();
            event.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    memberId, new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)
            ));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0]._links.self.href",
                            containsString("/registrations/" + memberId.value())))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0]._templates.editRegistration.method").value("PUT"));
        }

        @Test
        @DisplayName("regular member does not see registrationTime in registration list")
        @WithKlabisMockUser(memberId = REGULAR_MEMBER_ID)
        void regularMemberDoesNotSeeRegistrationTime() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());
            MemberId coordinatorId = new MemberId(UUID.fromString(COORDINATOR_ID));

            List<EventRegistration> registrations = List.of(
                    aRegistration(memberId, SiCardNumber.of("1234"))
            );
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withCoordinator(coordinatorId)
                    .addRegistrations(registrations)
                    .build();
            event.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    memberId, new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)
            ));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].registrationTime").doesNotExist());
        }

        @Test
        @DisplayName("event coordinator sees registrationTime in registration list")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void eventCoordinatorSeesRegistrationTime() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId memberId = new MemberId(UUID.randomUUID());

            List<EventRegistration> registrations = List.of(
                    aRegistration(memberId, SiCardNumber.of("1234"))
            );
            Event event = EventTestDataBuilder.anEventWithId(new EventId(eventId))
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistrations(registrations)
                    .build();
            event.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    memberId, new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)
            ));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].registrationTime").exists());
        }

        @Test
        @DisplayName("user with EVENTS:REGISTER_MEMBER sees registrationTime in registration list")
        @WithKlabisMockUser(memberId = REGULAR_MEMBER_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void eventsRegistrationsAuthoritySeesRegistrationTime() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());
            MemberId coordinatorId = new MemberId(UUID.fromString(COORDINATOR_ID));

            List<EventRegistration> registrations = List.of(
                    aRegistration(memberId, SiCardNumber.of("1234"))
            );
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withCoordinator(coordinatorId)
                    .addRegistrations(registrations)
                    .build();
            event.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    memberId, new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)
            ));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].registrationTime").exists());
        }
    }

    @Nested
    @DisplayName("Registration Deadline Enforcement")
    class RegistrationDeadlineEnforcementTests {

        @Test
        @DisplayName("POST /registrations returns 400 when service throws BusinessRuleViolationException for expired deadline")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldReturn400WhenRegistrationDeadlinePassed() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();

            doThrow(new com.klabis.common.exceptions.BusinessRuleViolationException("Registration deadline has passed") {})
                    .when(registrationServiceMock)
                    .registerMember(any(), any(), any(), any());

            mockMvc.perform(
                            post("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(objectMapper.writeValueAsString(command))
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("DELETE /registrations/{memberId} returns 400 when service throws BusinessRuleViolationException for expired deadline")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldReturn400WhenUnregistrationDeadlinePassed() throws Exception {
            UUID eventId = UUID.randomUUID();

            doThrow(new com.klabis.common.exceptions.BusinessRuleViolationException("Registration deadline has passed") {})
                    .when(registrationServiceMock)
                    .unregisterMember(any(), any(), any(), any());

            mockMvc.perform(
                            delete("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("PUT /api/events/{eventId}/registrations/{memberId}")
    class EditRegistrationTests {

        @Test
        @DisplayName("4.1 acting user == memberId updates registration and returns 204")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldEditRegistrationAndReturn204WhenActingUserIsOwner() throws Exception {
            UUID eventId = UUID.randomUUID();
            String body = """
                    {"siCardNumber":"123456","categoryId":null}
                    """;

            mockMvc.perform(
                            put("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(body)
                    )
                    .andExpect(status().isNoContent());

            verify(registrationServiceMock).editRegistration(eq(new EventId(eventId)), eq(new MemberId(UUID.fromString(MEMBER_1_ID))), any(Event.EditRegistrationCommand.class), any());
        }

        @Test
        @DisplayName("4.2 PUT by different member returns 403")
        @WithKlabisMockUser(memberId = "22222222-2222-2222-2222-222222222222")
        void shouldReturn403WhenActingUserIsNotOwner() throws Exception {
            UUID eventId = UUID.randomUUID();
            String body = """
                    {"siCardNumber":"123456","categoryId":null}
                    """;

            mockMvc.perform(
                            put("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(body)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("4.3 PUT with invalid SI card number returns 400 with field feedback")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void shouldReturn400WithFieldFeedbackForInvalidSiCardNumber() throws Exception {
            UUID eventId = UUID.randomUUID();
            String body = """
                    {"siCardNumber":"abc","categoryId":null}
                    """;

            mockMvc.perform(
                            put("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(body)
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("4.4 PUT with category not in event category list returns 400")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldReturn400WhenCategoryIsNotInEventList() throws Exception {
            UUID eventId = UUID.randomUUID();
            String unknownCategoryId = UUID.randomUUID().toString();
            String body = """
                    {"siCardNumber":"123456","categoryId":"%s"}
                    """.formatted(unknownCategoryId);

            doThrow(new com.klabis.common.exceptions.BusinessRuleViolationException("Category '" + unknownCategoryId + "' is not available for this event") {})
                    .when(registrationServiceMock)
                    .editRegistration(any(), any(), any(), any());

            mockMvc.perform(
                            put("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(body)
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("3.1 user with EVENTS:REGISTER_MEMBER can PUT another member's registration and it is updated")
        @WithKlabisMockUser(memberId = "22222222-2222-2222-2222-222222222222", authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void shouldAllowEditByEventsRegistrationsAuthorityForNonOwner() throws Exception {
            UUID eventId = UUID.randomUUID();
            String body = """
                    {"siCardNumber":"999888","categoryId":null}
                    """;

            mockMvc.perform(
                            put("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(body)
                    )
                    .andExpect(status().isNoContent());

            verify(registrationServiceMock).editRegistration(
                    eq(new EventId(eventId)),
                    eq(new MemberId(UUID.fromString(MEMBER_1_ID))),
                    any(Event.EditRegistrationCommand.class), any());
        }

        @Test
        @DisplayName("3.2 user without EVENTS:REGISTER_MEMBER (and not the owner) receives 403 on PUT")
        @WithKlabisMockUser(memberId = "22222222-2222-2222-2222-222222222222")
        void shouldReturn403ForNonOwnerWithoutEventsRegistrations() throws Exception {
            UUID eventId = UUID.randomUUID();
            String body = """
                    {"siCardNumber":"999888","categoryId":null}
                    """;

            mockMvc.perform(
                            put("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(body)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("3.3 member without special authority can PUT own registration (owner flow preserved)")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldAllowOwnerToEditOwnRegistrationWithoutSpecialAuthority() throws Exception {
            UUID eventId = UUID.randomUUID();
            String body = """
                    {"siCardNumber":"111222","categoryId":null}
                    """;

            mockMvc.perform(
                            put("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(body)
                    )
                    .andExpect(status().isNoContent());

            verify(registrationServiceMock).editRegistration(
                    eq(new EventId(eventId)),
                    eq(new MemberId(UUID.fromString(MEMBER_1_ID))),
                    any(Event.EditRegistrationCommand.class), any());
        }

        @Test
        @DisplayName("passes transportChoice / accommodationChoice from the request into the command")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void passesSharedServiceChoicesIntoEditCommand() throws Exception {
            UUID eventId = UUID.randomUUID();
            String body = """
                    {"siCardNumber":"123456","categoryId":null,"transportChoice":"WANTS_TRANSPORT","accommodationChoice":"NONE"}
                    """;

            mockMvc.perform(
                            put("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(body)
                    )
                    .andExpect(status().isNoContent());

            ArgumentCaptor<Event.EditRegistrationCommand> captor =
                    ArgumentCaptor.forClass(Event.EditRegistrationCommand.class);
            verify(registrationServiceMock).editRegistration(eq(new EventId(eventId)),
                    eq(new MemberId(UUID.fromString(MEMBER_1_ID))), captor.capture(), any());
            assertThat(captor.getValue().wantsSharedTransport()).isTrue();
            assertThat(captor.getValue().wantsSharedAccommodation()).isFalse();
        }

        @Test
        @DisplayName("passes trimmed notes from the request into the edit command")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void passesNotesIntoEditCommand() throws Exception {
            UUID eventId = UUID.randomUUID();
            String body = """
                    {"siCardNumber":"123456","internalNote":"  club note ","orisNote":"oris note"}
                    """;

            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body))
                    .andExpect(status().isNoContent());

            ArgumentCaptor<Event.EditRegistrationCommand> captor =
                    ArgumentCaptor.forClass(Event.EditRegistrationCommand.class);
            verify(registrationServiceMock).editRegistration(eq(new EventId(eventId)),
                    eq(new MemberId(UUID.fromString(MEMBER_1_ID))), captor.capture(), any());
            assertThat(captor.getValue().internalNote().text()).isEqualTo("club note");
            assertThat(captor.getValue().orisNote().text()).isEqualTo("oris note");
        }

        @Test
        @DisplayName("absent and blank notes reach the command as no note")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void absentAndBlankNotesMeanNoNote() throws Exception {
            UUID eventId = UUID.randomUUID();
            String body = """
                    {"siCardNumber":"123456","orisNote":"   "}
                    """;

            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body))
                    .andExpect(status().isNoContent());

            ArgumentCaptor<Event.EditRegistrationCommand> captor =
                    ArgumentCaptor.forClass(Event.EditRegistrationCommand.class);
            verify(registrationServiceMock).editRegistration(eq(new EventId(eventId)),
                    eq(new MemberId(UUID.fromString(MEMBER_1_ID))), captor.capture(), any());
            assertThat(captor.getValue().internalNote()).isNull();
            assertThat(captor.getValue().orisNote()).isNull();
        }

        @Test
        @DisplayName("user with EVENTS:REGISTER_MEMBER edits another member's notes")
        @WithKlabisMockUser(memberId = "22222222-2222-2222-2222-222222222222", authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void registrationsManagerEditsNotesOfAnotherMember() throws Exception {
            UUID eventId = UUID.randomUUID();
            String body = """
                    {"siCardNumber":"123456","internalNote":"by manager"}
                    """;

            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body))
                    .andExpect(status().isNoContent());

            ArgumentCaptor<Event.EditRegistrationCommand> captor =
                    ArgumentCaptor.forClass(Event.EditRegistrationCommand.class);
            verify(registrationServiceMock).editRegistration(eq(new EventId(eventId)),
                    eq(new MemberId(UUID.fromString(MEMBER_1_ID))), captor.capture(), any());
            assertThat(captor.getValue().internalNote().text()).isEqualTo("by manager");
        }

        @Test
        @DisplayName("rejects a note longer than 255 characters on edit with 400")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void rejectsTooLongNoteOnEdit() throws Exception {
            String body = """
                    {"siCardNumber":"123456","internalNote":"%s"}
                    """.formatted("x".repeat(256));

            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.internalNote").exists());
            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("accepts a note of exactly 255 characters on edit")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void acceptsNoteAtMaxLengthOnEdit() throws Exception {
            String body = """
                    {"siCardNumber":"123456","internalNote":"%s"}
                    """.formatted("x".repeat(255));

            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body))
                    .andExpect(status().isNoContent());
        }
    }

    @Nested
    @DisplayName("GET /api/events/{id}/registrations — sort parameter (N10)")
    class RegistrationSortTests {

        @Test
        @DisplayName("passes the sort parameter to the port and keeps the order it returns")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void passesSortToPortAndKeepsItsOrder() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId member1Id = new MemberId(UUID.randomUUID());
            MemberId member2Id = new MemberId(UUID.randomUUID());
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().minusDays(5))
                    .addRegistrations(List.of(
                            aRegistration(member1Id, SiCardNumber.of("1234")),
                            aRegistration(member2Id, SiCardNumber.of("5678"))))
                    .build();
            event.publish();
            event.finish();
            Map<MemberId, MemberDto> memberIndex = Map.of(
                    member1Id, new MemberDto(member1Id.value(), "Zdeněk", "Smith", "z@example.com", null, LocalDateTime.now(), null),
                    member2Id, new MemberDto(member2Id.value(), "Adam", "Jones", "a@example.com", null, LocalDateTime.now(), null));
            doReturn(new RegistrationList(event, List.of(event.getRegistrations().get(1), event.getRegistrations().get(0)), memberIndex))
                    .when(registrationServiceMock).listRegistrations(new EventId(eventId), "firstName");

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .param("sort", "firstName")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].firstName").value("Adam"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[1].firstName").value("Zdeněk"));
        }
    }

    @Nested
    @DisplayName("GET /api/events/{id}/registrations — edit affordance on acting member row")
    class ListRegistrationsEditAffordanceTests {

        @Test
        @DisplayName("4.8 edit affordance present on acting member row and absent on other rows")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldExposeEditAffordanceOnlyOnActingMemberRow() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId member1Id = new MemberId(UUID.fromString(MEMBER_1_ID));
            MemberId member2Id = new MemberId(UUID.randomUUID());

            List<EventRegistration> registrations = List.of(
                    aRegistration(member1Id, SiCardNumber.of("1234")),
                    aRegistration(member2Id, SiCardNumber.of("5678"))
            );

            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistrations(registrations)
                    .build();
            activeEvent.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(activeEvent);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    member1Id, new MemberDto(member1Id.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null),
                    member2Id, new MemberDto(member2Id.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)
            ));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0]._links.self.href").exists())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0]._templates.editRegistration.method").value("PUT"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[1]._templates").doesNotExist());
        }

        @Test
        @DisplayName("edit affordance absent on all rows when registrations are closed")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void shouldNotExposeEditAffordanceWhenRegistrationsClosed() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId member1Id = new MemberId(UUID.fromString(MEMBER_1_ID));

            List<EventRegistration> registrations = List.of(
                    aRegistration(member1Id, SiCardNumber.of("1234"))
            );

            Event finishedEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().minusDays(5))
                    .addRegistrations(registrations)
                    .build();
            finishedEvent.publish();
            finishedEvent.finish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(finishedEvent);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    member1Id, new MemberDto(member1Id.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)
            ));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0]._templates").doesNotExist());
        }

        @Test
        @DisplayName("4.1 holder of EVENTS:REGISTER_MEMBER sees editRegistration affordance and self-link on EVERY row when registrations are open")
        @WithKlabisMockUser(memberId = "22222222-2222-2222-2222-222222222222", authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void shouldExposeEditAffordanceOnEveryRowForEventsRegistrationsHolder() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId member1Id = new MemberId(UUID.fromString(MEMBER_1_ID));
            MemberId member2Id = new MemberId(UUID.fromString("33333333-3333-3333-3333-333333333333"));

            List<EventRegistration> registrations = List.of(
                    aRegistration(member1Id, SiCardNumber.of("1234")),
                    aRegistration(member2Id, SiCardNumber.of("5678"))
            );

            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistrations(registrations)
                    .build();
            activeEvent.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(activeEvent);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    member1Id, new MemberDto(member1Id.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null),
                    member2Id, new MemberDto(member2Id.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)
            ));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0]._links.self.href").exists())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0]._templates.editRegistration.method").value("PUT"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[1]._links.self.href").exists())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[1]._templates.editRegistration.method").value("PUT"));
        }
    }

    @Nested
    @DisplayName("GET /api/events/{eventId}/registrations/{memberId}")
    class GetRegistrationByMemberIdTests {

        @Test
        @DisplayName("1.1 owner gets 200 with SI card number and self link pointing to /{memberId}")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldReturn200WithSiCardForOwner() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));

            EventRegistration registration = aRegistration(memberId, SiCardNumber.of("123456"));
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistration(registration)
                    .build();
            activeEvent.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(activeEvent);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.firstName").value("John"))
                    .andExpect(jsonPath("$.lastName").value("Doe"))
                    .andExpect(jsonPath("$.siCardNumber").value("123456"))
                    .andExpect(jsonPath("$._links.self.href", containsString(MEMBER_1_ID)))
                    .andExpect(jsonPath("$._links.self.href", not(containsString("/me"))))
                    .andExpect(jsonPath("$._templates.editRegistration.method").value("PUT"))
                    .andExpect(jsonPath("$._templates.unregisterFromEvent.method").value("DELETE"))
                    .andExpect(jsonPath("$._templates.registerForEvent").doesNotExist());
        }

        @Test
        @DisplayName("2.1 user with EVENTS:REGISTER_MEMBER gets 200 with SI card number (non-owner)")
        @WithKlabisMockUser(memberId = "22222222-2222-2222-2222-222222222222", authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void shouldReturn200WithSiCardForEventsRegistrationsAuthority() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId targetMemberId = new MemberId(UUID.fromString(MEMBER_1_ID));

            EventRegistration registration = aRegistration(targetMemberId, SiCardNumber.of("654321"));
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistration(registration)
                    .build();
            activeEvent.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(activeEvent);
            when(membersMock.findById(targetMemberId)).thenReturn(Optional.of(
                    new MemberDto(targetMemberId.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.firstName").value("Jane"))
                    .andExpect(jsonPath("$.siCardNumber").value("654321"));
        }

        @Test
        @DisplayName("user with EVENTS:REGISTER_MEMBER sees unregister template targeting the other member's registration")
        @WithKlabisMockUser(memberId = "22222222-2222-2222-2222-222222222222", authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void shouldOfferUnregisterTemplateToManagerOnForeignRegistration() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId targetMemberId = new MemberId(UUID.fromString(MEMBER_1_ID));

            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistration(aRegistration(targetMemberId, SiCardNumber.of("654321")))
                    .build();
            activeEvent.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(activeEvent);
            when(membersMock.findById(targetMemberId)).thenReturn(Optional.of(
                    new MemberDto(targetMemberId.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.unregisterFromEvent.method").value("DELETE"))
                    .andExpect(jsonPath("$._templates.unregisterFromEvent.target", containsString("/registrations/" + MEMBER_1_ID)));
        }

        @Test
        @DisplayName("2.2 user with only EVENTS:MANAGE (not owner, not EVENTS:REGISTER_MEMBER) gets 403")
        @WithKlabisMockUser(memberId = "22222222-2222-2222-2222-222222222222", authorities = {Authority.EVENTS_MANAGE})
        void shouldReturn403ForNonOwnerWithEventsManageOnly() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("event coordinator gets 200 with SI card number and the edit and unregister templates")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void shouldReturn200ForCoordinatorWithEditTemplates() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId targetMemberId = new MemberId(UUID.fromString(MEMBER_1_ID));

            EventRegistration registration = aRegistration(targetMemberId, SiCardNumber.of("654321"));
            Event activeEvent = EventTestDataBuilder.anEventWithId(new EventId(eventId))
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistration(registration)
                    .build();
            activeEvent.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(activeEvent);
            when(membersMock.findById(targetMemberId)).thenReturn(Optional.of(
                    new MemberDto(targetMemberId.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.siCardNumber").value("654321"))
                    .andExpect(jsonPath("$._links.self.href").exists())
                    .andExpect(jsonPath("$._templates.editRegistration.method").value("PUT"))
                    .andExpect(jsonPath("$._templates.unregisterFromEvent.method").value("DELETE"));
        }

        @Test
        @DisplayName("owner reads both notes back")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void ownerReadsNotes() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            Event event = eventWithNotedRegistration(null, memberId);
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.internalNote").value("club note"))
                    .andExpect(jsonPath("$.orisNote").value("oris note"));
        }

        @Test
        @DisplayName("editRegistration template offers both note inputs limited to 255 characters")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void editTemplateOffersLimitedNoteInputs() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            Event event = eventWithNotedRegistration(null, memberId);
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.editRegistration.properties[?(@.name=='internalNote')].max").value(255))
                    .andExpect(jsonPath("$._templates.editRegistration.properties[?(@.name=='orisNote')].max").value(255));
        }

        @Test
        @DisplayName("event coordinator sees both notes")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void coordinatorReadsNotes() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            Event event = eventWithNotedRegistration(new EventId(eventId), memberId);
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.internalNote").value("club note"))
                    .andExpect(jsonPath("$.orisNote").value("oris note"));
        }

        private Event eventWithNotedRegistration(EventId eventId, MemberId memberId) {
            EventRegistration registration = EventRegistration.reconstruct(UUID.randomUUID(), Instant.now(), EventRegistrationCreateEventRegistrationBuilder.builder().memberId(memberId).siCardNumber(SiCardNumber.of("123456")).internalNote(RegistrationNote.ofNullable("club note")).orisNote(RegistrationNote.ofNullable("oris note")).build(), false);
            var builder = eventId != null ? EventTestDataBuilder.anEventWithId(eventId) : EventTestDataBuilder.anEvent();
            Event event = builder.withDate(LocalDate.now().plusDays(30)).addRegistration(registration).build();
            event.publish();
            return event;
        }

        @Test
        @DisplayName("coordinator of another event gets 403")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void shouldReturn403ForCoordinatorOfAnotherEvent() throws Exception {
            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("1.3 non-owner without any special authority gets 403")
        @WithKlabisMockUser(memberId = "22222222-2222-2222-2222-222222222222")
        void shouldReturn403ForNonOwnerWithoutEventsManage() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("RegistrationDto carries the member's stored shared-service choices when the event offers them")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void registrationDtoCarriesStoredChoicesWhenOffered() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));

            EventRegistration registration = aRegistrationWithSharedServices(memberId, SiCardNumber.of("123456"), true, false);
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withSharedTransportEnabled(true)
                    .withSharedAccommodationEnabled(true)
                    .addRegistration(registration)
                    .build();
            activeEvent.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(activeEvent);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportChoice").value("WANTS_TRANSPORT"))
                    .andExpect(jsonPath("$.accommodationChoice").value("NONE"));
        }

        @Test
        @DisplayName("RegistrationDto omits a shared-service choice when the event does not offer it")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void registrationDtoOmitsChoiceWhenNotOffered() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));

            EventRegistration registration = aRegistrationWithSharedServices(memberId, SiCardNumber.of("123456"), true, true);
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withSharedTransportEnabled(true)
                    .withSharedAccommodationEnabled(false)
                    .addRegistration(registration)
                    .build();
            activeEvent.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(activeEvent);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportChoice").value("WANTS_TRANSPORT"))
                    .andExpect(jsonPath("$.accommodationChoice").doesNotExist());
        }

        @Test
        @DisplayName("1.4 returns 404 when member is not registered for the event")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldReturn404WhenMemberNotRegistered() throws Exception {
            UUID eventId = UUID.randomUUID();

            Event eventWithoutRegistration = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .build();
            eventWithoutRegistration.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(eventWithoutRegistration);

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.title").value("Resource Not Found"));
        }

    }

    @Nested
    @DisplayName("GET /api/events/{eventId}/registrations/{memberId}?newRegistration=true — SI prefill defaults (N2)")
    class NewRegistrationDefaultsTests {

        @Test
        @DisplayName("new=true for memberId == principal returns 200 with prefill from profile and registerForEvent affordance")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_READ})
        void shouldReturn200WithPrefillWhenPrincipalMatchesMemberId() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));

            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withCategoryNames("M21", "W21")
                    .build();
            activeEvent.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(activeEvent);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, null, "123456")));

            List<EventCategory> categories = activeEvent.getCategories();

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .param("newRegistration", "true")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.siCardNumber").value("123456"))
                    .andExpect(jsonPath("$.firstName").value("John"))
                    .andExpect(jsonPath("$._templates.registerForEvent.method").value("POST"))
                    .andExpect(jsonPath("$._templates.registerForEvent.target", containsString("/registrations")))
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='categoryId')].options.inline").isArray())
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='categoryId')].options.inline[0].value")
                            .value(categories.get(0).id().toString()))
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='categoryId')].options.inline[0].prompt")
                            .value("M21"))
                    .andExpect(jsonPath("$._templates.editRegistration").doesNotExist())
                    .andExpect(jsonPath("$._templates.unregisterFromEvent").doesNotExist())
                    .andExpect(jsonPath("$._links.event.href").exists());
        }
        @Test
        @DisplayName("new=true for member blocked by sanction returns 200 without registerForEvent affordance")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldNotOfferRegisterForEventWhenMemberIsBlocked() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));

            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .build();
            activeEvent.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(activeEvent);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, null, "123456")));
            when(memberRegistrationSanctionPortMock.isMemberBlocked(memberId)).thenReturn(true);

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .param("newRegistration", "true")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates").doesNotExist());
        }

        @Test
        @DisplayName("new=true returns 403 when the application denies the defaults")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = OTHER_MEMBER_ID)
        void shouldReturn403WhenApplicationDeniesDefaults() throws Exception {
            doThrow(new org.springframework.security.access.AccessDeniedException("denied"))
                    .when(registrationServiceMock).registrationDefaults(any(), any());

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID)
                                    .param("newRegistration", "true")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("new=true unauthenticated returns 401")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .param("newRegistration", "true")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("new=false on non-existing registration still returns 404 (regression)")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldReturn404WhenNewFalseAndNoRegistration() throws Exception {
            UUID eventId = UUID.randomUUID();

            Event eventWithoutRegistration = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .build();
            eventWithoutRegistration.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(eventWithoutRegistration);

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .param("newRegistration", "false")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("new=true for member without siCardNumber in profile returns 200 with empty siCardNumber value (no error)")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldReturn200WithNullSiCardWhenMemberHasNoSiCard() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));

            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .build();
            activeEvent.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(activeEvent);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                                    .param("newRegistration", "true")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.siCardNumber").doesNotExist());
        }

    }

    @Nested
    @DisplayName("GET /api/events/{id}/registrations — recordTransaction affordance (finance)")
    class RecordTransactionAffordanceTests {

        @Test
        @DisplayName("1.1 user with FINANCE:MANAGE sees recordTransaction link on every registration row")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldExposeRecordTransactionLinkForFinanceManager() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId member1Id = new MemberId(UUID.randomUUID());
            MemberId member2Id = new MemberId(UUID.randomUUID());

            List<EventRegistration> registrations = List.of(
                    aRegistration(member1Id, SiCardNumber.of("1234")),
                    aRegistration(member2Id, SiCardNumber.of("5678"))
            );
            Event publishedEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistrations(registrations)
                    .build();
            publishedEvent.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(publishedEvent);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    member1Id, new MemberDto(member1Id.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null),
                    member2Id, new MemberDto(member2Id.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)
            ));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0]._links.recordTransaction.href")
                            .value(containsString("/api/members/" + member1Id.value() + "/account")))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[1]._links.recordTransaction.href")
                            .value(containsString("/api/members/" + member2Id.value() + "/account")));
        }

        @Test
        @DisplayName("1.2 user WITHOUT FINANCE:MANAGE does not see recordTransaction link on registration rows")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void shouldNotExposeRecordTransactionLinkWithoutFinanceManage() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId member1Id = new MemberId(UUID.randomUUID());

            List<EventRegistration> registrations = List.of(
                    aRegistration(member1Id, SiCardNumber.of("1234"))
            );
            Event publishedEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistrations(registrations)
                    .build();
            publishedEvent.publish();

            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(publishedEvent);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    member1Id, new MemberDto(member1Id.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)
            ));

            mockMvc.perform(
                            get("/api/events/{eventId}/registrations", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0]._links.recordTransaction").doesNotExist());
        }
    }

    @Nested
    @DisplayName("SI card number and rental request")
    class SiPolicyTests {

        @Test
        @DisplayName("POST without siCardNumber and with wantsToRentSi passes both to the service")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void registerPassesRentalWithoutSiNumber() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(post("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"wantsToRentSi\":true}"))
                    .andExpect(status().isCreated());

            ArgumentCaptor<Event.RegisterCommand> captor = ArgumentCaptor.forClass(Event.RegisterCommand.class);
            verify(registrationServiceMock).registerMember(eq(new EventId(eventId)), any(MemberId.class), captor.capture(), any());
            assertThat(captor.getValue().siCardNumber()).isNull();
            assertThat(captor.getValue().wantsToRentSi()).isTrue();
        }

        @Test
        @DisplayName("POST returns the domain's 'required' error for REQUIRED without number or rental")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void registerReturnsRequiredError() throws Exception {
            doThrow(new com.klabis.common.exceptions.BusinessRuleViolationException("SI card number is required") {})
                    .when(registrationServiceMock)
                    .registerMember(any(), any(), any(), any());

            mockMvc.perform(post("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail", containsString("SI card number is required")));
        }

        @Test
        @DisplayName("POST rejects an SI card number outside 4-8 digits")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void registerRejectsMalformedSiNumber() throws Exception {
            mockMvc.perform(post("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"siCardNumber\":\"123\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("PUT without siCardNumber and with wantsToRentSi passes both to the service")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void editPassesRentalWithoutSiNumber() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"wantsToRentSi\":true}"))
                    .andExpect(status().isNoContent());

            ArgumentCaptor<Event.EditRegistrationCommand> captor = ArgumentCaptor.forClass(Event.EditRegistrationCommand.class);
            verify(registrationServiceMock).editRegistration(eq(new EventId(eventId)),
                    eq(new MemberId(UUID.fromString(MEMBER_1_ID))), captor.capture(), any());
            assertThat(captor.getValue().siCardNumber()).isNull();
            assertThat(captor.getValue().wantsToRentSi()).isTrue();
        }

        @Test
        @DisplayName("PUT returns the domain's 'required' error when SI values are cleared")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void editReturnsRequiredError() throws Exception {
            doThrow(new com.klabis.common.exceptions.BusinessRuleViolationException("SI card number is required") {})
                    .when(registrationServiceMock)
                    .editRegistration(any(), any(), any(), any());

            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail", containsString("SI card number is required")));
        }

        @Test
        @DisplayName("GET registration without SI number shows the rental request and both templates carry optional SI properties")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void getRegistrationWithoutSiNumber() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            EventRegistration registration = EventRegistration.reconstruct(UUID.randomUUID(), Instant.now(),
                    EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(memberId).wantsToRentSi(true).build(), false);
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistration(registration)
                    .build();
            event.publish();
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.siCardNumber").doesNotExist())
                    .andExpect(jsonPath("$.wantsToRentSi").value(true))
                    .andExpect(jsonPath("$._templates.editRegistration.properties[?(@.name=='siCardNumber')]").exists())
                    .andExpect(jsonPath("$._templates.editRegistration.properties[?(@.name=='siCardNumber')].required").isEmpty())
                    .andExpect(jsonPath("$._templates.editRegistration.properties[?(@.name=='wantsToRentSi')]").exists());
        }

        @Test
        @DisplayName("registration defaults template carries both SI properties with siCardNumber not required")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_READ})
        void registerTemplateCarriesSiProperties() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            Event event = EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(30)).build();
            event.publish();
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, null, "123456")));

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .param("newRegistration", "true")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='siCardNumber')]").exists())
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='siCardNumber')].required").isEmpty())
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='wantsToRentSi')]").exists());
        }
    }


    @Nested
    @DisplayName("missingInOris visibility")
    class MissingInOrisVisibility {

        private static final String REGULAR_MEMBER_ID = "eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee";

        private Event eventWithMissingRegistration(EventId eventId, MemberId memberId) {
            EventRegistration registration = EventRegistration.reconstruct(UUID.randomUUID(), Instant.now(),
                    EventRegistrationCreateEventRegistrationBuilder.builder().memberId(memberId)
                            .siCardNumber(SiCardNumber.of("123456")).build(), true);
            Event event = EventTestDataBuilder.anEventWithId(eventId)
                    .withDate(LocalDate.now().plusDays(30)).addRegistration(registration).build();
            event.publish();
            return event;
        }

        private void stubListing(Event event, MemberId memberId) {
            when(eventManagementServiceMock.getEvent(event.getId(), false)).thenReturn(event);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    memberId, new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));
        }

        @Test
        @DisplayName("event coordinator sees the mark in the registration list")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void coordinatorSeesMarkInList() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId memberId = new MemberId(UUID.randomUUID());
            stubListing(eventWithMissingRegistration(new EventId(eventId), memberId), memberId);

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].missingInOris").value(true));
        }

        @Test
        @DisplayName("user with EVENTS:REGISTER_MEMBER sees the mark in the registration list")
        @WithKlabisMockUser(memberId = REGULAR_MEMBER_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void registrationsAuthoritySeesMarkInList() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());
            stubListing(eventWithMissingRegistration(new EventId(eventId), memberId), memberId);

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].missingInOris").value(true));
        }

        @Test
        @DisplayName("other members do not see the mark in the registration list")
        @WithKlabisMockUser(memberId = REGULAR_MEMBER_ID)
        void otherMemberDoesNotSeeMarkInList() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());
            stubListing(eventWithMissingRegistration(new EventId(eventId), memberId), memberId);

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].missingInOris").doesNotExist());
        }

        @Test
        @DisplayName("the registered member sees the mark on the detail of their registration")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void ownerSeesMarkOnDetail() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            Event event = eventWithMissingRegistration(new EventId(eventId), memberId);
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.missingInOris").value(true));
        }

        @Test
        @DisplayName("an ordinary registration reads as not missing on the detail")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void ordinaryRegistrationIsNotMissing() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            Event event = EventTestDataBuilder.anEventWithId(new EventId(eventId))
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistration(aRegistration(memberId, SiCardNumber.of("123456"))).build();
            event.publish();
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.missingInOris").value(false));
        }
    }

    @Nested
    @DisplayName("excused flag and reason")
    class ExcuseVisibility {

        private static final String REGULAR_MEMBER_ID = "eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee";

        private Event eventWithExcusedRegistration(EventId eventId, MemberId memberId) {
            EventRegistration registration = EventRegistration.reconstruct(UUID.randomUUID(), Instant.now(),
                    EventRegistrationCreateEventRegistrationBuilder.builder().memberId(memberId)
                            .siCardNumber(SiCardNumber.of("123456")).build(), false,
                    new Excuse(ExcuseReason.of("Nemoc"), Instant.now()), false);
            Event event = EventTestDataBuilder.anEventWithId(eventId)
                    .withDate(LocalDate.now().plusDays(30)).addRegistration(registration).build();
            event.publish();
            return event;
        }

        private void stubListing(Event event, MemberId memberId) {
            when(eventManagementServiceMock.getEvent(event.getId(), false)).thenReturn(event);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    memberId, new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));
        }

        private void stubDetail(Event event, MemberId memberId) {
            when(eventManagementServiceMock.getEvent(event.getId(), false)).thenReturn(event);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));
        }

        @Test
        @DisplayName("ordinary member sees the excused flag without the reason in the list")
        @WithKlabisMockUser(memberId = REGULAR_MEMBER_ID)
        void ordinaryMemberSeesFlagWithoutReasonInList() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());
            stubListing(eventWithExcusedRegistration(new EventId(eventId), memberId), memberId);

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].excused").value(true))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].excuseReason").doesNotExist());
        }

        @Test
        @DisplayName("event coordinator sees the flag and the reason in the list")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void coordinatorSeesFlagAndReasonInList() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId memberId = new MemberId(UUID.randomUUID());
            stubListing(eventWithExcusedRegistration(new EventId(eventId), memberId), memberId);

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].excused").value(true))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].excuseReason").value("Nemoc"));
        }

        @Test
        @DisplayName("registrations manager sees the reason in the list")
        @WithKlabisMockUser(memberId = REGULAR_MEMBER_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void registrationsManagerSeesReasonInList() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());
            stubListing(eventWithExcusedRegistration(new EventId(eventId), memberId), memberId);

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].excuseReason").value("Nemoc"));
        }

        @Test
        @DisplayName("not excused registration reads as not excused without a reason")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void notExcusedHasNoReason() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId memberId = new MemberId(UUID.randomUUID());
            Event event = EventTestDataBuilder.anEventWithId(new EventId(eventId))
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistration(aRegistration(memberId, SiCardNumber.of("1234"))).build();
            event.publish();
            stubListing(event, memberId);

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].excused").value(false))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].excuseReason").doesNotExist());
        }

        @Test
        @DisplayName("the registered member sees the flag without the reason on the detail")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void ownerSeesFlagWithoutReasonOnDetail() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            stubDetail(eventWithExcusedRegistration(new EventId(eventId), memberId), memberId);

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.excused").value(true))
                    .andExpect(jsonPath("$.excuseReason").doesNotExist());
        }

        @Test
        @DisplayName("event coordinator sees the flag and the reason on the detail")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void coordinatorSeesFlagAndReasonOnDetail() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId memberId = new MemberId(UUID.randomUUID());
            stubDetail(eventWithExcusedRegistration(new EventId(eventId), memberId), memberId);

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, memberId.value())
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.excused").value(true))
                    .andExpect(jsonPath("$.excuseReason").value("Nemoc"));
        }
    }

    @Nested
    @DisplayName("GET registration - sync link")
    class SyncLinkTests {

        private Event eventWithRegistration(UUID eventId, MemberId memberId) {
            Event event = EventTestDataBuilder.anEventWithId(new EventId(eventId))
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistration(aRegistration(memberId, SiCardNumber.of("123456")))
                    .build();
            event.publish();
            return event;
        }

        private void enroll(UUID eventId, MemberId memberId) {
            when(pairingLookup.pairingOf(any())).thenReturn(SyncPairing.ACTIVE);
        }

        @Test
        @DisplayName("owner gets the sync link for an enrolled registration without SYNC:MANAGE")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void ownerGetsSyncLink() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false))
                    .thenReturn(eventWithRegistration(eventId, memberId));
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));
            enroll(eventId, memberId);

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.sync.href",
                            matchesPattern("(?i).*/api/event[-_]registrations/.+/sync")));
        }

        @Test
        @DisplayName("coordinator gets the sync link for an enrolled registration")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void coordinatorGetsSyncLink() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false))
                    .thenReturn(eventWithRegistration(eventId, memberId));
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)));
            enroll(eventId, memberId);

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.sync.href").exists());
        }

        @Test
        @DisplayName("registration that is not enrolled has no sync link")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void notEnrolledHasNoSyncLink() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false))
                    .thenReturn(eventWithRegistration(eventId, memberId));
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));
            when(pairingLookup.pairingOf(any())).thenReturn(SyncPairing.NONE);

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.sync").doesNotExist());
        }

        @Test
        @DisplayName("prefill response for a not-yet-existing registration has no sync link")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void prefillHasNoSyncLink() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            Event event = EventTestDataBuilder.anEventWithId(new EventId(eventId))
                    .withDate(LocalDate.now().plusDays(30)).build();
            event.publish();
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));
            enroll(eventId, memberId);

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .param("newRegistration", "true")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.sync").doesNotExist());
        }

        @Test
        @DisplayName("list row gets the sync link only when that registration is enrolled")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void listRowSyncLinkOnlyForEnrolledRows() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId enrolledMember = new MemberId(UUID.fromString(MEMBER_1_ID));
            MemberId otherMember = new MemberId(UUID.randomUUID());
            Event event = EventTestDataBuilder.anEventWithId(new EventId(eventId))
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistrations(List.of(
                            aRegistration(enrolledMember, SiCardNumber.of("1234")),
                            aRegistration(otherMember, SiCardNumber.of("5678"))))
                    .build();
            event.publish();
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    enrolledMember, new MemberDto(enrolledMember.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null),
                    otherMember, new MemberDto(otherMember.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)));
            when(pairingLookup.pairingOf(any())).thenAnswer(inv -> {
                SyncTarget target = inv.getArgument(0);
                return target.entityId().contains(enrolledMember.value().toString())
                        ? SyncPairing.ACTIVE : SyncPairing.NONE;
            });

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='John')]._links.sync.href").exists())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='Jane')]._links.sync").doesNotExist());
        }
    }

    @Nested
    @DisplayName("EVENTS:REGISTER_MEMBER over members decides access to a member's registration")
    class RegisterMemberOverMemberTests {

        private static final String OTHER_USER_ID = "22222222-2222-2222-2222-222222222222";
        private static final String SELF_GRANT_ONLY_OWNER = MEMBER_1_ID;

        private Event activeEventWithRegistrationOf(UUID eventId, MemberId memberId) {
            Event event = EventTestDataBuilder.anEventWithId(new EventId(eventId))
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistration(aRegistration(memberId, SiCardNumber.of("654321")))
                    .build();
            event.publish();
            return event;
        }

        private void stubMember(MemberId memberId, String chip) {
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), chip)));
        }

        @Test
        @DisplayName("holder of the authority over that member only gets the registration")
        @WithKlabisMockUser(memberId = OTHER_USER_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = MEMBER_1_ID))
        void shouldGetRegistrationWhenAuthorityHeldOverMember() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false))
                    .thenReturn(activeEventWithRegistrationOf(eventId, memberId));
            stubMember(memberId, null);

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.siCardNumber").value("654321"))
                    .andExpect(jsonPath("$._templates.editRegistration.method").value("PUT"))
                    .andExpect(jsonPath("$._templates.unregisterFromEvent.method").value("DELETE"));
        }

        @Test
        @DisplayName("the registered member without the authority is denied reading the registration")
        @WithKlabisMockUser(memberId = SELF_GRANT_ONLY_OWNER)
        void shouldDenyGetToMemberWithoutAuthority() throws Exception {
            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("the registered member without the authority is denied editing the registration")
        @WithKlabisMockUser(memberId = SELF_GRANT_ONLY_OWNER)
        void shouldDenyEditToMemberWithoutAuthority() throws Exception {
            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"siCardNumber\":\"111222\",\"categoryId\":null}"))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("the registered member without the authority is denied unregistering")
        @WithKlabisMockUser(memberId = SELF_GRANT_ONLY_OWNER)
        void shouldDenyUnregisterToMemberWithoutAuthority() throws Exception {
            mockMvc.perform(delete("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("holder of the authority over that member only edits and unregisters it")
        @WithKlabisMockUser(memberId = OTHER_USER_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = MEMBER_1_ID))
        void shouldEditAndUnregisterWhenAuthorityHeldOverMember() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"siCardNumber\":\"111222\",\"categoryId\":null}"))
                    .andExpect(status().isNoContent());
            mockMvc.perform(delete("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("holder of the authority over another member is denied")
        @WithKlabisMockUser(memberId = OTHER_USER_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = OTHER_USER_ID))
        void shouldDenyWhenAuthorityHeldOverDifferentMember() throws Exception {
            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("registrations manager gets registration defaults of another member with that member's SI card")
        @WithKlabisMockUser(memberId = OTHER_USER_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void shouldGetDefaultsOfAnotherMemberForManager() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            Event event = EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(30)).build();
            event.publish();
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            stubMember(memberId, "777888");

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .param("newRegistration", "true")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.firstName").value("Jane"))
                    .andExpect(jsonPath("$.siCardNumber").value("777888"))
                    .andExpect(jsonPath("$._templates.registerForEvent.target",
                            endsWith("/registrations/" + MEMBER_1_ID)));
        }

        @Test
        @DisplayName("a member gets their own registration defaults with the register template")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldGetOwnDefaultsWithRegisterTemplate() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            Event event = EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(30)).build();
            event.publish();
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            stubMember(memberId, "777888");

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .param("newRegistration", "true")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.registerForEvent.method").value("POST"));
        }

        @Test
        @DisplayName("a member's own row in the registrations list hides registrationTime and missingInOris")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void shouldHideEventWideFieldsOnOwnRowOfList() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId ownId = new MemberId(UUID.fromString(MEMBER_1_ID));
            MemberId otherId = new MemberId(UUID.randomUUID());
            Instant earlier = Instant.now().minus(10, ChronoUnit.MINUTES);
            EventRegistration ownMissing = EventRegistration.reconstruct(UUID.randomUUID(), Instant.now(),
                    EventRegistrationCreateEventRegistrationBuilder.builder().memberId(ownId)
                            .siCardNumber(SiCardNumber.of("123456")).build(), true);
            EventRegistration other = aRegistration(otherId, SiCardNumber.of("5678"), earlier);
            Event event = EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(30))
                    .addRegistrations(List.of(ownMissing, other))
                    .build();
            event.publish();
            doReturn(new RegistrationList(event, List.of(other, ownMissing), Map.of(
                    ownId, new MemberDto(ownId.value(), "Own", "Member", "o@example.com", null, LocalDateTime.now(), null),
                    otherId, new MemberDto(otherId.value(), "Other", "Member", "x@example.com", null, LocalDateTime.now(), null))))
                    .when(registrationServiceMock).listRegistrations(new EventId(eventId), "registrationTime");

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .param("sort", "registrationTime")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[*].registrationTime").doesNotExist())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[*].missingInOris").doesNotExist())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].firstName").value("Other"));
        }

        @Test
        @DisplayName("holder of the authority over that member gets its registration defaults")
        @WithKlabisMockUser(memberId = OTHER_USER_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = MEMBER_1_ID))
        void shouldGetDefaultsWhenAuthorityHeldOverMember() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            Event event = EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(30)).build();
            event.publish();
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            stubMember(memberId, "777888");

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .param("newRegistration", "true")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.siCardNumber").value("777888"));
        }

        @Test
        @DisplayName("event coordinator is offered edit and unregister on the registration detail")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void shouldOfferEditAndUnregisterToCoordinatorOnDetail() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId memberId = new MemberId(UUID.fromString(MEMBER_1_ID));
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false))
                    .thenReturn(activeEventWithRegistrationOf(eventId, memberId));
            stubMember(memberId, null);

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.editRegistration.method").value("PUT"))
                    .andExpect(jsonPath("$._templates.unregisterFromEvent.method").value("DELETE"));
        }

        @Test
        @DisplayName("event coordinator is offered edit on every row of the registrations list")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void shouldOfferEditToCoordinatorOnEveryListRow() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId first = new MemberId(UUID.fromString(MEMBER_1_ID));
            MemberId second = new MemberId(UUID.fromString(OTHER_MEMBER_ID));
            Event event = EventTestDataBuilder.anEventWithId(new EventId(eventId)).withDate(LocalDate.now().plusDays(30))
                    .addRegistrations(List.of(aRegistration(first, SiCardNumber.of("111111")),
                            aRegistration(second, SiCardNumber.of("222222"))))
                    .build();
            event.publish();
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    first, new MemberDto(first.value(), "Jane", "Smith", "j@example.com", null, LocalDateTime.now(), null),
                    second, new MemberDto(second.value(), "John", "Doe", "d@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList.length()").value(2))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0]._templates.editRegistration.method").value("PUT"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[1]._templates.editRegistration.method").value("PUT"));
        }
    }

    @Nested
    @DisplayName("Coordinator manages registrations of any member on their event")
    class CoordinatorManagesRegistrationsTests {

        private static final String OTHER_EVENT_ID = "00000000-0000-0000-0000-0000000000e2";

        @Test
        @DisplayName("coordinator registers any member on their event")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void shouldRegisterAnyMemberOnCoordinatedEvent() throws Exception {
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();

            mockMvc.perform(post("/api/events/{eventId}/registrations/{memberId}", COORDINATED_EVENT_ID, MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(objectMapper.writeValueAsString(command)))
                    .andExpect(status().isCreated());
        }

        @Test
        @DisplayName("coordinator edits any member's registration on their event")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void shouldEditAnyRegistrationOnCoordinatedEvent() throws Exception {
            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}", COORDINATED_EVENT_ID, MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"siCardNumber\":\"111222\",\"categoryId\":null}"))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("coordinator unregisters any member from their event")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void shouldUnregisterAnyMemberFromCoordinatedEvent() throws Exception {
            mockMvc.perform(delete("/api/events/{eventId}/registrations/{memberId}", COORDINATED_EVENT_ID, MEMBER_1_ID)
                            .contentType("application/json")
                            .content("{\"reason\":\"Nemoc\"}"))
                    .andExpect(status().isNoContent());

            verify(registrationServiceMock).unregisterMember(
                    eq(new EventId(UUID.fromString(COORDINATED_EVENT_ID))), eq(new MemberId(UUID.fromString(MEMBER_1_ID))),
                    eq("Nemoc"), any());
        }

        static Stream<Arguments> changesOnAnotherEvent() {
            return Stream.of(
                    Arguments.of("register", HttpMethod.POST, "{\"siCardNumber\":\"123456\"}"),
                    Arguments.of("edit", HttpMethod.PUT, "{\"siCardNumber\":\"111222\",\"categoryId\":null}"),
                    Arguments.of("unregister", HttpMethod.DELETE, "{\"reason\":\"Nemoc\"}"));
        }

        @ParameterizedTest(name = "coordinator of another event is refused to {0}")
        @MethodSource("changesOnAnotherEvent")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void shouldRefuseCoordinatorOfAnotherEvent(String action, HttpMethod method, String body) throws Exception {
            mockMvc.perform(request(method, "/api/events/{eventId}/registrations/{memberId}", OTHER_EVENT_ID, MEMBER_1_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(registrationServiceMock);
        }
    }

    @Nested
    @DisplayName("Offered actions after the registration deadline")
    class OfferedActionsAfterDeadlineTests {

        private static final String REGULAR_MEMBER_ID = "eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee";

        private Event lateEvent(UUID eventId, MemberId registered) {
            Event event = EventTestDataBuilder.anEventWithId(new EventId(eventId))
                    .withDate(LocalDate.now().plusDays(30))
                    .withRegistrationDeadlines(RegistrationDeadlines.single(LocalDate.now().minusDays(1)))
                    .addRegistrations(List.of(aRegistration(registered, SiCardNumber.of("1234"))))
                    .build();
            event.publish();
            when(eventManagementServiceMock.getEvent(eq(new EventId(eventId)), anyBoolean())).thenReturn(event);
            when(membersMock.findByIds(any())).thenReturn(Map.of(
                    registered, new MemberDto(registered.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));
            when(membersMock.findById(registered)).thenReturn(java.util.Optional.of(
                    new MemberDto(registered.value(), "John", "Doe", "john@example.com", null, LocalDateTime.now(), null)));
            return event;
        }

        enum LateChangesHolder {
            COORDINATOR_OF_EVENT {
                RequestPostProcessor token(UUID eventId) {
                    return authentication(KlabisAuthenticationFactory.createAuthenticationToken(
                            JwtParams.member(UUID.fromString(COORDINATOR_ID)),
                            TestSnapshots.of(Set.of(), Map.of(Authority.EVENTS_MANAGE_REGISTRATIONS, Set.of(TargetRef.event(eventId))))));
                }
            },
            REGISTRATIONS_MANAGER {
                RequestPostProcessor token(UUID eventId) {
                    return authentication(KlabisAuthenticationFactory.createAuthenticationToken(
                            JwtParams.member(UUID.fromString(REGULAR_MEMBER_ID)).withAuthorities(Authority.EVENTS_REGISTER_MEMBER)));
                }
            };

            abstract RequestPostProcessor token(UUID eventId);
        }

        @ParameterizedTest
        @EnumSource(LateChangesHolder.class)
        @DisplayName("holder of registration management is offered edit and unregister on registration rows and detail")
        void holderIsOfferedEditAndUnregister(LateChangesHolder holder) throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId registered = new MemberId(UUID.randomUUID());
            lateEvent(eventId, registered);

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .with(holder.token(eventId)).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0]._templates.editRegistration.method").value("PUT"));

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, registered.value())
                            .with(holder.token(eventId)).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.editRegistration.method").value("PUT"))
                    .andExpect(jsonPath("$._templates.unregisterFromEvent.method").value("DELETE"));
        }

        @Test
        @DisplayName("registrations manager is offered the register template for a member who is not registered")
        void managerIsOfferedRegister() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId notRegistered = new MemberId(UUID.randomUUID());
            lateEvent(eventId, new MemberId(UUID.randomUUID()));
            when(membersMock.findById(notRegistered)).thenReturn(java.util.Optional.of(
                    new MemberDto(notRegistered.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)));

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}?newRegistration=true", eventId, notRegistered.value())
                            .with(LateChangesHolder.REGISTRATIONS_MANAGER.token(eventId)).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.registerForEvent.method").value("POST"));
        }

        @Test
        @DisplayName("self-registered member is offered neither edit nor unregister on own registration")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = REGULAR_MEMBER_ID)
        void selfRegisteredMemberIsNotOfferedChanges() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId own = new MemberId(UUID.fromString(REGULAR_MEMBER_ID));
            lateEvent(eventId, own);

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, own.value())
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.editRegistration").doesNotExist())
                    .andExpect(jsonPath("$._templates.unregisterFromEvent").doesNotExist());
        }

        @Test
        @DisplayName("event detail offers the new registration to a registrations manager but not to a regular member")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = REGULAR_MEMBER_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER, Authority.EVENTS_READ})
        void eventDetailOffersRegistrationToManager() throws Exception {
            UUID eventId = UUID.randomUUID();
            lateEvent(eventId, new MemberId(UUID.randomUUID()));

            mockMvc.perform(get("/api/events/{id}", eventId).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.newRegistration.href").exists())
                    .andExpect(jsonPath("$._templates.registerForEvent").exists());
        }

        @Test
        @DisplayName("event detail does not offer the new registration to a regular member")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = REGULAR_MEMBER_ID, authorities = {Authority.EVENTS_READ})
        void eventDetailDoesNotOfferRegistrationToRegularMember() throws Exception {
            UUID eventId = UUID.randomUUID();
            lateEvent(eventId, new MemberId(UUID.randomUUID()));

            mockMvc.perform(get("/api/events/{id}", eventId).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.newRegistration").doesNotExist())
                    .andExpect(jsonPath("$._templates.registerForEvent").doesNotExist());
        }
    }
    @Nested
    @DisplayName("reason when unregistering another member")
    class UnregisterReasonTests {

        private Event eventWithRegistrationOf(UUID eventId, MemberId memberId) {
            Event event = EventTestDataBuilder.anEventWithId(new EventId(eventId))
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistration(aRegistration(memberId, SiCardNumber.of("654321")))
                    .build();
            event.publish();
            return event;
        }

        private void stubRegistration(UUID eventId, MemberId memberId) {
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false))
                    .thenReturn(eventWithRegistrationOf(eventId, memberId));
            when(membersMock.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "Jane", "Smith", "jane@example.com", null, LocalDateTime.now(), null)));
        }

        @Test
        @DisplayName("a reason longer than 500 characters is rejected")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void tooLongReasonIsRejected() throws Exception {
            mockMvc.perform(delete("/api/events/{eventId}/registrations/{memberId}", COORDINATED_EVENT_ID, MEMBER_1_ID)
                            .contentType("application/json")
                            .content("{\"reason\":\"" + "a".repeat(501) + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.reason").exists());

            verifyNoInteractions(registrationServiceMock);
        }

        @Test
        @DisplayName("the template marks reason required for a coordinator")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void templateRequiresReasonForCoordinator() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            stubRegistration(eventId, new MemberId(UUID.fromString(MEMBER_1_ID)));

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.unregisterFromEvent.properties[?(@.name=='reason')].required").value(true));
        }

        @Test
        @DisplayName("the template does not require reason from the member themself")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void templateDoesNotRequireReasonFromMember() throws Exception {
            UUID eventId = UUID.randomUUID();
            stubRegistration(eventId, new MemberId(UUID.fromString(MEMBER_1_ID)));

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.unregisterFromEvent.properties[?(@.name=='reason')]").exists())
                    .andExpect(jsonPath("$._templates.unregisterFromEvent.properties[?(@.name=='reason')].required").isEmpty());
        }

    }

    @Nested
    @DisplayName("transport seat status")
    class TransportSeatStatusTests {

        private final MemberId first = new MemberId(UUID.fromString(MEMBER_1_ID));
        private final MemberId second = new MemberId(UUID.randomUUID());
        private final MemberId third = new MemberId(UUID.randomUUID());
        private final MemberId fourth = new MemberId(UUID.randomUUID());
        private final MemberId excused = new MemberId(UUID.randomUUID());
        private final MemberId withoutRequest = new MemberId(UUID.randomUUID());
        private final Instant start = Instant.parse("2026-06-01T10:00:00Z");

        private Event eventWith(Capacity capacity) {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withTransportOffer(TransportOffer.of(com.klabis.events.domain.TransportMode.CLUB_BUS, capacity))
                    .addRegistration(aRegistrationRequestingTransport(first, start))
                    .addRegistration(aRegistrationRequestingTransport(second, start.plusSeconds(60)))
                    .addRegistration(aRegistrationRequestingTransport(third, start.plusSeconds(120)))
                    .addRegistration(aRegistrationRequestingTransport(fourth, start.plusSeconds(180)))
                    .addRegistration(aRegistrationRequestingTransport(excused, start.plusSeconds(30),
                            new com.klabis.events.domain.Excuse(ExcuseReason.of("Nemoc"), start)))
                    .addRegistration(aRegistration(withoutRequest, SiCardNumber.of("123456")))
                    .build();
            event.publish();
            return event;
        }

        private MemberDto memberNamed(MemberId id) {
            String name = id.equals(first) ? "First" : id.equals(second) ? "Second" : id.equals(third) ? "Third"
                    : id.equals(fourth) ? "Fourth" : id.equals(excused) ? "Excused" : "Plain";
            return new MemberDto(id.value(), name, "Doe", "john@example.com", null, LocalDateTime.now(), null);
        }

        private void stubMembers(Event event, UUID eventId) {
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findById(any())).thenAnswer(invocation -> {
                MemberId id = invocation.getArgument(0);
                return id == null ? Optional.empty() : Optional.of(memberNamed(id));
            });
            when(membersMock.findByIds(any())).thenAnswer(invocation -> {
                java.util.Collection<MemberId> ids = invocation.getArgument(0);
                if (ids == null) {
                    return Map.of();
                }
                return ids.stream().collect(java.util.stream.Collectors.toMap(id -> id, this::memberNamed));
            });
        }

        private org.springframework.test.web.servlet.ResultActions detailOf(Event event, MemberId member) throws Exception {
            UUID eventId = UUID.randomUUID();
            stubMembers(event, eventId);
            return mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, member.uuid())
                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE));
        }

        @Test
        @DisplayName("registration detail shows PLACE for a member within the capacity")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void detailShowsPlace() throws Exception {
            detailOf(eventWith(Capacity.limited(2, Substitutes.limited(1))), second)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportStatus").value("PLACE"));
        }

        @Test
        @DisplayName("registration detail shows SUBSTITUTE for a member within the substitutes")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void detailShowsSubstitute() throws Exception {
            detailOf(eventWith(Capacity.limited(2, Substitutes.limited(1))), third)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportStatus").value("SUBSTITUTE"));
        }

        @Test
        @DisplayName("registration detail shows NONE for a member beyond capacity and substitutes")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void detailShowsNone() throws Exception {
            detailOf(eventWith(Capacity.limited(2, Substitutes.limited(1))), fourth)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportStatus").value("NONE"));
        }

        @Test
        @DisplayName("registration detail has no status without a capacity")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void detailHasNoStatusWithoutCapacity() throws Exception {
            detailOf(eventWith(Capacity.unlimited()), third)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportChoice").value("WANTS_TRANSPORT"))
                    .andExpect(jsonPath("$.transportStatus").doesNotExist());
        }

        @Test
        @DisplayName("registration detail has no status for a member without a transport request or an excused one")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void detailHasNoStatusWithoutRequestOrWhenExcused() throws Exception {
            Event event = eventWith(Capacity.limited(2, Substitutes.limited(1)));

            detailOf(event, withoutRequest).andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportStatus").doesNotExist());
            detailOf(event, excused).andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportStatus").doesNotExist());
        }

        private org.springframework.test.web.servlet.ResultActions newRegistrationOf(Event event, MemberId member) throws Exception {
            UUID eventId = UUID.randomUUID();
            stubMembers(event, eventId);
            return mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, member.uuid())
                    .param("newRegistration", "true")
                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE));
        }

        @Test
        @DisplayName("new registration shows the free places")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void newRegistrationHintsFreePlaces() throws Exception {
            newRegistrationOf(eventWith(Capacity.limited(6, Substitutes.limited(1))), new MemberId(UUID.randomUUID()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportHint.freePlaces").value(2))
                    .andExpect(jsonPath("$.transportHint.status").value("PLACE"));
        }

        @Test
        @DisplayName("new registration announces a substitute position when the places are used up")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void newRegistrationHintsSubstitute() throws Exception {
            newRegistrationOf(eventWith(Capacity.limited(2, Substitutes.limited(3))), new MemberId(UUID.randomUUID()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportHint.freePlaces").value(0))
                    .andExpect(jsonPath("$.transportHint.status").value("SUBSTITUTE"));
        }

        @Test
        @DisplayName("new registration announces no capacity when places and substitutes are used up")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void newRegistrationHintsNone() throws Exception {
            newRegistrationOf(eventWith(Capacity.limited(2, Substitutes.limited(1))), new MemberId(UUID.randomUUID()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportHint.freePlaces").value(0))
                    .andExpect(jsonPath("$.transportHint.status").value("NONE"));
        }

        @Test
        @DisplayName("new registration has no hint without a capacity")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void newRegistrationHasNoHintWithoutCapacity() throws Exception {
            newRegistrationOf(eventWith(Capacity.unlimited()), new MemberId(UUID.randomUUID()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportHint").doesNotExist());
        }

        @Test
        @DisplayName("registration without a transport request shows the prospective status")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void detailWithoutRequestHintsProspectiveStatus() throws Exception {
            detailOf(eventWith(Capacity.limited(6, Substitutes.limited(1))), withoutRequest)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportHint.freePlaces").value(2))
                    .andExpect(jsonPath("$.transportHint.status").value("PLACE"));
            detailOf(eventWith(Capacity.limited(2, Substitutes.limited(3))), withoutRequest)
                    .andExpect(jsonPath("$.transportHint.status").value("SUBSTITUTE"));
        }

        @Test
        @DisplayName("registration without a transport request has no hint without a capacity")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void detailWithoutRequestHasNoHintWithoutCapacity() throws Exception {
            detailOf(eventWith(Capacity.unlimited()), withoutRequest)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportHint").doesNotExist());
        }

        @Test
        @DisplayName("registration with a transport request or an excused one has no hint")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void detailWithRequestOrExcusedHasNoHint() throws Exception {
            Event event = eventWith(Capacity.limited(6, Substitutes.limited(1)));

            detailOf(event, first).andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportHint").doesNotExist());
            detailOf(event, excused).andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportHint").doesNotExist());
        }

        @Test
        @DisplayName("registrations list shows the status of every member in the transport order")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void listShowsStatuses() throws Exception {
            UUID eventId = UUID.randomUUID();
            stubMembers(eventWith(Capacity.limited(2, Substitutes.limited(1))), eventId);

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='First')].transportStatus")
                            .value("PLACE"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='Second')].transportStatus")
                            .value("PLACE"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='Third')].transportStatus")
                            .value("SUBSTITUTE"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='Fourth')].transportStatus")
                            .value("NONE"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='Excused')].transportStatus")
                            .isEmpty())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='Plain')].transportStatus")
                            .isEmpty());
        }

        @Test
        @DisplayName("registrations list has no status without a capacity")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void listHasNoStatusWithoutCapacity() throws Exception {
            UUID eventId = UUID.randomUUID();
            stubMembers(eventWith(Capacity.unlimited()), eventId);

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[*].transportChoice").isNotEmpty())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[*].transportStatus").isEmpty());
        }
    }

    @Nested
    @DisplayName("accommodation bed status")
    class AccommodationBedStatusTests {

        private final MemberId first = new MemberId(UUID.fromString(MEMBER_1_ID));
        private final MemberId second = new MemberId(UUID.randomUUID());
        private final MemberId third = new MemberId(UUID.randomUUID());
        private final MemberId fourth = new MemberId(UUID.randomUUID());
        private final MemberId excused = new MemberId(UUID.randomUUID());
        private final MemberId withoutRequest = new MemberId(UUID.randomUUID());
        private final Instant start = Instant.parse("2026-06-01T10:00:00Z");

        private Event eventWith(Capacity capacity) {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withSharedAccommodationEnabled(true)
                    .withAccommodationCapacity(capacity)
                    .addRegistration(EventTestDataBuilder.aRegistrationRequestingAccommodation(first, start))
                    .addRegistration(EventTestDataBuilder.aRegistrationRequestingAccommodation(second, start.plusSeconds(60)))
                    .addRegistration(EventTestDataBuilder.aRegistrationRequestingAccommodation(third, start.plusSeconds(120)))
                    .addRegistration(EventTestDataBuilder.aRegistrationRequestingAccommodation(fourth, start.plusSeconds(180)))
                    .addRegistration(EventTestDataBuilder.aRegistrationRequestingAccommodation(excused, start.plusSeconds(30),
                            new com.klabis.events.domain.Excuse(ExcuseReason.of("Nemoc"), start)))
                    .addRegistration(aRegistration(withoutRequest, SiCardNumber.of("123456")))
                    .build();
            event.publish();
            return event;
        }

        private MemberDto memberNamed(MemberId id) {
            String name = id.equals(first) ? "First" : id.equals(second) ? "Second" : id.equals(third) ? "Third"
                    : id.equals(fourth) ? "Fourth" : id.equals(excused) ? "Excused" : "Plain";
            return new MemberDto(id.value(), name, "Doe", "john@example.com", null, LocalDateTime.now(), null);
        }

        private void stubMembers(Event event, UUID eventId) {
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findById(any())).thenAnswer(invocation -> {
                MemberId id = invocation.getArgument(0);
                return id == null ? Optional.empty() : Optional.of(memberNamed(id));
            });
            when(membersMock.findByIds(any())).thenAnswer(invocation -> {
                java.util.Collection<MemberId> ids = invocation.getArgument(0);
                if (ids == null) {
                    return Map.of();
                }
                return ids.stream().collect(java.util.stream.Collectors.toMap(id -> id, this::memberNamed));
            });
        }

        private org.springframework.test.web.servlet.ResultActions detailOf(Event event, MemberId member) throws Exception {
            UUID eventId = UUID.randomUUID();
            stubMembers(event, eventId);
            return mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, member.uuid())
                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE));
        }

        private org.springframework.test.web.servlet.ResultActions newRegistrationOf(Event event) throws Exception {
            UUID eventId = UUID.randomUUID();
            stubMembers(event, eventId);
            return mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, UUID.randomUUID())
                    .param("newRegistration", "true")
                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE));
        }

        @Test
        @DisplayName("registration detail shows PLACE, SUBSTITUTE and NONE according to the order")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void detailShowsStatuses() throws Exception {
            Event event = eventWith(Capacity.limited(2, Substitutes.limited(1)));

            detailOf(event, second).andExpect(status().isOk())
                    .andExpect(jsonPath("$.accommodationStatus").value("PLACE"));
            detailOf(event, third).andExpect(jsonPath("$.accommodationStatus").value("SUBSTITUTE"));
            detailOf(event, fourth).andExpect(jsonPath("$.accommodationStatus").value("NONE"));
        }

        @Test
        @DisplayName("registration detail has no status without a capacity")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void detailHasNoStatusWithoutCapacity() throws Exception {
            detailOf(eventWith(Capacity.unlimited()), third).andExpect(status().isOk())
                    .andExpect(jsonPath("$.accommodationChoice").value("WANTS_ACCOMMODATION"))
                    .andExpect(jsonPath("$.accommodationStatus").doesNotExist());
        }

        @Test
        @DisplayName("registration detail has no status without a request or when excused")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void detailHasNoStatusWithoutRequestOrWhenExcused() throws Exception {
            Event event = eventWith(Capacity.limited(2, Substitutes.limited(1)));

            detailOf(event, withoutRequest).andExpect(jsonPath("$.accommodationStatus").doesNotExist());
            detailOf(event, excused).andExpect(jsonPath("$.accommodationStatus").doesNotExist());
        }

        @Test
        @DisplayName("registration detail has no status or hint while the offer is off")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void detailHasNothingWhileOfferOff() throws Exception {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withAccommodationCapacity(Capacity.limited(2, Substitutes.none()))
                    .addRegistration(aRegistration(first, SiCardNumber.of("123456")))
                    .build();
            event.publish();

            detailOf(event, first).andExpect(status().isOk())
                    .andExpect(jsonPath("$.accommodationStatus").doesNotExist())
                    .andExpect(jsonPath("$.accommodationHint").doesNotExist());
        }

        @Test
        @DisplayName("new registration shows the free beds")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void newRegistrationHintsFreeBeds() throws Exception {
            newRegistrationOf(eventWith(Capacity.limited(6, Substitutes.limited(1))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accommodationHint.freePlaces").value(2))
                    .andExpect(jsonPath("$.accommodationHint.status").value("PLACE"));
        }

        @Test
        @DisplayName("new registration announces a substitute position when the beds are used up")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void newRegistrationHintsSubstitute() throws Exception {
            newRegistrationOf(eventWith(Capacity.limited(2, Substitutes.limited(3))))
                    .andExpect(jsonPath("$.accommodationHint.freePlaces").value(0))
                    .andExpect(jsonPath("$.accommodationHint.status").value("SUBSTITUTE"));
        }

        @Test
        @DisplayName("new registration announces no capacity when beds and substitutes are used up")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void newRegistrationHintsNone() throws Exception {
            newRegistrationOf(eventWith(Capacity.limited(2, Substitutes.limited(1))))
                    .andExpect(jsonPath("$.accommodationHint.freePlaces").value(0))
                    .andExpect(jsonPath("$.accommodationHint.status").value("NONE"));
        }

        @Test
        @DisplayName("new registration has no hint without a capacity")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void newRegistrationHasNoHintWithoutCapacity() throws Exception {
            newRegistrationOf(eventWith(Capacity.unlimited()))
                    .andExpect(jsonPath("$.accommodationHint").doesNotExist());
        }

        @Test
        @DisplayName("registration without an accommodation request shows the prospective status")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void detailWithoutRequestHintsProspectiveStatus() throws Exception {
            detailOf(eventWith(Capacity.limited(6, Substitutes.limited(1))), withoutRequest)
                    .andExpect(jsonPath("$.accommodationHint.freePlaces").value(2))
                    .andExpect(jsonPath("$.accommodationHint.status").value("PLACE"));
        }

        @Test
        @DisplayName("registration with an accommodation request or an excused one has no hint")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void detailWithRequestOrExcusedHasNoHint() throws Exception {
            Event event = eventWith(Capacity.limited(6, Substitutes.limited(1)));

            detailOf(event, first).andExpect(jsonPath("$.accommodationHint").doesNotExist());
            detailOf(event, excused).andExpect(jsonPath("$.accommodationHint").doesNotExist());
        }

        @Test
        @DisplayName("registrations list shows the bed status of every member in the order of requests")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void listShowsStatuses() throws Exception {
            UUID eventId = UUID.randomUUID();
            stubMembers(eventWith(Capacity.limited(2, Substitutes.limited(1))), eventId);

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='First')].accommodationStatus")
                            .value("PLACE"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='Third')].accommodationStatus")
                            .value("SUBSTITUTE"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='Fourth')].accommodationStatus")
                            .value("NONE"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='Excused')].accommodationStatus")
                            .isEmpty())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='Plain')].accommodationStatus")
                            .isEmpty());
        }

        @Test
        @DisplayName("registrations list has no status without a capacity")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void listHasNoStatusWithoutCapacity() throws Exception {
            UUID eventId = UUID.randomUUID();
            stubMembers(eventWith(Capacity.unlimited()), eventId);

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[*].accommodationChoice").isNotEmpty())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[*].accommodationStatus").isEmpty());
        }
    }

    @Nested
    @DisplayName("carpooling in the registration")
    class CarpoolRegistrationTests {

        private final MemberId caller = new MemberId(UUID.fromString(MEMBER_1_ID));
        private final MemberId passenger = new MemberId(UUID.randomUUID());
        private final MemberId waiting = new MemberId(UUID.randomUUID());
        private final Instant start = Instant.parse("2026-06-01T10:00:00Z");

        private Event carpoolEvent(com.klabis.events.domain.TransportMode mode) {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withTransportMode(mode)
                    .addRegistration(aRegistration(caller, SiCardNumber.of("123456")))
                    .addRegistration(aRegistrationRequestingTransport(passenger, start))
                    .addRegistration(aRegistrationRequestingTransport(waiting, start.plusSeconds(60)))
                    .build();
            event.publish();
            return event;
        }

        private Event eventWithCar() {
            Event event = carpoolEvent(com.klabis.events.domain.TransportMode.CARPOOL);
            event.offerCar(new com.klabis.common.users.UserId(caller.uuid()),
                    new com.klabis.events.domain.CarSeats(3), null);
            event.seatPassenger(event.getCars().get(0).id(), passenger);
            return event;
        }

        private MemberDto memberNamed(MemberId id) {
            return new MemberDto(id.value(), "Name", "Doe", "john@example.com", null, LocalDateTime.now(), null);
        }

        private void stubMembers(Event event, UUID eventId) {
            when(eventManagementServiceMock.getEvent(new EventId(eventId), false)).thenReturn(event);
            when(membersMock.findById(any())).thenAnswer(invocation -> {
                MemberId id = invocation.getArgument(0);
                return id == null ? Optional.empty() : Optional.of(memberNamed(id));
            });
            when(membersMock.findByIds(any())).thenAnswer(invocation -> {
                java.util.Collection<MemberId> ids = invocation.getArgument(0);
                if (ids == null) {
                    return Map.of();
                }
                return ids.stream().collect(java.util.stream.Collectors.toMap(id -> id, this::memberNamed));
            });
        }

        private org.springframework.test.web.servlet.ResultActions detailOf(Event event, MemberId member) throws Exception {
            UUID eventId = UUID.randomUUID();
            stubMembers(event, eventId);
            return mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, member.uuid())
                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE));
        }

        @Test
        @DisplayName("a driver's registration shows OFFERS_CAR with the seats and no status")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void driverShowsOffersCar() throws Exception {
            detailOf(eventWithCar(), caller)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportChoice").value("OFFERS_CAR"))
                    .andExpect(jsonPath("$.offeredCarSeats").value(3))
                    .andExpect(jsonPath("$.transportStatus").doesNotExist())
                    .andExpect(jsonPath("$._links.transportDriver").doesNotExist());
        }

        @Test
        @DisplayName("a passenger's registration has PLACE and the transportDriver link even without a bus capacity")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void passengerHasStatusAndDriverLink() throws Exception {
            detailOf(eventWithCar(), passenger)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportChoice").value("WANTS_TRANSPORT"))
                    .andExpect(jsonPath("$.transportStatus").value("PLACE"))
                    .andExpect(jsonPath("$._links.transportDriver.href").value(endsWith("/api/users/" + caller.uuid())));
        }

        @Test
        @DisplayName("a member who wants transport but sits nowhere has status NONE in the mode CARPOOL")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void waitingMemberHasNone() throws Exception {
            detailOf(eventWithCar(), waiting)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportStatus").value("NONE"))
                    .andExpect(jsonPath("$._links.transportDriver").doesNotExist());
        }

        @Test
        @DisplayName("the registrations list shows the statuses and the driver link of the rows")
        @WithKlabisMockUser(memberId = MEMBER_1_ID)
        void listShowsStatuses() throws Exception {
            UUID eventId = UUID.randomUUID();
            stubMembers(eventWithCar(), eventId);

            mockMvc.perform(get("/api/events/{eventId}/registrations", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.transportChoice=='OFFERS_CAR')]").isNotEmpty())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.transportStatus=='PLACE')]._links.transportDriver.href")
                            .isNotEmpty())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.transportStatus=='NONE')]").isNotEmpty());
        }

        @Test
        @DisplayName("the new registration hints the free car seats in a mode with cars")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void newRegistrationHintsCarSeats() throws Exception {
            UUID eventId = UUID.randomUUID();
            stubMembers(eventWithCar(), eventId);
            MemberId fresh = new MemberId(UUID.randomUUID());

            mockMvc.perform(get("/api/events/{eventId}/registrations/{memberId}", eventId, fresh.uuid())
                            .param("newRegistration", "true")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportHint.carFreeSeats").value(2))
                    .andExpect(jsonPath("$.transportHint.freePlaces").doesNotExist());
        }

        @Test
        @DisplayName("the edit template of the own registration offers OFFERS_CAR, of somebody else's does not")
        @WithKlabisMockUser(memberId = MEMBER_1_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void editTemplateOptions() throws Exception {
            detailOf(eventWithCar(), caller)
                    .andExpect(jsonPath("$._templates.editRegistration.properties[?(@.name=='transportChoice')].options.inline")
                            .value(org.hamcrest.Matchers.contains(
                                    org.hamcrest.Matchers.contains("NONE", "WANTS_TRANSPORT", "OFFERS_CAR"))));
            detailOf(eventWithCar(), passenger)
                    .andExpect(jsonPath("$._templates.editRegistration.properties[?(@.name=='transportChoice')].options.inline")
                            .value(org.hamcrest.Matchers.contains(
                                    org.hamcrest.Matchers.contains("NONE", "WANTS_TRANSPORT"))));
        }

        @Test
        @DisplayName("OFFERS_CAR with seats is passed to the edit command together with the acting user")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void editPassesCarOffer() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .contentType("application/json").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("""
                                    {"siCardNumber":"123456","transportChoice":"OFFERS_CAR","offeredCarSeats":3}
                                    """))
                    .andExpect(status().isNoContent());

            ArgumentCaptor<Event.EditRegistrationCommand> captor =
                    ArgumentCaptor.forClass(Event.EditRegistrationCommand.class);
            verify(registrationServiceMock).editRegistration(eq(new EventId(eventId)), eq(caller), captor.capture(),
                    argThat(user -> user != null));
            assertThat(captor.getValue().offeredCarSeats()).isEqualTo(new com.klabis.events.domain.CarSeats(3));
            assertThat(captor.getValue().wantsSharedTransport()).isFalse();
        }

        @Test
        @DisplayName("OFFERS_CAR without seats is a bad request")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void editRequiresSeats() throws Exception {
            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID)
                            .contentType("application/json").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("""
                                    {"siCardNumber":"123456","transportChoice":"OFFERS_CAR"}
                                    """))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("OFFERS_CAR with zero seats is a bad request")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void editRejectsZeroSeats() throws Exception {
            mockMvc.perform(put("/api/events/{eventId}/registrations/{memberId}", UUID.randomUUID(), MEMBER_1_ID)
                            .contentType("application/json").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("""
                                    {"siCardNumber":"123456","transportChoice":"OFFERS_CAR","offeredCarSeats":0}
                                    """))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("OFFERS_CAR with seats is passed to the register command")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = MEMBER_1_ID)
        void registerPassesCarOffer() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(post("/api/events/{eventId}/registrations/{memberId}", eventId, MEMBER_1_ID)
                            .contentType("application/json").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("""
                                    {"siCardNumber":"123456","transportChoice":"OFFERS_CAR","offeredCarSeats":2}
                                    """))
                    .andExpect(status().isCreated());

            ArgumentCaptor<Event.RegisterCommand> captor = ArgumentCaptor.forClass(Event.RegisterCommand.class);
            verify(registrationServiceMock).registerMember(eq(new EventId(eventId)), eq(caller), captor.capture(), any());
            assertThat(captor.getValue().offeredCarSeats()).isEqualTo(new com.klabis.events.domain.CarSeats(2));
        }
    }
}
