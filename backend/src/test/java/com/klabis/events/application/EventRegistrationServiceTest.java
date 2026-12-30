package com.klabis.events.application;

import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.SecurityContextAuthorizationEvaluator;
import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.users.Authority;
import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.users.UserId;
import com.klabis.events.EventCategory;
import com.klabis.events.EventCategoryId;
import com.klabis.events.EventId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.MemberRegisteredForEventEvent;
import com.klabis.events.MemberUnregisteredFromEventEvent;
import com.klabis.events.domain.*;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.register;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for EventRegistrationPort.
 * <p>
 * Tests event registration business logic including:
 * - Member registration for events
 * - Duplicate registration handling
 * - Status-based registration constraints
 * - Unregistration before event date
 * - Privacy enforcement (SI card visibility)
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("EventRegistrationPort Unit Tests")
class EventRegistrationServiceTest {

    private static final UserId TEST_USER_ID = UserId.newId();
    private static final MemberId TEST_MEMBER_ID = MemberId.fromUserId(TEST_USER_ID);

    @Mock
    private EventRepository eventRepository;

    @Mock
    private MemberRegistrationSanctionPort sanctionPort;

    @Mock
    private LegalGuardians legalGuardians;

    @Mock
    private EventManagementPort eventManagement;

    @Mock
    private Members members;

    private final AuthorizationEvaluator authorizationEvaluator = SecurityContextAuthorizationEvaluator.create();

    private EventRegistrationPort service;

    @BeforeEach
    void setUp() {
        service = serviceWith(Clock.systemDefaultZone());
    }

    private EventRegistrationPort serviceWith(Clock clock) {
        EventActingCapacity actingCapacity = new EventActingCapacity(authorizationEvaluator);
        return new EventRegistrationService(eventRepository,
                new RegistrationEligibility(sanctionPort, actingCapacity, clock),
                new UnregisterReasonPolicy(legalGuardians), clock, eventManagement, members, authorizationEvaluator,
                actingCapacity);
    }

    private void actingAs(Set<Authority> overAll, Map<Authority, Set<TargetRef>> overTargets) {
        SecurityContextHolder.getContext().setAuthentication(KlabisAuthenticationFactory.createAuthenticationToken(
                JwtParams.member(UUID.randomUUID()), TestSnapshots.of(overAll, overTargets)));
    }

    private void actingAsRegistrationsManager() {
        actingAs(Set.of(Authority.EVENTS_REGISTER_MEMBER), Map.of());
    }

    private void actingFor(MemberId member) {
        actingAs(Set.of(), Map.of(Authority.EVENTS_REGISTER_MEMBER, Set.of(TargetRef.member(member.uuid()))));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Nested
    @DisplayName("registerMember() method")
    class RegisterMemberMethod {

        private EventId eventId;
        private Event activeEvent;

        @BeforeEach
        void setUp() {
            eventId = EventId.generate();

            activeEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event").eventDate(LocalDate.now().plusDays(30))
                    .location("Test Location").organizer("OOB").build());
            activeEvent.publish(); // Make it ACTIVE
        }

        @Test
        @DisplayName("should register member with valid SI card number for ACTIVE event")
        void shouldRegisterMemberWithValidSiCard() {
            // Given
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(activeEvent));
            when(eventRepository.save(any(Event.class))).thenReturn(activeEvent);

            // When
            service.registerMember(eventId, TEST_MEMBER_ID, command, TEST_USER_ID);

            // Then
            verify(eventRepository).save(any(Event.class));
            assertThat(activeEvent.getRegistrations()).hasSize(1);
            assertThat(activeEvent.getRegistrations().get(0).siCardNumber().value()).isEqualTo("123456");
        }

        @Test
        @DisplayName("should throw exception when member already registered (duplicate registration)")
        void shouldRejectDuplicateRegistration() {
            // Given
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(activeEvent));

            // Register member first time
            register(activeEvent, TEST_MEMBER_ID, SiCardNumber.of("123456"), null);

            // When/Then - second registration should fail
            assertThatThrownBy(() -> service.registerMember(eventId, TEST_MEMBER_ID, command, TEST_USER_ID))
                    .isInstanceOf(DuplicateRegistrationException.class)
                    .hasMessageContaining("already registered");

            verify(eventRepository, never()).save(any(Event.class));
        }

        @Test
        @DisplayName("should reject blocked member and not save the event")
        void shouldRejectBlockedMember() {
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(activeEvent));
            when(sanctionPort.isMemberBlocked(TEST_MEMBER_ID)).thenReturn(true);

            assertThatThrownBy(() -> service.registerMember(eventId, TEST_MEMBER_ID, command, TEST_USER_ID))
                    .isInstanceOf(MemberRegistrationBlockedException.class);

            verify(eventRepository, never()).save(any(Event.class));
            assertThat(activeEvent.getRegistrations()).isEmpty();
        }

        @Test
        @DisplayName("should reject blocked member even when registration window is closed")
        void shouldRejectBlockedMemberWhenWindowClosed() {
            Event draftEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Draft Event").eventDate(LocalDate.now().plusDays(45))
                    .location("Location").organizer("PRG").build());
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(draftEvent));
            when(sanctionPort.isMemberBlocked(TEST_MEMBER_ID)).thenReturn(true);

            assertThatThrownBy(() -> service.registerMember(eventId, TEST_MEMBER_ID, command, TEST_USER_ID))
                    .isInstanceOf(MemberRegistrationBlockedException.class);

            verify(eventRepository, never()).save(any(Event.class));
        }

        @Test
        @DisplayName("should reject registration for non-ACTIVE event")
        void shouldRejectRegistrationForNonActiveEvent() {
            // Given
            Event draftEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Draft Event").eventDate(LocalDate.now().plusDays(45))
                    .location("Location").organizer("PRG").build());
            // Event is in DRAFT status

            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(draftEvent));

            // When/Then
            assertThatThrownBy(() -> service.registerMember(eventId, TEST_MEMBER_ID, command, TEST_USER_ID))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("only allowed for ACTIVE events");

            verify(eventRepository, never()).save(any(Event.class));
        }

        @Test
        @DisplayName("should throw exception when event not found")
        void shouldThrowExceptionWhenEventNotFound() {
            // Given
            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();
            when(eventRepository.findById(eventId)).thenReturn(Optional.empty());

            // When/Then
            assertThatThrownBy(() -> service.registerMember(eventId, TEST_MEMBER_ID, command, TEST_USER_ID))
                    .isInstanceOf(EventNotFoundException.class);

            verify(eventRepository, never()).save(any(Event.class));
        }

        @Test
        @DisplayName("should reject registration when registration deadline has passed")
        void shouldRejectRegistrationWhenDeadlinePassed() {
            // Given
            Event eventWithPastDeadline = Event.create(EventCreateEventBuilder.builder()
                    .name("Deadline Event").eventDate(LocalDate.now().plusDays(60))
                    .location("Test Location").organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.single(LocalDate.now().minusDays(1))).build());
            eventWithPastDeadline.publish();

            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(eventWithPastDeadline));

            // When/Then
            assertThatThrownBy(() -> service.registerMember(eventId, TEST_MEMBER_ID, command, TEST_USER_ID))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("Registration deadline has passed");

            verify(eventRepository, never()).save(any(Event.class));
        }

        @Test
        @DisplayName("should allow registration when registration deadline is in the future")
        void shouldAllowRegistrationWhenDeadlineInFuture() {
            // Given
            Event eventWithFutureDeadline = Event.create(EventCreateEventBuilder.builder()
                    .name("Future Deadline Event").eventDate(LocalDate.now().plusDays(60))
                    .location("Test Location").organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.single(LocalDate.now().plusDays(30))).build());
            eventWithFutureDeadline.publish();

            Event.RegisterCommand command = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(eventWithFutureDeadline));
            when(eventRepository.save(any(Event.class))).thenReturn(eventWithFutureDeadline);

            // When
            service.registerMember(eventId, TEST_MEMBER_ID, command, TEST_USER_ID);

            // Then
            verify(eventRepository).save(any(Event.class));
        }

        @Test
        @DisplayName("should register member with valid category when event has categories")
        void shouldRegisterMemberWithValidCategory() {
            // Given
            EventCategory m21 = EventCategory.create("M21");
            Event eventWithCategories = Event.create(EventCreateEventBuilder.builder()
                    .name("Category Event").eventDate(LocalDate.now().plusDays(30))
                    .location("Test Location").organizer("OOB")
                    .categories(List.of(m21, EventCategory.create("W35")))
                    .build());
            eventWithCategories.publish();

            Event.RegisterCommand command = EventRegisterCommandBuilder.builder()
                    .siCardNumber("123456").categoryId(m21.id()).build();
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(eventWithCategories));
            when(eventRepository.save(any(Event.class))).thenReturn(eventWithCategories);

            // When
            service.registerMember(eventId, TEST_MEMBER_ID, command, TEST_USER_ID);

            // Then
            verify(eventRepository).save(any(Event.class));
            assertThat(eventWithCategories.findRegistration(TEST_MEMBER_ID)).isPresent();
            assertThat(eventWithCategories.findRegistration(TEST_MEMBER_ID).get().categoryId()).isEqualTo(m21.id());
        }

        @Test
        @DisplayName("should throw when category required but not provided")
        void shouldThrowWhenCategoryRequiredButNotProvided() {
            // Given
            Event eventWithCategories = Event.create(EventCreateEventBuilder.builder()
                    .name("Category Event").eventDate(LocalDate.now().plusDays(30))
                    .location("Test Location").organizer("OOB")
                    .categories(List.of(EventCategory.create("M21"), EventCategory.create("W35")))
                    .build());
            eventWithCategories.publish();

            Event.RegisterCommand command = EventRegisterCommandBuilder.builder()
                    .siCardNumber("123456").build();
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(eventWithCategories));

            // When/Then
            assertThatThrownBy(() -> service.registerMember(eventId, TEST_MEMBER_ID, command, TEST_USER_ID))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("Category is required");

            verify(eventRepository, never()).save(any(Event.class));
        }
    }

    @Nested
    @DisplayName("unregisterMember() method")
    class UnregisterMemberMethod {

        private EventId eventId;
        private Event activeEvent;

        @BeforeEach
        void setUp() {
            eventId = EventId.generate();

            activeEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event").eventDate(LocalDate.now().plusDays(5))
                    .location("Test Location").organizer("OOB").build());
            activeEvent.publish();
            register(activeEvent, TEST_MEMBER_ID, SiCardNumber.of("123456"), null);
        }

        @Test
        @DisplayName("should unregister member before event date")
        void shouldUnregisterMemberBeforeEventDate() {
            // Given — event date is in the future (set up in @BeforeEach)
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(activeEvent));
            when(eventRepository.save(any(Event.class))).thenReturn(activeEvent);

            // When
            service.unregisterMember(eventId, TEST_MEMBER_ID, null, TEST_USER_ID);

            // Then
            verify(eventRepository).save(any(Event.class));
            assertThat(activeEvent.getRegistrations()).isEmpty();
        }

        @Test
        @DisplayName("should reject unregistration on event date")
        void shouldRejectUnregistrationOnEventDate() {
            // Given — event date is today so unregistration is not allowed
            Event eventOnToday = EventTestDataBuilder.reconstructed(
                    EventId.generate(), "Today Event", LocalDate.now(),
                    "Test Location", "OOB",
                    null, null, null, null, EventStatus.ACTIVE, null,
                    List.of(),
                    null, null,
                    List.of(EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(TEST_MEMBER_ID).siCardNumber(SiCardNumber.of("123456")).build())),
                    null
            );
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(eventOnToday));

            // When/Then
            assertThatThrownBy(() -> service.unregisterMember(eventId, TEST_MEMBER_ID, null, TEST_USER_ID))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("on or after event date");

            verify(eventRepository, never()).save(any(Event.class));
        }

        @Test
        @DisplayName("should reject unregistration after event date")
        void shouldRejectUnregistrationAfterEventDate() {
            // Given — event date is in the past so unregistration is not allowed
            Event pastEvent = EventTestDataBuilder.reconstructed(
                    EventId.generate(), "Past Event", LocalDate.now().minusDays(1),
                    "Test Location", "OOB",
                    null, null, null, null, EventStatus.ACTIVE, null,
                    List.of(),
                    null, null,
                    List.of(EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(TEST_MEMBER_ID).siCardNumber(SiCardNumber.of("123456")).build())),
                    null
            );
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(pastEvent));

            // When/Then
            assertThatThrownBy(() -> service.unregisterMember(eventId, TEST_MEMBER_ID, null, TEST_USER_ID))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("on or after event date");

            verify(eventRepository, never()).save(any(Event.class));
        }

        @Test
        @DisplayName("should reject unregistration when registration deadline has passed")
        void shouldRejectUnregistrationWhenDeadlinePassed() {
            // Given — deadline is in the past; reconstruct() bypasses domain validation to set up this state
            Event eventWithPastDeadline = EventTestDataBuilder.reconstructed(
                    EventId.generate(),
                    "Deadline Event",
                    LocalDate.now().plusDays(30),
                    "Test Location",
                    "OOB",
                    null,
                    null,
                    null,
                    RegistrationDeadlines.single(LocalDate.now().minusDays(1)),
                    EventStatus.ACTIVE,
                    null,
                    List.of(),
                    null, null,
                    List.of(EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(TEST_MEMBER_ID).siCardNumber(SiCardNumber.of("123456")).build())),
                    null
            );

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(eventWithPastDeadline));

            // When/Then
            assertThatThrownBy(() -> service.unregisterMember(eventId, TEST_MEMBER_ID, null, TEST_USER_ID))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("Registration deadline has passed");

            verify(eventRepository, never()).save(any(Event.class));
        }

        @Test
        @DisplayName("should allow unregistration before both event date and deadline")
        void shouldAllowUnregistrationBeforeDeadline() {
            // Given — event date and deadline are both in the future
            Event eventWithFutureDeadline = Event.create(EventCreateEventBuilder.builder()
                    .name("Future Deadline Event").eventDate(LocalDate.now().plusDays(60))
                    .location("Test Location").organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.single(LocalDate.now().plusDays(30))).build());
            eventWithFutureDeadline.publish();
            register(eventWithFutureDeadline, TEST_MEMBER_ID, SiCardNumber.of("123456"), null);

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(eventWithFutureDeadline));
            when(eventRepository.save(any(Event.class))).thenReturn(eventWithFutureDeadline);

            // When
            service.unregisterMember(eventId, TEST_MEMBER_ID, null, TEST_USER_ID);

            // Then
            verify(eventRepository).save(any(Event.class));
            assertThat(eventWithFutureDeadline.getRegistrations()).isEmpty();
        }
    }

    @Nested
    @DisplayName("reason when unregistering")
    class UnregisterReason {

        private final EventId eventId = EventId.generate();
        private final MemberId registered = new MemberId(UUID.randomUUID());
        private Event event;

        @BeforeEach
        void setUp() {
            event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event").eventDate(LocalDate.now().plusDays(30))
                    .location("Test Location").organizer("OOB").build());
            event.publish();
            register(event, registered, SiCardNumber.of("123456"), null);
            lenient().when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        }

        @Test
        @DisplayName("somebody else than the member or their guardian must give a reason")
        void coordinatorMustGiveReason() {
            UserId coordinator = UserId.newId();
            when(legalGuardians.wardsOf(coordinator)).thenReturn(Set.of());

            assertThatThrownBy(() -> service.unregisterMember(eventId, registered, null, coordinator))
                    .isInstanceOf(UnregisterReasonRequiredException.class)
                    .satisfies(e -> assertThat(((UnregisterReasonRequiredException) e).field()).isEqualTo("reason"));
            assertThatThrownBy(() -> service.unregisterMember(eventId, registered, "  ", coordinator))
                    .isInstanceOf(UnregisterReasonRequiredException.class);

            assertThat(event.findRegistration(registered)).isPresent();
            verify(eventRepository, never()).save(any(Event.class));
        }

        @Test
        @DisplayName("a missing registration is reported before the missing reason")
        void notRegisteredBeatsMissingReason() {
            UserId coordinator = UserId.newId();
            MemberId notRegistered = new MemberId(UUID.randomUUID());

            assertThatThrownBy(() -> service.unregisterMember(eventId, notRegistered, null, coordinator))
                    .isInstanceOf(RegistrationNotFoundException.class);
        }

        @Test
        @DisplayName("a missing event is reported before the missing reason")
        void missingEventBeatsMissingReason() {
            EventId unknown = EventId.generate();
            when(eventRepository.findById(unknown)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.unregisterMember(unknown, registered, null, UserId.newId()))
                    .isInstanceOf(EventNotFoundException.class);
        }

        @Test
        @DisplayName("closed registrations are reported before the missing reason")
        void closedRegistrationsBeatMissingReason() {
            Event closed = EventTestDataBuilder.reconstructed(
                    eventId, "Closed", LocalDate.now().plusDays(30), "Location", "OOB",
                    null, null, null, RegistrationDeadlines.single(LocalDate.now().minusDays(1)),
                    EventStatus.ACTIVE, null, List.of(), null, null,
                    List.of(EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(registered).siCardNumber(SiCardNumber.of("123456")).build())),
                    null);
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(closed));

            assertThatThrownBy(() -> service.unregisterMember(eventId, registered, null, UserId.newId()))
                    .isInstanceOf(RegistrationNotOpenException.class);
        }

        @Test
        @DisplayName("the reason is trimmed")
        void reasonIsTrimmed() {
            event.clearDomainEvents();

            service.unregisterMember(eventId, registered, "  Nemoc  ", UserId.newId());

            assertThat(event.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    MemberUnregisteredFromEventEvent.class, e -> assertThat(e.reason()).isEqualTo("Nemoc"));
        }

        @Test
        @DisplayName("the event names the acting user and the reason")
        void eventCarriesActorAndReason() {
            UserId coordinator = UserId.newId();
            event.clearDomainEvents();

            service.unregisterMember(eventId, registered, "Nemoc", coordinator);

            assertThat(event.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    MemberUnregisteredFromEventEvent.class, e -> {
                        assertThat(e.actor()).isEqualTo(coordinator);
                        assertThat(e.reason()).isEqualTo("Nemoc");
                    });
        }

        @Test
        @DisplayName("registering names the acting user on the event")
        void registrationEventCarriesActor() {
            UserId trainer = UserId.newId();
            MemberId trainee = new MemberId(UUID.randomUUID());
            event.clearDomainEvents();

            service.registerMember(eventId, trainee,
                    EventRegisterCommandBuilder.builder().siCardNumber("123456").build(), trainer);

            assertThat(event.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    MemberRegisteredForEventEvent.class, e -> assertThat(e.actor()).isEqualTo(trainer));
        }

        @Test
        @DisplayName("somebody else with a reason unregisters the member")
        void coordinatorWithReasonUnregisters() {
            UserId coordinator = UserId.newId();

            service.unregisterMember(eventId, registered, "Nemoc", coordinator);

            assertThat(event.findRegistration(registered)).isEmpty();
        }

        @Test
        @DisplayName("the member unregisters themself without a reason")
        void memberUnregistersThemselfWithoutReason() {
            service.unregisterMember(eventId, registered, null, registered.toUserId());

            assertThat(event.findRegistration(registered)).isEmpty();
        }

        @Test
        @DisplayName("a legal guardian unregisters their ward without a reason")
        void guardianUnregistersWardWithoutReason() {
            UserId guardian = UserId.newId();
            when(legalGuardians.wardsOf(guardian)).thenReturn(Set.of(registered));

            service.unregisterMember(eventId, registered, null, guardian);

            assertThat(event.findRegistration(registered)).isEmpty();
        }
    }

    @Nested
    @DisplayName("editRegistration() method")
    class EditRegistrationMethod {

        private EventId eventId;
        private Event activeEvent;

        @BeforeEach
        void setUp() {
            eventId = EventId.generate();

            activeEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event").eventDate(LocalDate.now().plusDays(10))
                    .location("Test Location").organizer("OOB").build());
            activeEvent.publish();
            register(activeEvent, TEST_MEMBER_ID, SiCardNumber.of("123456"), null);
        }

        @Test
        @DisplayName("should load event, delegate to aggregate, and save")
        void shouldLoadEventDelegateAndSave() {
            // Given
            Event.EditRegistrationCommand command = EventEditRegistrationCommandBuilder.builder().siCardNumber(SiCardNumber.of("654321")).build();
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(activeEvent));
            when(eventRepository.save(any(Event.class))).thenReturn(activeEvent);

            // When
            service.editRegistration(eventId, TEST_MEMBER_ID, command, TEST_USER_ID);

            // Then
            verify(eventRepository).findById(eventId);
            verify(eventRepository).save(activeEvent);
            assertThat(activeEvent.findRegistration(TEST_MEMBER_ID)).isPresent();
            assertThat(activeEvent.findRegistration(TEST_MEMBER_ID).get().siCardNumber().value()).isEqualTo("654321");
        }

        @Test
        @DisplayName("should propagate EventNotFoundException when event does not exist")
        void shouldPropagateEventNotFoundExceptionWhenEventNotFound() {
            // Given
            Event.EditRegistrationCommand command = EventEditRegistrationCommandBuilder.builder().siCardNumber(SiCardNumber.of("654321")).build();
            when(eventRepository.findById(eventId)).thenReturn(Optional.empty());

            // When/Then
            assertThatThrownBy(() -> service.editRegistration(eventId, TEST_MEMBER_ID, command, TEST_USER_ID))
                    .isInstanceOf(EventNotFoundException.class);

            verify(eventRepository, never()).save(any(Event.class));
        }

        @Test
        @DisplayName("should propagate RegistrationNotFoundException when member is not registered")
        void shouldPropagateRegistrationNotFoundExceptionWhenMemberNotRegistered() {
            // Given
            MemberId unregisteredMember = MemberId.fromUserId(UserId.newId());
            Event.EditRegistrationCommand command = EventEditRegistrationCommandBuilder.builder().siCardNumber(SiCardNumber.of("654321")).build();
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(activeEvent));

            // When/Then
            assertThatThrownBy(() -> service.editRegistration(eventId, unregisteredMember, command, TEST_USER_ID))
                    .isInstanceOf(RegistrationNotFoundException.class);

            verify(eventRepository, never()).save(any(Event.class));
        }
    }

    @Nested
    @DisplayName("listRegistrations() method")
    class ListRegistrationsMethod {

        @Test
        @DisplayName("should return list of EventRegistration domain objects")
        void shouldReturnListOfEventRegistrations() {
            // Given
            EventId eventId = EventId.generate();
            UUID member1Id = UUID.randomUUID();
            UUID member2Id = UUID.randomUUID();

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event").eventDate(LocalDate.now().plusDays(30))
                    .location("Test Location").organizer("OOB").build());
            event.publish();
            register(event, new MemberId(member1Id), SiCardNumber.of("111111"), null);
            register(event, new MemberId(member2Id), SiCardNumber.of("222222"), null);

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

            // When
            List<EventRegistration> registrations = service.listRegistrations(eventId);

            // Then
            assertThat(registrations).hasSize(2);
            assertThat(registrations).extracting(r -> r.memberId().uuid())
                    .containsExactlyInAnyOrder(member1Id, member2Id);
        }

        @Test
        @DisplayName("should return empty list when no registrations")
        void shouldReturnEmptyListWhenNoRegistrations() {
            // Given
            EventId eventId = EventId.generate();
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event").eventDate(LocalDate.now().plusDays(30))
                    .location("Test Location").organizer("OOB").build());
            event.publish();

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

            // When
            List<EventRegistration> registrations = service.listRegistrations(eventId);

            // Then
            assertThat(registrations).isEmpty();
        }
    }


    @Nested
    @DisplayName("listRegistrations(eventId, sort) method")
    class ListSortedRegistrationsMethod {

        private final EventId eventId = EventId.generate();
        private final MemberId member1 = new MemberId(UUID.randomUUID());
        private final MemberId member2 = new MemberId(UUID.randomUUID());
        private final Instant earlier = Instant.now().minus(10, ChronoUnit.MINUTES);
        private final Instant later = Instant.now();

        private void givenEvent(List<EventRegistration> registrations, List<EventCategory> categories) {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().minusDays(5))
                    .withCategories(categories)
                    .addRegistrations(registrations)
                    .build();
            event.publish();
            event.finish();
            when(eventManagement.getEvent(eventId, false)).thenReturn(event);
        }

        private void givenMembers(String firstName1, String lastName1, String firstName2, String lastName2) {
            when(members.findByIds(any())).thenReturn(Map.of(
                    member1, new MemberDto(member1.value(), firstName1, lastName1, "1@example.com", null, LocalDateTime.now(), null),
                    member2, new MemberDto(member2.value(), firstName2, lastName2, "2@example.com", null, LocalDateTime.now(), null)));
        }

        private void givenOverviewAccess(boolean allowed) {
            if (allowed) {
                actingAsRegistrationsManager();
            } else {
                actingFor(member1);
            }
        }

        private List<MemberId> sortedMembers(String sort) {
            return service.listRegistrations(eventId, sort).registrations().stream()
                    .map(EventRegistration::memberId)
                    .toList();
        }

        private void givenRegisteredLaterAndEarlier(boolean overviewAccess) {
            givenEvent(List.of(
                    EventTestDataBuilder.aRegistration(member2, SiCardNumber.of("5678"), later),
                    EventTestDataBuilder.aRegistration(member1, SiCardNumber.of("1234"), earlier)), List.of());
            givenMembers("Alice", "Zeta", "Bob", "Alpha");
            givenOverviewAccess(overviewAccess);
        }

        @Test
        @DisplayName("no sort parameter orders by registrationTime ascending")
        void defaultSortIsRegistrationTimeAsc() {
            givenRegisteredLaterAndEarlier(true);

            assertThat(sortedMembers(null)).containsExactly(member1, member2);
        }

        @Test
        @DisplayName("sort=firstName orders by first name ascending")
        void sortByFirstName() {
            givenEvent(List.of(
                    EventTestDataBuilder.aRegistration(member1, SiCardNumber.of("1234"), earlier),
                    EventTestDataBuilder.aRegistration(member2, SiCardNumber.of("5678"), later)), List.of());
            givenMembers("Zdeněk", "Smith", "Adam", "Jones");
            givenOverviewAccess(false);

            assertThat(sortedMembers("firstName")).containsExactly(member2, member1);
        }

        @Test
        @DisplayName("sort=lastName,desc reverses the order")
        void sortByLastNameDescending() {
            givenEvent(List.of(
                    EventTestDataBuilder.aRegistration(member1, SiCardNumber.of("1234"), earlier),
                    EventTestDataBuilder.aRegistration(member2, SiCardNumber.of("5678"), later)), List.of());
            givenMembers("John", "Žák", "Jane", "Beneš");
            givenOverviewAccess(false);

            assertThat(sortedMembers("lastName")).containsExactly(member2, member1);
            assertThat(sortedMembers("lastName,desc")).containsExactly(member1, member2);
        }

        @Test
        @DisplayName("sort=category orders by category name ascending")
        void sortByCategory() {
            EventCategory w21 = EventCategory.create("W21");
            EventCategory m21 = EventCategory.create("M21");
            givenEvent(List.of(
                    EventTestDataBuilder.aRegistration(member1, SiCardNumber.of("1234"), w21.id(), earlier),
                    EventTestDataBuilder.aRegistration(member2, SiCardNumber.of("5678"), m21.id(), later)), List.of(w21, m21));
            givenMembers("Alice", "Smith", "Bob", "Jones");
            givenOverviewAccess(false);

            assertThat(sortedMembers("category")).containsExactly(member2, member1);
        }

        @Test
        @DisplayName("sort=category,desc reverses the category order")
        void sortByCategoryDescending() {
            EventCategory w21 = EventCategory.create("W21");
            EventCategory m21 = EventCategory.create("M21");
            givenEvent(List.of(
                    EventTestDataBuilder.aRegistration(member1, SiCardNumber.of("1234"), w21.id(), earlier),
                    EventTestDataBuilder.aRegistration(member2, SiCardNumber.of("5678"), m21.id(), later)), List.of(w21, m21));
            givenMembers("Alice", "Smith", "Bob", "Jones");
            givenOverviewAccess(false);

            assertThat(sortedMembers("category,desc")).containsExactly(member1, member2);
        }

        @Test
        @DisplayName("registration whose member is missing from the member index sorts last by name")
        void memberMissingFromIndexSortsLast() {
            givenEvent(List.of(
                    EventTestDataBuilder.aRegistration(member1, SiCardNumber.of("1234"), earlier),
                    EventTestDataBuilder.aRegistration(member2, SiCardNumber.of("5678"), later)), List.of());
            when(members.findByIds(any())).thenReturn(Map.of(
                    member2, new MemberDto(member2.value(), "Bob", "Alpha", "2@example.com", null, LocalDateTime.now(), null)));
            givenOverviewAccess(false);

            assertThat(sortedMembers("firstName")).containsExactly(member2, member1);
            assertThat(sortedMembers("lastName")).containsExactly(member2, member1);
        }

        @Test
        @DisplayName("sort=registrationTime by a caller with registrations-overview access orders by registrationTime")
        void sortByRegistrationTimeAsAuthorizedUser() {
            givenRegisteredLaterAndEarlier(true);

            assertThat(sortedMembers("registrationTime")).containsExactly(member1, member2);
            assertThat(sortedMembers("registrationTime,desc")).containsExactly(member2, member1);
        }

        @Test
        @DisplayName("sort=registrationTime by a caller without access silently falls back to registrationTime ascending")
        void sortByRegistrationTimeAsUnauthorizedFallsBackToDefault() {
            givenRegisteredLaterAndEarlier(false);

            assertThat(sortedMembers("registrationTime,desc")).containsExactly(member1, member2);
        }

        @Test
        @DisplayName("unknown sort field silently falls back to registrationTime ascending")
        void unknownSortFieldFallsBackToDefault() {
            givenRegisteredLaterAndEarlier(true);

            assertThat(sortedMembers("unknownField")).containsExactly(member1, member2);
        }

        @Test
        @DisplayName("returns the event and the member data of the registrations")
        void returnsEventAndMembers() {
            givenRegisteredLaterAndEarlier(true);

            RegistrationList list = service.listRegistrations(eventId, null);

            assertThat(list.event().getRegistrations()).hasSize(2);
            assertThat(list.members()).containsKeys(member1, member2);
        }
    }

    @Nested
    @DisplayName("registrationDefaults() method")
    class RegistrationDefaultsMethod {

        private final EventId eventId = EventId.generate();
        private final MemberId memberId = new MemberId(UUID.randomUUID());

        @Test
        @DisplayName("returns the event and the member profile for a caller with EVENTS:REGISTER_MEMBER over the member")
        void returnsEventAndMember() {
            Event event = EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(30)).build();
            event.publish();
            MemberDto member = new MemberDto(memberId.value(), "John", "Doe", "j@example.com", null, null, "123456");
            actingFor(memberId);
            when(members.findById(memberId)).thenReturn(Optional.of(member));
            when(eventManagement.getEvent(eventId, false)).thenReturn(event);

            RegistrationDefaults defaults = service.registrationDefaults(eventId, memberId);

            assertThat(defaults.event()).isSameAs(event);
            assertThat(defaults.member()).isEqualTo(member);
        }

        @Test
        @DisplayName("denies a caller without EVENTS:REGISTER_MEMBER over the member")
        void deniesCallerWithoutAuthorityOverMember() {
            actingFor(new MemberId(UUID.randomUUID()));

            assertThatThrownBy(() -> service.registrationDefaults(eventId, memberId))
                    .isInstanceOf(AccessDeniedException.class);
            verifyNoInteractions(members, eventManagement);
        }
    }

    @Nested
    @DisplayName("getRegistration() method")
    class GetRegistrationMethod {

        private final EventId eventId = EventId.generate();
        private final MemberId memberId = new MemberId(UUID.randomUUID());

        private Event eventRegistering(MemberId registered) {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistration(EventTestDataBuilder.aRegistration(registered, SiCardNumber.of("123456")))
                    .build();
            event.publish();
            return event;
        }

        @Test
        @DisplayName("returns the registration with the member profile; reads the event without drafts")
        void returnsRegistrationWithMemberProfile() {
            Event event = eventRegistering(memberId);
            MemberDto member = new MemberDto(memberId.value(), "John", "Doe", "j@example.com", null, null, null);
            when(eventManagement.getEvent(eventId, false)).thenReturn(event);
            when(members.findById(memberId)).thenReturn(Optional.of(member));

            RegistrationDetail detail = service.getRegistration(eventId, memberId);

            assertThat(detail.event()).isSameAs(event);
            assertThat(detail.registration().memberId()).isEqualTo(memberId);
            assertThat(detail.member()).isEqualTo(member);
        }

        @Test
        @DisplayName("does not serve a registration of a draft event, also not to the registrations manager")
        void doesNotServeRegistrationOfDraftEvent() {
            Event draft = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .addRegistration(EventTestDataBuilder.aRegistration(memberId, SiCardNumber.of("123456")))
                    .build();
            actingAsRegistrationsManager();
            when(eventManagement.getEvent(eq(eventId), anyBoolean())).thenAnswer(invocation -> {
                if (invocation.getArgument(1, Boolean.class)) {
                    return draft;
                }
                throw new EventNotFoundException(eventId);
            });
            lenient().when(members.findById(memberId)).thenReturn(Optional.of(
                    new MemberDto(memberId.value(), "John", "Doe", "j@example.com", null, null, null)));

            assertThatThrownBy(() -> service.getRegistration(eventId, memberId))
                    .isInstanceOf(EventNotFoundException.class);
        }

        @Test
        @DisplayName("throws RegistrationNotFoundException when the member is not registered")
        void notRegistered() {
            when(eventManagement.getEvent(eventId, false)).thenReturn(eventRegistering(new MemberId(UUID.randomUUID())));

            assertThatThrownBy(() -> service.getRegistration(eventId, memberId))
                    .isInstanceOf(RegistrationNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("application clock")
    @FixedApplicationClock("2020-05-15T10:00:00Z")
    class ApplicationTime {

        private static final LocalDate PINNED_TODAY = LocalDate.of(2020, 5, 15);
        private static final Instant PINNED_NOW = Instant.parse("2020-05-15T10:00:00Z");

        private final EventId eventId = EventId.generate();
        private final MemberId registered = new MemberId(UUID.randomUUID());

        @BeforeEach
        void setUpWithApplicationClock() {
            service = serviceWith(ApplicationClock.asClock());
        }

        @Test
        @DisplayName("excuses on the application date even though the real date is past the event")
        void excusesOnApplicationDate() {
            Event event = EventTestDataBuilder.reconstructed(
                    eventId, "Test Event", PINNED_TODAY.plusDays(5),
                    "Location", "Organizer",
                    null, null, null,
                    RegistrationDeadlines.single(PINNED_TODAY.minusDays(1)),
                    EventStatus.ACTIVE, null,
                    List.of(),
                    null, null,
                    List.of(EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(registered).siCardNumber(SiCardNumber.of("123456")).build())),
                    null
            );
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
            when(eventRepository.save(any(Event.class))).thenReturn(event);

            service.excuseRegistration(eventId, registered, ExcuseReason.of("Nemoc"));

            assertThat(event.findRegistration(registered).orElseThrow().excuse().excusedAt()).isEqualTo(PINNED_NOW);
        }
    }

    @Nested
    @DisplayName("changes after the registration deadline")
    class AfterDeadline {

        private final EventId eventId = EventId.generate();
        private final MemberId registered = new MemberId(UUID.randomUUID());
        private Event event;

        @BeforeEach
        void setUp() {
            event = EventTestDataBuilder.reconstructed(
                    eventId, "Test Event", LocalDate.now().plusDays(10),
                    "Location", "Organizer",
                    null, null, null,
                    RegistrationDeadlines.single(LocalDate.now().minusDays(1)),
                    EventStatus.ACTIVE, null,
                    List.of(),
                    null, null,
                    List.of(EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(registered).siCardNumber(SiCardNumber.of("123456")).build())),
                    null
            );
            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        }

        private Event.RegisterCommand register() {
            return EventRegisterCommandBuilder.builder().siCardNumber("123456").build();
        }

        private Event.EditRegistrationCommand edit() {
            return EventEditRegistrationCommandBuilder.builder().siCardNumber(SiCardNumber.of("654321")).build();
        }

        @Test
        @DisplayName("registrations manager may register, edit and unregister")
        void registrationsManagerMayChange() {
            actingAs(Set.of(Authority.EVENTS_REGISTER_MEMBER), Map.of());
            assertRegisterEditAndUnregisterSucceed();
        }

        @Test
        @DisplayName("coordinator of the event may register, edit and unregister")
        void coordinatorMayChange() {
            actingAs(Set.of(), Map.of(Authority.EVENTS_MANAGE_REGISTRATIONS, Set.of(TargetRef.event(eventId.value()))));
            assertRegisterEditAndUnregisterSucceed();
        }

        private void assertRegisterEditAndUnregisterSucceed() {
            MemberId newcomer = new MemberId(UUID.randomUUID());

            service.registerMember(eventId, newcomer, register(), TEST_USER_ID);
            service.editRegistration(eventId, registered, edit(), TEST_USER_ID);
            service.unregisterMember(eventId, registered, "Nemoc", UserId.newId());

            assertThat(event.findRegistration(newcomer)).isPresent();
            assertThat(event.findRegistration(registered)).isEmpty();
        }

        @Test
        @DisplayName("guardian or trainer holding grants over specific members is refused")
        void specificGrantHolderIsRefused() {
            actingAs(Set.of(), Map.of(Authority.EVENTS_REGISTER_MEMBER, Set.of(TargetRef.member(registered.uuid()))));

            assertThatThrownBy(() -> service.registerMember(eventId, new MemberId(UUID.randomUUID()), register(), TEST_USER_ID))
                    .isInstanceOf(RegistrationNotOpenException.class);
            assertThatThrownBy(() -> service.editRegistration(eventId, registered, edit(), TEST_USER_ID))
                    .isInstanceOf(RegistrationNotOpenException.class);
            assertThatThrownBy(() -> service.unregisterMember(eventId, registered, "Nemoc", UserId.newId()))
                    .isInstanceOf(RegistrationNotOpenException.class);
        }
    }
}
