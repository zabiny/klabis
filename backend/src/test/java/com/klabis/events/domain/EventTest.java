package com.klabis.events.domain;

import com.klabis.common.domain.Money;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.events.*;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static com.klabis.events.EventTestDataBuilder.register;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * TDD Test for Event aggregate root (RED phase).
 * <p>
 * Tests business rules and invariants:
 * - Event creation with required and optional fields
 * - Status lifecycle transitions (DRAFT → ACTIVE → FINISHED)
 * - Status transition validation (prevent invalid transitions)
 * - Event updates allowed only in DRAFT and ACTIVE status
 * - Event updates forbidden in FINISHED and CANCELLED status
 */
@DisplayName("Event Aggregate")
class EventTest {

    private static final LocalDate DEFAULT_DATE = LocalDate.now().plusDays(90);

    private static Event.CreateEvent defaultCreateEvent() {
        return EventCreateEventBuilder.builder()
                .name("Test Event")
                .eventDate(DEFAULT_DATE)
                .location("Test Location")
                .organizer("Test Organizer")
                .build();
    }

    @Nested
    @DisplayName("create() factory method")
    class CreateMethod {

        @Test
        @DisplayName("should create event in DRAFT status with all fields")
        void shouldCreateEventInDraftStatusWithAllFields() {
            // Arrange
            String name = "Mountain Orienteering Race 2025";
            LocalDate eventDate = LocalDate.of(2025, 6, 15);
            String location = "Krkonoše National Park";
            String organizer = "Czech Orienteering Club";
            String websiteUrl = "https://example.com/race";
            MemberId coordinatorId = new MemberId(UUID.randomUUID());

            // Act
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name(name)
                    .eventDate(eventDate)
                    .location(location)
                    .organizer(organizer)
                    .websiteUrl(websiteUrl)
                    .coordinators(new LinkedHashSet<>(List.of(coordinatorId)))
                    .build());

            // Assert
            EventAssert.assertThat(event)
                    .hasIdNotNull()
                    .hasName(name)
                    .hasDate(eventDate)
                    .hasLocation(location)
                    .hasOrganizer(organizer)
                    .hasWebsiteUrl(WebsiteUrl.of(websiteUrl))
                    .hasStatus(EventStatus.DRAFT);
            assertThat(event.getCoordinators()).containsExactly(coordinatorId);
        }

        @Test
        @DisplayName("should store the base entry fee")
        void shouldStoreBaseEntryFee() {
            Money fee = Money.ofCzk(BigDecimal.valueOf(250));

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Fee Event")
                    .eventDate(LocalDate.of(2026, 10, 1))
                    .organizer("OOB")
                    .baseEntryFee(fee)
                    .build());

            assertThat(event.getBaseEntryFee()).isEqualTo(fee);
        }

        @Test
        @DisplayName("should create event with null optional fields (websiteUrl and coordinatorId)")
        void shouldCreateEventWithNullOptionalFields() {
            // Arrange
            String name = "Local Training Event";
            LocalDate eventDate = LocalDate.of(2025, 5, 20);
            String location = "City Park";
            String organizer = "Local Sports Club";

            // Act
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name(name)
                    .eventDate(eventDate)
                    .location(location)
                    .organizer(organizer)
                    .build());

            // Assert
            EventAssert.assertThat(event)
                    .hasName(name)
                    .hasDate(eventDate)
                    .hasLocation(location)
                    .hasOrganizer(organizer)
                    .hasWebsiteUrl(null)
                    .hasStatus(EventStatus.DRAFT);
            assertThat(event.getCoordinators()).isEmpty();
        }

        @Test
        @DisplayName("should fail when name is null")
        void shouldFailWhenNameIsNull() {
            assertThatThrownBy(() -> Event.create(EventCreateEventBuilder.builder()
                    .name(null)
                    .eventDate(LocalDate.of(2025, 6, 15))
                    .location("Location")
                    .organizer("Organizer")
                    .build()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("name");
        }

        @Test
        @DisplayName("should fail when name is blank")
        void shouldFailWhenNameIsBlank() {
            assertThatThrownBy(() -> Event.create(EventCreateEventBuilder.builder()
                    .name("   ")
                    .eventDate(LocalDate.of(2025, 6, 15))
                    .location("Location")
                    .organizer("Organizer")
                    .build()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("name");
        }

        @Test
        @DisplayName("should fail when eventDate is null")
        void shouldFailWhenEventDateIsNull() {
            assertThatThrownBy(() -> Event.create(EventCreateEventBuilder.builder()
                    .name("Event Name")
                    .eventDate(null)
                    .location("Location")
                    .organizer("Organizer")
                    .build()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("eventDate");
        }

        @Test
        @DisplayName("should create event when location is null")
        void shouldCreateEventWhenLocationIsNull() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event Name")
                    .eventDate(LocalDate.of(2025, 6, 15))
                    .location(null)
                    .organizer("Organizer")
                    .build());

            assertThat(event.getLocation()).isNull();
        }

        @Test
        @DisplayName("should create event when location is empty string")
        void shouldCreateEventWhenLocationIsEmptyString() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event Name")
                    .eventDate(LocalDate.of(2025, 6, 15))
                    .location("")
                    .organizer("Organizer")
                    .build());

            assertThat(event.getLocation()).isEqualTo("");
        }

        @Test
        @DisplayName("should fail when organizer is null")
        void shouldFailWhenOrganizerIsNull() {
            assertThatThrownBy(() -> Event.create(EventCreateEventBuilder.builder()
                    .name("Event Name")
                    .eventDate(LocalDate.of(2025, 6, 15))
                    .location("Location")
                    .organizer(null)
                    .build()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("organizer");
        }

        @Test
        @DisplayName("should fail when organizer is blank")
        void shouldFailWhenOrganizerIsBlank() {
            assertThatThrownBy(() -> Event.create(EventCreateEventBuilder.builder()
                    .name("Event Name")
                    .eventDate(LocalDate.of(2025, 6, 15))
                    .location("Location")
                    .organizer("   ")
                    .build()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("organizer");
        }

        @Test
        @DisplayName("should fail when registrationDeadline is after eventDate")
        void shouldFailWhenRegistrationDeadlineIsAfterEventDate() {
            LocalDate eventDate = LocalDate.of(2026, 6, 15);
            LocalDate invalidDeadline = LocalDate.of(2026, 6, 16);

            assertThatThrownBy(() -> Event.create(EventCreateEventBuilder.builder()
                    .name("Event Name")
                    .eventDate(eventDate)
                    .location("Location")
                    .organizer("Organizer")
                    .registrationDeadlines(RegistrationDeadlines.single(invalidDeadline))
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("Registration deadline");
        }

        @Test
        @DisplayName("should allow registrationDeadline equal to eventDate")
        void shouldAllowRegistrationDeadlineEqualToEventDate() {
            LocalDate eventDate = LocalDate.of(2026, 6, 15);

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event Name")
                    .eventDate(eventDate)
                    .location("Location")
                    .organizer("Organizer")
                    .registrationDeadlines(RegistrationDeadlines.single(eventDate))
                    .build());

            assertThat(event.getRegistrationDeadlines().deadline1()).contains(eventDate);
        }
    }

    @Nested
    @DisplayName("Lifecycle transitions")
    class LifecycleTransitions {

        @Test
        @DisplayName("should publish event: DRAFT → ACTIVE")
        void shouldPublishEventFromDraftToActive() {
            Event event = Event.create(defaultCreateEvent());
            EventAssert.assertThat(event).hasStatus(EventStatus.DRAFT);

            event.publish();

            EventAssert.assertThat(event).hasStatus(EventStatus.ACTIVE);
        }

        @Test
        @DisplayName("should cancel event: DRAFT → CANCELLED")
        void shouldCancelEventFromDraft() {
            Event event = Event.create(defaultCreateEvent());
            EventAssert.assertThat(event).hasStatus(EventStatus.DRAFT);

            event.cancel();

            EventAssert.assertThat(event).hasStatus(EventStatus.CANCELLED);
        }

        @Test
        @DisplayName("should cancel event: ACTIVE → CANCELLED")
        void shouldCancelEventFromActive() {
            Event event = Event.create(defaultCreateEvent());
            event.publish();
            EventAssert.assertThat(event).hasStatus(EventStatus.ACTIVE);

            event.cancel();

            EventAssert.assertThat(event).hasStatus(EventStatus.CANCELLED);
        }

        @Test
        @DisplayName("should cancel event with reason — reason is stored")
        void shouldCancelEventWithReason() {
            Event event = Event.create(defaultCreateEvent());
            String reason = "Bad weather forecast";

            event.cancel(new Event.CancelEvent(reason));

            assertThat(event.getStatus()).isEqualTo(EventStatus.CANCELLED);
            assertThat(event.getCancellationReason()).contains(reason);
        }

        @Test
        @DisplayName("should cancel event without reason — reason is empty")
        void shouldCancelEventWithoutReason() {
            Event event = Event.create(defaultCreateEvent());

            event.cancel(Event.CancelEvent.withoutReason());

            assertThat(event.getStatus()).isEqualTo(EventStatus.CANCELLED);
            assertThat(event.getCancellationReason()).isEmpty();
        }

        @Test
        @DisplayName("should reject cancellation reason exceeding 500 characters")
        void shouldRejectCancellationReasonExceeding500Characters() {
            String tooLongReason = "x".repeat(501);

            assertThatThrownBy(() -> new Event.CancelEvent(tooLongReason))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("500");
        }

        @Test
        @DisplayName("should accept cancellation reason of exactly 500 characters")
        void shouldAcceptCancellationReasonOf500Characters() {
            String maxReason = "x".repeat(500);
            Event event = Event.create(defaultCreateEvent());

            event.cancel(new Event.CancelEvent(maxReason));

            assertThat(event.getCancellationReason()).contains(maxReason);
        }

        @Test
        @DisplayName("should finish event: ACTIVE → FINISHED")
        void shouldFinishEventFromActive() {
            Event event = Event.create(defaultCreateEvent());
            event.publish();
            EventAssert.assertThat(event).hasStatus(EventStatus.ACTIVE);

            event.finish();

            EventAssert.assertThat(event).hasStatus(EventStatus.FINISHED);
        }

        @Test
        @DisplayName("should fail to finish event from DRAFT")
        void shouldFailToFinishEventFromDraft() {
            Event event = Event.create(defaultCreateEvent());
            EventAssert.assertThat(event).hasStatus(EventStatus.DRAFT);

            assertThatThrownBy(() -> event.finish())
                    .isInstanceOf(InvalidEventStatusTransitionException.class)
                    .hasMessageContaining("Cannot transition from DRAFT to FINISHED");
        }

        @Test
        @DisplayName("should allow idempotent publish (ACTIVE to ACTIVE)")
        void shouldAllowIdempotentPublish() {
            Event event = Event.create(defaultCreateEvent());
            event.publish();
            EventAssert.assertThat(event).hasStatus(EventStatus.ACTIVE);

            event.publish();

            EventAssert.assertThat(event).hasStatus(EventStatus.ACTIVE);
        }

        @ParameterizedTest(name = "{3}")
        @MethodSource("illegalTransitions")
        @DisplayName("should reject illegal state transition")
        void shouldRejectIllegalStateTransition(Consumer<Event> setup, Consumer<Event> action, String expectedMessage, String displayName) {
            Event event = EventTestDataBuilder.anEvent().build();
            setup.accept(event);

            assertThatThrownBy(() -> action.accept(event))
                    .isInstanceOf(InvalidEventStatusTransitionException.class)
                    .hasMessageContaining(expectedMessage);
        }

        static Stream<Arguments> illegalTransitions() {
            return Stream.of(
                    Arguments.of(
                            (Consumer<Event>) e -> {
                                e.publish();
                                e.finish();
                            },
                            (Consumer<Event>) Event::publish,
                            "Cannot transition from FINISHED to ACTIVE",
                            "FINISHED -> publish"
                    ),
                    Arguments.of(
                            (Consumer<Event>) Event::cancel,
                            (Consumer<Event>) Event::finish,
                            "Cannot transition from CANCELLED to FINISHED",
                            "CANCELLED -> finish"
                    ),
                    Arguments.of(
                            (Consumer<Event>) e -> {
                                e.publish();
                                e.finish();
                            },
                            (Consumer<Event>) Event::cancel,
                            "Cannot transition from FINISHED to CANCELLED",
                            "FINISHED -> cancel"
                    )
            );
        }
    }

    @Nested
    @DisplayName("update() method")
    class UpdateMethod {

        @Test
        @DisplayName("should update event in DRAFT status")
        void shouldUpdateEventInDraftStatus() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Original Event")
                    .eventDate(LocalDate.of(2025, 6, 15))
                    .location("Original Location")
                    .organizer("Original Organizer")
                    .build());
            EventAssert.assertThat(event).hasStatus(EventStatus.DRAFT);

            String newName = "Updated Event";
            LocalDate newDate = LocalDate.of(2025, 7, 20);
            String newLocation = "Updated Location";
            String newOrganizer = "Updated Organizer";
            String newWebsiteUrl = "https://updated.com";
            MemberId newCoordinatorId = new MemberId(UUID.randomUUID());

            event.update(EventUpdateEventBuilder.builder()
                    .name(newName).eventDate(newDate).location(newLocation)
                    .organizer(newOrganizer).websiteUrl(newWebsiteUrl)
                    .coordinators(new LinkedHashSet<>(List.of(newCoordinatorId))).build());

            EventAssert.assertThat(event)
                    .hasName(newName)
                    .hasDate(newDate)
                    .hasLocation(newLocation)
                    .hasOrganizer(newOrganizer)
                    .hasWebsiteUrl(WebsiteUrl.of(newWebsiteUrl))
                    .hasStatus(EventStatus.DRAFT);
            assertThat(event.getCoordinators()).containsExactly(newCoordinatorId);
        }

        @Test
        @DisplayName("should update event in ACTIVE status")
        void shouldUpdateEventInActiveStatus() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Original Event")
                    .eventDate(LocalDate.of(2025, 6, 15))
                    .location("Original Location")
                    .organizer("Original Organizer")
                    .build());
            event.publish();
            EventAssert.assertThat(event).hasStatus(EventStatus.ACTIVE);

            String newName = "Updated Event";
            LocalDate newDate = LocalDate.of(2025, 7, 20);
            String newLocation = "Updated Location";
            String newOrganizer = "Updated Organizer";

            event.update(EventUpdateEventBuilder.builder()
                    .name(newName).eventDate(newDate).location(newLocation)
                    .organizer(newOrganizer).build());

            EventAssert.assertThat(event)
                    .hasName(newName)
                    .hasDate(newDate)
                    .hasLocation(newLocation)
                    .hasOrganizer(newOrganizer)
                    .hasStatus(EventStatus.ACTIVE);
        }

        @Test
        @DisplayName("should fail to update event in FINISHED status")
        void shouldFailToUpdateEventInFinishedStatus() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Original Event")
                    .eventDate(LocalDate.of(2025, 6, 15))
                    .location("Original Location")
                    .organizer("Original Organizer")
                    .build());
            event.publish();
            event.finish();
            EventAssert.assertThat(event).hasStatus(EventStatus.FINISHED);

            assertThatThrownBy(() -> event.update(EventUpdateEventBuilder.builder()
                    .name("New Name").eventDate(LocalDate.of(2025, 7, 20)).location("New Location").organizer("New Organizer").build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("Cannot update event in FINISHED status");
        }

        @Test
        @DisplayName("should fail to update event in CANCELLED status")
        void shouldFailToUpdateEventInCancelledStatus() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Original Event")
                    .eventDate(LocalDate.of(2025, 6, 15))
                    .location("Original Location")
                    .organizer("Original Organizer")
                    .build());
            event.cancel();
            EventAssert.assertThat(event).hasStatus(EventStatus.CANCELLED);

            assertThatThrownBy(() -> event.update(EventUpdateEventBuilder.builder()
                    .name("New Name").eventDate(LocalDate.of(2025, 7, 20)).location("New Location").organizer("New Organizer").build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("Cannot update event in CANCELLED status");
        }

        @Test
        @DisplayName("should fail to update with null name")
        void shouldFailToUpdateWithNullName() {
            Event event = Event.create(defaultCreateEvent());

            assertThatThrownBy(() -> event.update(EventUpdateEventBuilder.builder()
                    .name(null).eventDate(LocalDate.of(2025, 7, 20)).location("Location").organizer("Organizer").build()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("name");
        }

        @Test
        @DisplayName("should fail to update with blank name")
        void shouldFailToUpdateWithBlankName() {
            Event event = Event.create(defaultCreateEvent());

            assertThatThrownBy(() -> event.update(EventUpdateEventBuilder.builder()
                    .name("   ").eventDate(LocalDate.of(2025, 7, 20)).location("Location").organizer("Organizer").build()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("name");
        }

        @Test
        @DisplayName("should fail to update with null eventDate")
        void shouldFailToUpdateWithNullEventDate() {
            Event event = Event.create(defaultCreateEvent());

            assertThatThrownBy(() -> event.update(EventUpdateEventBuilder.builder()
                    .name("Event Name").eventDate(null).location("Location").organizer("Organizer").build()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("eventDate");
        }

        @Test
        @DisplayName("should update event with null location — location becomes null")
        void shouldUpdateEventWithNullLocation() {
            Event event = Event.create(defaultCreateEvent());

            event.update(EventUpdateEventBuilder.builder()
                    .name("Event Name").eventDate(LocalDate.of(2025, 7, 20)).location(null).organizer("Organizer").build());

            assertThat(event.getLocation()).isNull();
        }

        @Test
        @DisplayName("should fail to update with null organizer")
        void shouldFailToUpdateWithNullOrganizer() {
            Event event = Event.create(defaultCreateEvent());

            assertThatThrownBy(() -> event.update(EventUpdateEventBuilder.builder()
                    .name("Event Name").eventDate(LocalDate.of(2025, 7, 20)).location("Location").organizer(null).build()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("organizer");
        }

        @Test
        @DisplayName("should fail to update with blank organizer")
        void shouldFailToUpdateWithBlankOrganizer() {
            Event event = Event.create(defaultCreateEvent());

            assertThatThrownBy(() -> event.update(EventUpdateEventBuilder.builder()
                    .name("Event Name").eventDate(LocalDate.of(2025, 7, 20)).location("Location").organizer("   ").build()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("organizer");
        }
    }

    @Nested
    @DisplayName("SI policy")
    class SiPolicyOfEvent {

        @Test
        @DisplayName("create() defaults to SI required with rental when the command carries no policy")
        void createDefaultsPolicy() {
            Event event = Event.create(defaultCreateEvent());

            assertThat(event.getSiPolicy()).isEqualTo(SiPolicy.defaultPolicy());
        }

        @Test
        @DisplayName("create() stores the policy of the command")
        void createStoresPolicy() {
            Event event = Event.create(EventCreateEventBuilder.builder(defaultCreateEvent())
                    .siPolicy(SiPolicy.of(SiUsage.OPTIONAL, false))
                    .build());

            assertThat(event.getSiPolicy()).isEqualTo(SiPolicy.of(SiUsage.OPTIONAL, false));
        }

        @Test
        @DisplayName("createFromOris() applies the default policy")
        void createFromOrisAppliesDefaultPolicy() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Oris Race").eventDate(DEFAULT_DATE).location("Forest").organizer("OOB")
                    .build());

            assertThat(event.getSiPolicy()).isEqualTo(SiPolicy.defaultPolicy());
        }

        @Test
        @DisplayName("update() changes the policy on DRAFT and ACTIVE events")
        void updateChangesPolicy() {
            Event event = Event.create(defaultCreateEvent());

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .siPolicy(SiPolicy.of(SiUsage.NOT_USED, false)).build());
            assertThat(event.getSiPolicy()).isEqualTo(SiPolicy.of(SiUsage.NOT_USED, false));

            event.publish();
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .siPolicy(SiPolicy.of(SiUsage.OPTIONAL, true)).build());
            assertThat(event.getSiPolicy()).isEqualTo(SiPolicy.of(SiUsage.OPTIONAL, true));
        }

        @Test
        @DisplayName("update() without a policy keeps the current one")
        void updateWithoutPolicyKeepsCurrent() {
            Event event = Event.create(EventCreateEventBuilder.builder(defaultCreateEvent())
                    .siPolicy(SiPolicy.of(SiUsage.OPTIONAL, false)).build());

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event)).siPolicy(null).build());

            assertThat(event.getSiPolicy()).isEqualTo(SiPolicy.of(SiUsage.OPTIONAL, false));
        }

        @Test
        @DisplayName("UpdateEvent.from() carries the current policy")
        void updateFromCarriesPolicy() {
            Event event = Event.create(defaultCreateEvent());

            assertThat(Event.UpdateEvent.from(event).siPolicy()).isEqualTo(SiPolicy.defaultPolicy());
        }

        @Test
        @DisplayName("update() of the policy is refused on FINISHED and CANCELLED events")
        void updateRefusedOnEndedEvents() {
            Event finished = Event.create(defaultCreateEvent());
            finished.publish();
            finished.finish();
            Event cancelled = Event.create(defaultCreateEvent());
            cancelled.cancel();

            for (Event event : List.of(finished, cancelled)) {
                assertThatThrownBy(() -> event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                        .siPolicy(SiPolicy.of(SiUsage.NOT_USED, false)).build()))
                        .isInstanceOf(BusinessRuleViolationException.class);
                assertThat(event.getSiPolicy()).isEqualTo(SiPolicy.defaultPolicy());
            }
        }

        @Test
        @DisplayName("syncFromOris() leaves the policy untouched")
        void syncFromOrisKeepsPolicy() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Oris Race").eventDate(DEFAULT_DATE).location("Forest").organizer("OOB")
                    .build());
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .siPolicy(SiPolicy.of(SiUsage.OPTIONAL, false)).build());

            event.syncFromOris(EventSyncFromOrisBuilder.builder()
                    .name("Renamed").eventDate(DEFAULT_DATE).location("Forest").organizer("OOB")
                    .categories(List.of())
                    .build());

            assertThat(event.getSiPolicy()).isEqualTo(SiPolicy.of(SiUsage.OPTIONAL, false));
        }
    }

    @Nested
    @DisplayName("Member info")
    class MemberInfoOfEvent {

        @Test
        @DisplayName("create() stores the member info")
        void createStoresMemberInfo() {
            Event event = Event.create(EventCreateEventBuilder.builder(defaultCreateEvent())
                    .memberInfo("Sraz v 8:00 u nádraží").build());

            assertThat(event.getMemberInfo()).contains("Sraz v 8:00 u nádraží");
        }

        @Test
        @DisplayName("create() stores blank member info as absent")
        void createStoresBlankAsAbsent() {
            Event event = Event.create(EventCreateEventBuilder.builder(defaultCreateEvent())
                    .memberInfo("   ").build());

            assertThat(event.getMemberInfo()).isEmpty();
        }

        @Test
        @DisplayName("update() sets and clears the member info")
        void updateSetsAndClears() {
            Event event = Event.create(defaultCreateEvent());

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .memberInfo("Vezměte svačinu").build());
            assertThat(event.getMemberInfo()).contains("Vezměte svačinu");

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .memberInfo("").build());
            assertThat(event.getMemberInfo()).isEmpty();
        }

        @Test
        @DisplayName("UpdateEvent.from() carries the current member info")
        void updateFromCarriesMemberInfo() {
            Event event = Event.create(EventCreateEventBuilder.builder(defaultCreateEvent())
                    .memberInfo("Parkování u hřiště").build());

            assertThat(Event.UpdateEvent.from(event).memberInfo()).isEqualTo("Parkování u hřiště");
        }

        @Test
        @DisplayName("update() is refused for a FINISHED event")
        void updateRefusedForFinished() {
            Event event = Event.create(defaultCreateEvent());
            event.publish();
            event.finish();

            assertThatThrownBy(() -> event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .memberInfo("Pozdě").build()))
                    .isInstanceOf(EventNotUpdatableException.class);
        }

        @Test
        @DisplayName("syncFromOris() leaves the member info untouched")
        void syncFromOrisKeepsMemberInfo() {
            Event event = Event.create(EventCreateEventBuilder.builder(defaultCreateEvent())
                    .memberInfo("Sraz v 8:00").build());

            event.syncFromOris(EventSyncFromOrisBuilder.builder()
                    .name("Renamed").eventDate(DEFAULT_DATE).location("Forest").organizer("OOB")
                    .categories(List.of())
                    .build());

            assertThat(event.getMemberInfo()).contains("Sraz v 8:00");
        }
    }

    @Nested
    @DisplayName("Shared transport / accommodation offer flags")
    class SharedServiceOfferFlags {

        @Test
        @DisplayName("create() persists both flags when set")
        void createPersistsBothFlagsWhenSet() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(DEFAULT_DATE).location("Forest").organizer("Club")
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS))
                    .sharedAccommodationEnabled(true)
                    .build());

            assertThat(event.getTransportOffer().hasBus()).isTrue();
            assertThat(event.isSharedAccommodationEnabled()).isTrue();
        }

        @Test
        @DisplayName("create() defaults both flags to false when the command omits them")
        void createDefaultsBothFlagsToFalseWhenOmitted() {
            Event event = Event.create(defaultCreateEvent());

            assertThat(event.getTransportOffer().hasBus()).isFalse();
            assertThat(event.isSharedAccommodationEnabled()).isFalse();
        }

        @Test
        @DisplayName("create() sets only the flag that is ticked, leaving the other off")
        void createSetsOnlyTheTickedFlag() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(DEFAULT_DATE).location("Forest").organizer("Club")
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS))
                    .build());

            assertThat(event.getTransportOffer().hasBus()).isTrue();
            assertThat(event.isSharedAccommodationEnabled()).isFalse();
        }

        @Test
        @DisplayName("updateEvent() toggles a flag on a DRAFT event")
        void updateTogglesFlagOnDraftEvent() {
            Event event = Event.create(defaultCreateEvent());
            EventAssert.assertThat(event).hasStatus(EventStatus.DRAFT);

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .sharedAccommodationEnabled(true)
                    .build());

            assertThat(event.isSharedAccommodationEnabled()).isTrue();
            assertThat(event.getTransportOffer().hasBus()).isFalse();
        }

        @Test
        @DisplayName("updateEvent() toggles a flag on an ACTIVE event")
        void updateTogglesFlagOnActiveEvent() {
            Event event = Event.create(defaultCreateEvent());
            event.publish();
            EventAssert.assertThat(event).hasStatus(EventStatus.ACTIVE);

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS))
                    .build());

            assertThat(event.getTransportOffer().hasBus()).isTrue();
        }

        @Test
        @DisplayName("updateEvent() can turn a flag back off")
        void updateCanTurnFlagOff() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(DEFAULT_DATE).location("Forest").organizer("Club")
                    .sharedAccommodationEnabled(true)
                    .build());

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .sharedAccommodationEnabled(false)
                    .build());

            assertThat(event.isSharedAccommodationEnabled()).isFalse();
        }

        @Test
        @DisplayName("updateEvent() raises the existing 'cannot be modified' rule on a FINISHED event")
        void updateRejectedOnFinishedEvent() {
            Event event = Event.create(defaultCreateEvent());
            event.publish();
            event.finish();

            assertThatThrownBy(() -> event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS))
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("Cannot update event in FINISHED status");
        }

        @Test
        @DisplayName("updateEvent() raises the existing 'cannot be modified' rule on a CANCELLED event")
        void updateRejectedOnCancelledEvent() {
            Event event = Event.create(defaultCreateEvent());
            event.cancel();

            assertThatThrownBy(() -> event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .sharedAccommodationEnabled(true)
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("Cannot update event in CANCELLED status");
        }

        @Test
        @DisplayName("turning sharedAccommodationEnabled off does not mutate registrations that chose it; turning it back on leaves the choices intact")
        void turningAccommodationOffKeepsRegistrationChoices() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(LocalDate.now().plusDays(30)).location("Forest").organizer("Club")
                    .sharedAccommodationEnabled(true)
                    .build());
            event.publish();
            MemberId memberId = new MemberId(UUID.randomUUID());
            event.registerMember(memberId, EventRegisterCommandBuilder.builder().siCardNumber("123456").wantsSharedAccommodation(true).build());
            assertThat(event.findRegistration(memberId).orElseThrow().wantsSharedAccommodation()).isTrue();

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .sharedAccommodationEnabled(false)
                    .build());

            assertThat(event.isSharedAccommodationEnabled()).isFalse();
            assertThat(event.findRegistration(memberId).orElseThrow().wantsSharedAccommodation()).isTrue();

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .sharedAccommodationEnabled(true)
                    .build());

            assertThat(event.isSharedAccommodationEnabled()).isTrue();
            assertThat(event.findRegistration(memberId).orElseThrow().wantsSharedAccommodation()).isTrue();
        }
    }

    @Nested
    @DisplayName("Registration notes")
    class RegistrationNotes {

        private Event openEvent() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(LocalDate.now().plusDays(30)).location("Forest").organizer("Club")
                    .build());
            event.publish();
            return event;
        }

        @Test
        @DisplayName("registerMember() records both notes")
        void registersWithNotes() {
            Event event = openEvent();
            MemberId memberId = new MemberId(UUID.randomUUID());

            event.registerMember(memberId, EventRegisterCommandBuilder.builder().siCardNumber("123456").internalNote(RegistrationNote.ofNullable("for club")).orisNote(RegistrationNote.ofNullable("for ORIS")).build());

            EventRegistration registration = event.findRegistration(memberId).orElseThrow();
            assertThat(registration.internalNote().text()).isEqualTo("for club");
            assertThat(registration.orisNote().text()).isEqualTo("for ORIS");
        }

        @Test
        @DisplayName("registerMember() without notes leaves both notes empty")
        void registersWithoutNotes() {
            Event event = openEvent();
            MemberId memberId = new MemberId(UUID.randomUUID());

            register(event, memberId, SiCardNumber.of("123456"), null);

            EventRegistration registration = event.findRegistration(memberId).orElseThrow();
            assertThat(registration.internalNote()).isNull();
            assertThat(registration.orisNote()).isNull();
        }

        @Test
        @DisplayName("notes are not part of the registration toString()")
        void notesStayOutOfToString() {
            Event event = openEvent();
            MemberId memberId = new MemberId(UUID.randomUUID());
            event.registerMember(memberId, EventRegisterCommandBuilder.builder().siCardNumber("123456").internalNote(RegistrationNote.ofNullable("secret-internal")).orisNote(RegistrationNote.ofNullable("secret-oris")).build());

            assertThat(event.findRegistration(memberId).orElseThrow().toString())
                    .doesNotContain("secret-internal", "secret-oris");
        }
    }

    @Nested
    @DisplayName("Registration follows the SI policy")
    class RegistrationSiPolicy {

        private Event activeEvent(SiPolicy policy) {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(LocalDate.now().plusDays(30)).location("Forest").organizer("Club")
                    .siPolicy(policy)
                    .build());
            event.publish();
            return event;
        }

        private MemberId member() {
            return new MemberId(UUID.randomUUID());
        }

        private Event.RegisterCommand cmd(String si, boolean rent) {
            return EventRegisterCommandBuilder.builder().siCardNumber(si).wantsToRentSi(rent).build();
        }

        @Test
        @DisplayName("NOT_USED: registers without number and drops a supplied number and rental")
        void notUsedDropsValues() {
            Event event = activeEvent(SiPolicy.of(SiUsage.NOT_USED, false));
            MemberId m = member();

            event.registerMember(m, cmd("123456", true));

            EventRegistration r = event.findRegistration(m).orElseThrow();
            assertThat(r.siCardNumber()).isNull();
            assertThat(r.wantsToRentSi()).isFalse();
        }

        @Test
        @DisplayName("NOT_USED: ignores a malformed number instead of rejecting it")
        void notUsedIgnoresMalformedNumber() {
            Event event = activeEvent(SiPolicy.of(SiUsage.NOT_USED, false));
            MemberId m = member();

            event.registerMember(m, cmd("abc", false));

            assertThat(event.findRegistration(m).orElseThrow().siCardNumber()).isNull();
        }

        @Test
        @DisplayName("OPTIONAL: registers with an empty or blank number")
        void optionalAllowsEmpty() {
            Event event = activeEvent(SiPolicy.of(SiUsage.OPTIONAL, false));
            MemberId a = member();
            MemberId b = member();

            event.registerMember(a, cmd(null, false));
            event.registerMember(b, cmd("  ", false));

            assertThat(event.findRegistration(a).orElseThrow().siCardNumber()).isNull();
            assertThat(event.findRegistration(b).orElseThrow().siCardNumber()).isNull();
        }

        @Test
        @DisplayName("OPTIONAL with rental: records number and rental request")
        void optionalWithRental() {
            Event event = activeEvent(SiPolicy.of(SiUsage.OPTIONAL, true));
            MemberId m = member();

            event.registerMember(m, cmd("123456", true));

            EventRegistration r = event.findRegistration(m).orElseThrow();
            assertThat(r.siCardNumber()).isEqualTo(SiCardNumber.of("123456"));
            assertThat(r.wantsToRentSi()).isTrue();
        }

        @Test
        @DisplayName("REQUIRED: rejects missing number without rental")
        void requiredRejectsMissing() {
            Event event = activeEvent(SiPolicy.of(SiUsage.REQUIRED, true));

            assertThatThrownBy(() -> event.registerMember(member(), cmd(null, false)))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("SI card number is required");
            assertThat(event.getRegistrations()).isEmpty();
        }

        @Test
        @DisplayName("REQUIRED with rental allowed: accepts rental instead of a number")
        void requiredAcceptsRental() {
            Event event = activeEvent(SiPolicy.of(SiUsage.REQUIRED, true));
            MemberId m = member();

            event.registerMember(m, cmd(null, true));

            EventRegistration r = event.findRegistration(m).orElseThrow();
            assertThat(r.siCardNumber()).isNull();
            assertThat(r.wantsToRentSi()).isTrue();
        }

        @Test
        @DisplayName("rejects rental when the event does not allow it")
        void rejectsRentalWhenNotAllowed() {
            Event event = activeEvent(SiPolicy.of(SiUsage.REQUIRED, false));

            assertThatThrownBy(() -> event.registerMember(member(), cmd("123456", true)))
                    .isInstanceOf(BusinessRuleViolationException.class);
        }

        private Event.EditRegistrationCommand edit(String si, EventCategoryId category, boolean rent) {
            return EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(si == null ? null : SiCardNumber.of(si))
                    .categoryId(category)
                    .wantsToRentSi(rent)
                    .build();
        }

        private Event eventWithRegistrationOutsidePolicy(MemberId m, SiPolicy later, boolean rent) {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(LocalDate.now().plusDays(30)).location("Forest").organizer("Club")
                    .categories(List.of(EventCategory.create("M21"), EventCategory.create("M35")))
                    .siPolicy(SiPolicy.of(SiUsage.OPTIONAL, true))
                    .build());
            event.publish();
            event.registerMember(m, EventRegisterCommandBuilder.builder()
                    .categoryId(event.getCategories().get(0).id()).wantsToRentSi(rent).build());
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event)).siPolicy(later).build());
            return event;
        }

        @Test
        @DisplayName("editing only the category of a registration that does not fit the policy is refused and changes nothing")
        void categoryOnlyEditOnNonFittingRegistrationRefused() {
            MemberId m = member();
            Event event = eventWithRegistrationOutsidePolicy(m, SiPolicy.of(SiUsage.REQUIRED, false), false);
            EventRegistration before = event.findRegistration(m).orElseThrow();
            EventCategoryId other = event.getCategories().get(1).id();

            assertThatThrownBy(() -> event.editRegistration(m, edit(null, other, false)))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("SI card number is required");

            assertThat(event.findRegistration(m).orElseThrow()).isEqualTo(before);
        }

        @Test
        @DisplayName("the same category edit with a valid SI number succeeds")
        void categoryEditWithValidNumberSucceeds() {
            MemberId m = member();
            Event event = eventWithRegistrationOutsidePolicy(m, SiPolicy.of(SiUsage.REQUIRED, false), false);
            EventCategoryId other = event.getCategories().get(1).id();

            event.editRegistration(m, edit("123456", other, false));

            EventRegistration r = event.findRegistration(m).orElseThrow();
            assertThat(r.categoryId()).isEqualTo(other);
            assertThat(r.siCardNumber()).isEqualTo(SiCardNumber.of("123456"));
        }

        @Test
        @DisplayName("REQUIRED without rental: kept rental flag, no number is refused only for the missing number")
        void keptRentalWithoutNumberRefused() {
            MemberId m = member();
            Event event = eventWithRegistrationOutsidePolicy(m, SiPolicy.of(SiUsage.REQUIRED, false), true);

            assertThatThrownBy(() -> event.editRegistration(m, edit(null, event.getCategories().get(0).id(), false)))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("SI card number is required");
            assertThat(event.findRegistration(m).orElseThrow().wantsToRentSi()).isTrue();
        }

        @Test
        @DisplayName("REQUIRED without rental: kept rental flag with a number succeeds and the flag stays")
        void keptRentalWithNumberSucceeds() {
            MemberId m = member();
            Event event = eventWithRegistrationOutsidePolicy(m, SiPolicy.of(SiUsage.REQUIRED, false), true);

            event.editRegistration(m, edit("123456", event.getCategories().get(0).id(), false));

            EventRegistration r = event.findRegistration(m).orElseThrow();
            assertThat(r.siCardNumber()).isEqualTo(SiCardNumber.of("123456"));
            assertThat(r.wantsToRentSi()).isTrue();
        }

        @Test
        @DisplayName("OPTIONAL without rental: kept rental flag stays editable")
        void keptRentalOptionalSucceeds() {
            MemberId m = member();
            Event event = eventWithRegistrationOutsidePolicy(m, SiPolicy.of(SiUsage.OPTIONAL, false), true);
            EventCategoryId other = event.getCategories().get(1).id();

            event.editRegistration(m, edit(null, other, false));

            EventRegistration r = event.findRegistration(m).orElseThrow();
            assertThat(r.categoryId()).isEqualTo(other);
            assertThat(r.wantsToRentSi()).isTrue();
        }

        @Test
        @DisplayName("NOT_USED: a registration without SI values stays editable")
        void notUsedNeverFails() {
            MemberId m = member();
            Event event = eventWithRegistrationOutsidePolicy(m, SiPolicy.of(SiUsage.NOT_USED, false), false);
            EventCategoryId other = event.getCategories().get(1).id();

            event.editRegistration(m, edit(null, other, false));

            assertThat(event.findRegistration(m).orElseThrow().categoryId()).isEqualTo(other);
        }

        @Test
        @DisplayName("changing SI values must fit the policy")
        void changedSiValuesValidated() {
            Event event = activeEvent(SiPolicy.of(SiUsage.REQUIRED, false));
            MemberId m = member();
            event.registerMember(m, cmd("123456", false));

            assertThatThrownBy(() -> event.editRegistration(m, edit(null, null, false)))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("SI card number is required");
            assertThat(event.findRegistration(m).orElseThrow().siCardNumber()).isEqualTo(SiCardNumber.of("123456"));
        }

        @Test
        @DisplayName("rental can be switched off in favour of a number")
        void rentalSwitchedOff() {
            Event event = activeEvent(SiPolicy.of(SiUsage.REQUIRED, true));
            MemberId m = member();
            event.registerMember(m, cmd(null, true));

            event.editRegistration(m, edit("123456", null, false));

            EventRegistration r = event.findRegistration(m).orElseThrow();
            assertThat(r.siCardNumber()).isEqualTo(SiCardNumber.of("123456"));
            assertThat(r.wantsToRentSi()).isFalse();
        }

        @Test
        @DisplayName("NOT_USED: number and rental are kept on edit")
        void notUsedKeepsValues() {
            MemberId m = member();
            Event event = activeEvent(SiPolicy.of(SiUsage.REQUIRED, true));
            event.registerMember(m, cmd("123456", true));
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .siPolicy(SiPolicy.of(SiUsage.NOT_USED, false)).build());

            event.editRegistration(m, edit(null, null, false));

            EventRegistration r = event.findRegistration(m).orElseThrow();
            assertThat(r.siCardNumber()).isEqualTo(SiCardNumber.of("123456"));
            assertThat(r.wantsToRentSi()).isTrue();
        }

        @Test
        @DisplayName("edit rejects a new rental request when the event does not allow rental")
        void editRejectsRentalWhenNotAllowed() {
            Event event = activeEvent(SiPolicy.of(SiUsage.OPTIONAL, false));
            MemberId m = member();
            event.registerMember(m, cmd("123456", false));

            event.editRegistration(m, edit("123456", null, true));

            assertThat(event.findRegistration(m).orElseThrow().wantsToRentSi()).isFalse();
        }
    }

    @Nested
    @DisplayName("Registration shared transport / accommodation choices")
    class RegistrationSharedServiceChoices {

        private Event activeEvent() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(LocalDate.now().plusDays(30)).location("Forest").organizer("Club")
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS))
                    .sharedAccommodationEnabled(true)
                    .build());
            event.publish();
            return event;
        }

        @Test
        @DisplayName("registerMember() records both choice flags when the member picks them")
        void registerMemberRecordsBothChoiceFlags() {
            Event event = activeEvent();
            MemberId memberId = new MemberId(UUID.randomUUID());

            event.registerMember(memberId, EventRegisterCommandBuilder.builder().siCardNumber("123456").transport(new com.klabis.events.domain.TransportChoice.WantsTransport()).wantsSharedAccommodation(true).build());

            EventRegistration registration = event.findRegistration(memberId).orElseThrow();
            assertThat(registration.wantsSharedTransport()).isTrue();
            assertThat(registration.wantsSharedAccommodation()).isTrue();
        }

        @Test
        @DisplayName("registerMember() records exactly the flags passed, mixed on/off")
        void registerMemberRecordsMixedChoiceFlags() {
            Event event = activeEvent();
            MemberId memberId = new MemberId(UUID.randomUUID());

            event.registerMember(memberId, EventRegisterCommandBuilder.builder().siCardNumber("123456").transport(new com.klabis.events.domain.TransportChoice.WantsTransport()).build());

            EventRegistration registration = event.findRegistration(memberId).orElseThrow();
            assertThat(registration.wantsSharedTransport()).isTrue();
            assertThat(registration.wantsSharedAccommodation()).isFalse();
        }

        @Test
        @DisplayName("registerMember() defaults both choice flags to false when the 3-arg overload is used")
        void registerMemberDefaultsBothChoiceFlagsToFalse() {
            Event event = activeEvent();
            MemberId memberId = new MemberId(UUID.randomUUID());

            register(event, memberId, SiCardNumber.of("123456"), null);

            EventRegistration registration = event.findRegistration(memberId).orElseThrow();
            assertThat(registration.wantsSharedTransport()).isFalse();
            assertThat(registration.wantsSharedAccommodation()).isFalse();
        }

        @Test
        @DisplayName("editRegistration() updates both choice flags under the open-registration window")
        void editRegistrationUpdatesBothChoiceFlags() {
            Event event = activeEvent();
            MemberId memberId = new MemberId(UUID.randomUUID());
            register(event, memberId, SiCardNumber.of("123456"), null);

            event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456"))
                    .transport(new com.klabis.events.domain.TransportChoice.WantsTransport())
                    .wantsSharedAccommodation(true)
                    .build());

            EventRegistration updated = event.findRegistration(memberId).orElseThrow();
            assertThat(updated.wantsSharedTransport()).isTrue();
            assertThat(updated.wantsSharedAccommodation()).isTrue();
        }

        @Test
        @DisplayName("editRegistration() can turn a previously-set choice back off")
        void editRegistrationTurnsChoiceOff() {
            Event event = activeEvent();
            MemberId memberId = new MemberId(UUID.randomUUID());
            event.registerMember(memberId, EventRegisterCommandBuilder.builder().siCardNumber("123456").transport(new com.klabis.events.domain.TransportChoice.WantsTransport()).wantsSharedAccommodation(true).build());

            event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456"))
                    .transport(new com.klabis.events.domain.TransportChoice.NoTransport())
                    .wantsSharedAccommodation(true)
                    .build());

            EventRegistration updated = event.findRegistration(memberId).orElseThrow();
            assertThat(updated.wantsSharedTransport()).isFalse();
            assertThat(updated.wantsSharedAccommodation()).isTrue();
        }

        @Test
        @DisplayName("editRegistration() retains stored choices when the event stopped offering shared services")
        void editRegistrationRetainsStoredChoicesWhenOffersDisabled() {
            Event event = activeEvent();
            MemberId memberId = new MemberId(UUID.randomUUID());
            event.registerMember(memberId, EventRegisterCommandBuilder.builder().siCardNumber("123456").transport(new com.klabis.events.domain.TransportChoice.WantsTransport()).wantsSharedAccommodation(true).build());
            event.update(EventUpdateEventBuilder.builder()
                    .name("Race").eventDate(LocalDate.now().plusDays(30)).organizer("Club")
                    .build());

            event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456"))
                    .build());

            EventRegistration updated = event.findRegistration(memberId).orElseThrow();
            assertThat(updated.wantsSharedTransport()).isTrue();
            assertThat(updated.wantsSharedAccommodation()).isTrue();
        }

        @Test
        @DisplayName("editRegistration() retains the stored choice only for the offer that was turned off")
        void editRegistrationRetainsChoiceOnlyForDisabledOffer() {
            Event event = activeEvent();
            MemberId memberId = new MemberId(UUID.randomUUID());
            event.registerMember(memberId, EventRegisterCommandBuilder.builder().siCardNumber("123456").transport(new com.klabis.events.domain.TransportChoice.WantsTransport()).wantsSharedAccommodation(true).build());
            event.update(EventUpdateEventBuilder.builder()
                    .name("Race").eventDate(LocalDate.now().plusDays(30)).organizer("Club")
                    .sharedAccommodationEnabled(true)
                    .build());

            event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456"))
                    .wantsSharedAccommodation(false)
                    .build());

            EventRegistration updated = event.findRegistration(memberId).orElseThrow();
            assertThat(updated.wantsSharedTransport()).isTrue();
            assertThat(updated.wantsSharedAccommodation()).isFalse();
        }

        @Test
        @DisplayName("editRegistration() is refused after the registration deadline")
        void editRegistrationRefusedAfterDeadline() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            Event event = EventTestDataBuilder.reconstructed(
                    EventId.generate(), "Test Event", LocalDate.now().plusDays(10),
                    "Location", "Organizer",
                    null, null, null,
                    RegistrationDeadlines.single(LocalDate.now().minusDays(1)),
                    EventStatus.ACTIVE, null,
                    List.of(),
                    null, null,
                    List.of(EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(memberId).siCardNumber(SiCardNumber.of("123456")).build())),
                    null
            );

            assertThatThrownBy(() -> event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456"))
                    .transport(new com.klabis.events.domain.TransportChoice.WantsTransport())
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("deadline");
        }

        @Test
        @DisplayName("editRegistration() is refused on or after the event date")
        void editRegistrationRefusedOnEventDate() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            Event event = EventTestDataBuilder.reconstructed(
                    EventId.generate(), "Test Event", LocalDate.now(),
                    "Location", "Organizer",
                    null, null, null, null, EventStatus.ACTIVE, null,
                    List.of(),
                    null, null,
                    List.of(EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(memberId).siCardNumber(SiCardNumber.of("123456")).build())),
                    null
            );

            assertThatThrownBy(() -> event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456"))
                    .wantsSharedAccommodation(true)
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("on or after event date");
        }

        @Test
        @DisplayName("editRegistration() changes both notes and keeps registration time")
        void editRegistrationChangesNotes() {
            Event event = activeEvent();
            MemberId memberId = new MemberId(UUID.randomUUID());
            event.registerMember(memberId, EventRegisterCommandBuilder.builder().siCardNumber("123456").internalNote(RegistrationNote.ofNullable("old internal")).orisNote(RegistrationNote.ofNullable("old oris")).build());
            Instant registeredAt = event.findRegistration(memberId).orElseThrow().registeredAt();

            event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456"))
                    .internalNote(RegistrationNote.ofNullable("new internal"))
                    .orisNote(RegistrationNote.ofNullable("new oris"))
                    .build());

            EventRegistration updated = event.findRegistration(memberId).orElseThrow();
            assertThat(RegistrationNote.textOrNull(updated.internalNote())).isEqualTo("new internal");
            assertThat(RegistrationNote.textOrNull(updated.orisNote())).isEqualTo("new oris");
            assertThat(updated.registeredAt()).isEqualTo(registeredAt);
        }

        @Test
        @DisplayName("editRegistration() clears notes when the command carries none")
        void editRegistrationClearsNotes() {
            Event event = activeEvent();
            MemberId memberId = new MemberId(UUID.randomUUID());
            event.registerMember(memberId, EventRegisterCommandBuilder.builder().siCardNumber("123456").internalNote(RegistrationNote.ofNullable("internal")).orisNote(RegistrationNote.ofNullable("oris")).build());

            event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456"))
                    .build());

            EventRegistration updated = event.findRegistration(memberId).orElseThrow();
            assertThat(updated.internalNote()).isNull();
            assertThat(updated.orisNote()).isNull();
        }

        @Test
        @DisplayName("editRegistration() does not change notes after the registration deadline")
        void editRegistrationWithNotesRefusedAfterDeadline() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            EventRegistration registration = EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                    .memberId(memberId).siCardNumber(SiCardNumber.of("123456"))
                    .internalNote(RegistrationNote.ofNullable("keep")).build());
            Event event = EventTestDataBuilder.anEvent()
                    .withRegistrationDeadline(LocalDate.now().minusDays(1))
                    .addRegistration(registration)
                    .buildPublished();

            assertThatThrownBy(() -> event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456"))
                    .internalNote(RegistrationNote.ofNullable("changed"))
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class);
            assertThat(RegistrationNote.textOrNull(event.findRegistration(memberId).orElseThrow().internalNote()))
                    .isEqualTo("keep");
        }
    }

    @Nested
    @DisplayName("Registration for a shared service the event does not offer")
    class RegistrationOfNotOfferedService {

        private final MemberId memberId = new MemberId(UUID.randomUUID());

        private Event activeEventWithoutSharedServices() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(LocalDate.now().plusDays(30)).location("Forest").organizer("Club")
                    .build());
            event.publish();
            return event;
        }

        private void registerAskingForBoth(Event event) {
            event.registerMember(memberId, EventRegisterCommandBuilder.builder()
                    .siCardNumber("123456").transport(new com.klabis.events.domain.TransportChoice.WantsTransport()).wantsSharedAccommodation(true).build());
        }

        private void offerBoth(Event event) {
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS))
                    .sharedAccommodationEnabled(true)
                    .build());
        }

        @Test
        @DisplayName("records no accommodation request while the accommodation offer is off")
        void recordsNoAccommodationRequestWhileOfferIsOff() {
            Event event = activeEventWithoutSharedServices();

            registerAskingForBoth(event);

            assertThat(event.findRegistration(memberId).orElseThrow().accommodationRequest()).isEmpty();
        }

        @Test
        @DisplayName("records no transport request while the event offers no transport")
        void recordsNoTransportRequestWhileNoTransportIsOffered() {
            Event event = activeEventWithoutSharedServices();

            registerAskingForBoth(event);

            assertThat(event.findRegistration(memberId).orElseThrow().transportRequest()).isEmpty();
        }

        @Test
        @DisplayName("shows the member among no requesters once the services are offered")
        void showsNoEarlyRequesterOnceServicesAreOffered() {
            Event event = activeEventWithoutSharedServices();
            registerAskingForBoth(event);

            offerBoth(event);

            assertThat(event.accommodationAllocation().requesters()).isEmpty();
            assertThat(event.transportSeating().requesters()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Shared transport / accommodation count queries")
    class SharedServiceCountQueries {

        private Event activeEvent() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(LocalDate.now().plusDays(30)).location("Forest").organizer("Club")
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS))
                    .sharedAccommodationEnabled(true)
                    .build());
            event.publish();
            return event;
        }

        private void register(Event event, boolean wantsTransport, boolean wantsAccommodation) {
            event.registerMember(new MemberId(UUID.randomUUID()), EventRegisterCommandBuilder.builder().siCardNumber("123456").transport(wantsTransport
                        ? new com.klabis.events.domain.TransportChoice.WantsTransport()
                        : new com.klabis.events.domain.TransportChoice.NoTransport()).wantsSharedAccommodation(wantsAccommodation).build());
        }

        @Test
        @DisplayName("counts each choice independently over a mixed set of registrations")
        void countsMixedRegistrations() {
            Event event = activeEvent();
            register(event, true, false);   // transport only
            register(event, false, true);   // accommodation only
            register(event, true, true);    // both
            register(event, false, false);  // neither

            assertThat(event.sharedTransportCount()).isEqualTo(2);
            assertThat(event.accommodationAllocation().placesTaken()).isEqualTo(2);
        }

        @Test
        @DisplayName("returns zero for each offer when no registration chose it")
        void countsZeroWhenNobodyChose() {
            Event event = activeEvent();
            register(event, false, false);

            assertThat(event.sharedTransportCount()).isEqualTo(0);
            assertThat(event.accommodationAllocation().placesTaken()).isEqualTo(0);
        }

        @Test
        @DisplayName("returns zero for an event with no registrations")
        void countsZeroWithNoRegistrations() {
            Event event = activeEvent();

            assertThat(event.sharedTransportCount()).isEqualTo(0);
            assertThat(event.accommodationAllocation().placesTaken()).isEqualTo(0);
        }

        @Test
        @DisplayName("accommodation count is zero while the offer is off; transport count is zero without a bus")
        void countIgnoresOfferFlag() {
            Event event = activeEvent();
            register(event, true, true);

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(TransportOffer.none())
                    .sharedAccommodationEnabled(false)
                    .build());

            assertThat(event.sharedTransportCount()).isEqualTo(0);
            assertThat(event.accommodationAllocation().placesTaken()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("Member Registration")
    class MemberRegistration {

        @Test
        @DisplayName("should register member when event is ACTIVE")
        void shouldRegisterMemberWhenEventIsActive() {
            Event event = Event.create(defaultCreateEvent());
            event.publish();
            EventAssert.assertThat(event).hasStatus(EventStatus.ACTIVE);

            MemberId memberId = new MemberId(UUID.randomUUID());
            SiCardNumber siCardNumber = SiCardNumber.of("123456");

            register(event, memberId, siCardNumber, null);

            assertThat(event.getRegistrations()).hasSize(1);
            assertThat(event.findRegistration(memberId)).isPresent();
        }

        @Test
        @DisplayName("should fail to register member when event is DRAFT")
        void shouldFailToRegisterMemberWhenEventIsDraft() {
            Event event = Event.create(defaultCreateEvent());
            EventAssert.assertThat(event).hasStatus(EventStatus.DRAFT);

            MemberId memberId = new MemberId(UUID.randomUUID());
            SiCardNumber siCardNumber = SiCardNumber.of("123456");

            assertThatThrownBy(() -> register(event, memberId, siCardNumber, null))
                    .isInstanceOf(RegistrationNotOpenException.class)
                    .hasMessageContaining("Registration is only allowed for ACTIVE events");
        }

        @Test
        @DisplayName("should fail to register member when event is FINISHED")
        void shouldFailToRegisterMemberWhenEventIsFinished() {
            Event event = Event.create(defaultCreateEvent());
            event.publish();
            event.finish();
            EventAssert.assertThat(event).hasStatus(EventStatus.FINISHED);

            MemberId memberId = new MemberId(UUID.randomUUID());
            SiCardNumber siCardNumber = SiCardNumber.of("123456");

            assertThatThrownBy(() -> register(event, memberId, siCardNumber, null))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("Registration is only allowed for ACTIVE events");
        }

        @Test
        @DisplayName("should fail to register member when event is CANCELLED")
        void shouldFailToRegisterMemberWhenEventIsCancelled() {
            Event event = Event.create(defaultCreateEvent());
            event.cancel();
            EventAssert.assertThat(event).hasStatus(EventStatus.CANCELLED);

            MemberId memberId = new MemberId(UUID.randomUUID());
            SiCardNumber siCardNumber = SiCardNumber.of("123456");

            assertThatThrownBy(() -> register(event, memberId, siCardNumber, null))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("Registration is only allowed for ACTIVE events");
        }

        @Test
        @DisplayName("should prevent duplicate registration for same member")
        void shouldPreventDuplicateRegistrationForSameMember() {
            Event event = Event.create(defaultCreateEvent());
            event.publish();

            MemberId memberId = new MemberId(UUID.randomUUID());
            SiCardNumber siCardNumber = SiCardNumber.of("123456");
            register(event, memberId, siCardNumber, null);

            assertThatThrownBy(() -> register(event, memberId, SiCardNumber.of("654321"), null))
                    .isInstanceOf(DuplicateRegistrationException.class)
                    .hasMessageContaining("already registered");
        }

        @Test
        @DisplayName("should unregister member before event date")
        void shouldUnregisterMemberBeforeEventDate() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event")
                    .eventDate(LocalDate.now().plusDays(1))
                    .location("Test Location")
                    .organizer("Test Organizer")
                    .build());
            event.publish();

            MemberId memberId = new MemberId(UUID.randomUUID());
            SiCardNumber siCardNumber = SiCardNumber.of("123456");
            register(event, memberId, siCardNumber, null);
            assertThat(event.getRegistrations()).hasSize(1);

            event.unregisterMember(EventUnregisterMemberBuilder.builder().memberId(memberId).build());

            assertThat(event.getRegistrations()).isEmpty();
            assertThat(event.findRegistration(memberId)).isEmpty();
        }

        @Test
        @DisplayName("should fail to unregister member on event date")
        void shouldFailToUnregisterMemberOnEventDate() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            Event event = EventTestDataBuilder.reconstructed(
                    EventId.generate(), "Test Event", LocalDate.now(),
                    "Test Location", "Test Organizer",
                    null, null, null, null, EventStatus.ACTIVE, null,
                    List.of(),
                    null, null,
                    List.of(EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(memberId).siCardNumber(SiCardNumber.of("123456")).build())),
                    null
            );

            assertThatThrownBy(() -> event.unregisterMember(EventUnregisterMemberBuilder.builder().memberId(memberId).build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("on or after event date");
        }

        @Test
        @DisplayName("should fail to unregister member after event date")
        void shouldFailToUnregisterMemberAfterEventDate() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            Event event = EventTestDataBuilder.reconstructed(
                    EventId.generate(), "Test Event", LocalDate.now().minusDays(1),
                    "Test Location", "Test Organizer",
                    null, null, null, null, EventStatus.ACTIVE, null,
                    List.of(),
                    null, null,
                    List.of(EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(memberId).siCardNumber(SiCardNumber.of("123456")).build())),
                    null
            );

            assertThatThrownBy(() -> event.unregisterMember(EventUnregisterMemberBuilder.builder().memberId(memberId).build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("on or after event date");
        }

        @Test
        @DisplayName("should fail to unregister member that is not registered")
        void shouldFailToUnregisterMemberThatIsNotRegistered() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event")
                    .eventDate(LocalDate.now().plusDays(1))
                    .location("Test Location")
                    .organizer("Test Organizer")
                    .build());
            event.publish();

            MemberId memberId = new MemberId(UUID.randomUUID());

            assertThatThrownBy(() -> event.unregisterMember(EventUnregisterMemberBuilder.builder().memberId(memberId).build()))
                    .isInstanceOf(RegistrationNotFoundException.class)
                    .hasMessageContaining("not registered");
        }

        @Test
        @DisplayName("should find registration by memberId when registered")
        void shouldFindRegistrationByMemberIdWhenRegistered() {
            Event event = Event.create(defaultCreateEvent());
            event.publish();

            MemberId memberId = new MemberId(UUID.randomUUID());
            SiCardNumber siCardNumber = SiCardNumber.of("123456");
            register(event, memberId, siCardNumber, null);

            var foundRegistration = event.findRegistration(memberId);

            assertThat(foundRegistration).isPresent();
            assertThat(foundRegistration.get().memberId()).isEqualTo(memberId);
            assertThat(foundRegistration.get().siCardNumber()).isEqualTo(siCardNumber);
        }

        @Test
        @DisplayName("should return empty when finding non-existent registration")
        void shouldReturnEmptyWhenFindingNonExistentRegistration() {
            Event event = Event.create(defaultCreateEvent());
            event.publish();

            MemberId memberId = new MemberId(UUID.randomUUID());

            var foundRegistration = event.findRegistration(memberId);

            assertThat(foundRegistration).isEmpty();
        }

        @Test
        @DisplayName("should return unmodifiable list of registrations")
        void shouldReturnUnmodifiableListOfRegistrations() {
            Event event = Event.create(defaultCreateEvent());
            event.publish();

            MemberId memberId1 = new MemberId(UUID.randomUUID());
            MemberId memberId2 = new MemberId(UUID.randomUUID());
            SiCardNumber siCardNumber1 = SiCardNumber.of("123456");
            SiCardNumber siCardNumber2 = SiCardNumber.of("654321");

            register(event, memberId1, siCardNumber1, null);
            register(event, memberId2, siCardNumber2, null);

            var registrations = event.getRegistrations();

            assertThat(registrations).hasSize(2);

            assertThatThrownBy(() -> registrations.add(EventRegistration.create(
                    EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(new MemberId(UUID.randomUUID()))
                            .siCardNumber(SiCardNumber.of("111111"))
                            .build())))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("should register member with category when event has categories")
        void shouldRegisterMemberWithCategoryWhenEventHasCategories() {
            EventCategory m21 = EventCategory.create("M21");
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(DEFAULT_DATE).location("Forest").organizer("Club")
                    .categories(List.of(m21, EventCategory.create("W35")))
                    .build());
            event.publish();
            MemberId memberId = new MemberId(UUID.randomUUID());

            register(event, memberId, SiCardNumber.of("123456"), m21.id());

            assertThat(event.findRegistration(memberId)).isPresent();
            assertThat(event.findRegistration(memberId).get().categoryId()).isEqualTo(m21.id());
        }

        @Test
        @DisplayName("should throw when category is not provided but event has categories")
        void shouldThrowWhenCategoryMissingForEventWithCategories() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(DEFAULT_DATE).location("Forest").organizer("Club")
                    .categories(List.of(EventCategory.create("M21"), EventCategory.create("W35")))
                    .build());
            event.publish();
            MemberId memberId = new MemberId(UUID.randomUUID());

            assertThatThrownBy(() -> register(event, memberId, SiCardNumber.of("123456"), null))
                    .isInstanceOf(CategoryRequiredException.class)
                    .hasMessageContaining("Category is required");
        }

        @Test
        @DisplayName("should throw when category is not in event's category list")
        void shouldThrowWhenCategoryNotInEventCategoryList() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(DEFAULT_DATE).location("Forest").organizer("Club")
                    .categories(List.of(EventCategory.create("M21"), EventCategory.create("W35")))
                    .build());
            event.publish();
            MemberId memberId = new MemberId(UUID.randomUUID());
            EventCategoryId unknownCategoryId = EventCategoryId.generate();

            assertThatThrownBy(() -> register(event, memberId, SiCardNumber.of("123456"), unknownCategoryId))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("not available");
        }

        @Test
        @DisplayName("should register without category when event has no categories")
        void shouldRegisterWithoutCategoryWhenEventHasNoCategories() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(DEFAULT_DATE).location("Forest").organizer("Club")
                    .build());
            event.publish();
            MemberId memberId = new MemberId(UUID.randomUUID());

            register(event, memberId, SiCardNumber.of("123456"), null);

            assertThat(event.findRegistration(memberId)).isPresent();
            assertThat(event.findRegistration(memberId).get().categoryId()).isNull();
        }

        @Test
        @DisplayName("should ignore provided category when event has no categories")
        void shouldIgnoreCategoryWhenEventHasNoCategories() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(DEFAULT_DATE).location("Forest").organizer("Club")
                    .build());
            event.publish();
            MemberId memberId = new MemberId(UUID.randomUUID());

            register(event, memberId, SiCardNumber.of("123456"), EventCategoryId.generate());

            assertThat(event.findRegistration(memberId)).isPresent();
            assertThat(event.findRegistration(memberId).get().categoryId()).isNull();
        }
    }

    @Nested
    @DisplayName("areRegistrationsOpen()")
    class AreRegistrationsOpen {

        @Test
        @DisplayName("should return true when event is ACTIVE and eventDate is in the future")
        void shouldReturnTrueWhenActiveAndDateInFuture() {
            LocalDate futureDate = LocalDate.now().plusDays(1);
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race 2026").eventDate(futureDate).location("Forest").organizer("Club").build());
            event.publish();

            assertThat(event.areRegistrationsOpen()).isTrue();
        }

        @Test
        @DisplayName("should return false when event is ACTIVE but eventDate is today")
        void shouldReturnFalseWhenActiveAndDateIsToday() {
            LocalDate today = LocalDate.now();
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race Today").eventDate(today).location("Forest").organizer("Club").build());
            event.publish();

            assertThat(event.areRegistrationsOpen()).isFalse();
        }

        @Test
        @DisplayName("should return false when event is ACTIVE but eventDate is in the past")
        void shouldReturnFalseWhenActiveAndDateInPast() {
            LocalDate pastDate = LocalDate.now().minusDays(1);
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Past Race").eventDate(pastDate).location("Forest").organizer("Club").build());
            event.publish();

            assertThat(event.areRegistrationsOpen()).isFalse();
        }

        @Test
        @DisplayName("should return false when event is DRAFT even if eventDate is in the future")
        void shouldReturnFalseWhenDraftAndDateInFuture() {
            LocalDate futureDate = LocalDate.now().plusDays(7);
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Future Draft").eventDate(futureDate).location("Forest").organizer("Club").build());

            assertThat(event.areRegistrationsOpen()).isFalse();
        }

        @Test
        @DisplayName("should return false when event is CANCELLED even if eventDate is in the future")
        void shouldReturnFalseWhenCancelledAndDateInFuture() {
            LocalDate futureDate = LocalDate.now().plusDays(7);
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Cancelled Race").eventDate(futureDate).location("Forest").organizer("Club").build());
            event.cancel();

            assertThat(event.areRegistrationsOpen()).isFalse();
        }

        @Test
        @DisplayName("should return false when event is FINISHED even if eventDate is in the future")
        void shouldReturnFalseWhenFinishedAndDateInFuture() {
            LocalDate futureDate = LocalDate.now().plusDays(7);
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Finished Race").eventDate(futureDate).location("Forest").organizer("Club").build());
            event.publish();
            event.finish();

            assertThat(event.areRegistrationsOpen()).isFalse();
        }

        @Test
        @DisplayName("should return true when ACTIVE event has deadline in the future")
        void shouldReturnTrueWhenActiveAndDeadlineInFuture() {
            LocalDate futureDate = LocalDate.now().plusDays(10);
            LocalDate deadline = LocalDate.now().plusDays(5);
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race with Deadline").eventDate(futureDate).location("Forest").organizer("Club")
                    .registrationDeadlines(RegistrationDeadlines.single(deadline)).build());
            event.publish();

            assertThat(event.areRegistrationsOpen()).isTrue();
        }

        @Test
        @DisplayName("should return false when ACTIVE event registration deadline has passed")
        void shouldReturnFalseWhenDeadlinePassed() {
            LocalDate futureDate = LocalDate.now().plusDays(10);
            LocalDate pastDeadline = LocalDate.now().minusDays(1);
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race Closed").eventDate(futureDate).location("Forest").organizer("Club")
                    .registrationDeadlines(RegistrationDeadlines.single(pastDeadline)).build());
            event.publish();

            assertThat(event.areRegistrationsOpen()).isFalse();
        }

        @Test
        @DisplayName("should return true when ACTIVE event registration deadline is today")
        void shouldReturnTrueWhenDeadlineIsToday() {
            LocalDate futureDate = LocalDate.now().plusDays(10);
            LocalDate todayDeadline = LocalDate.now();
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race Deadline Today").eventDate(futureDate).location("Forest").organizer("Club")
                    .registrationDeadlines(RegistrationDeadlines.single(todayDeadline)).build());
            event.publish();

            assertThat(event.areRegistrationsOpen()).isTrue();
        }

        @Test
        @DisplayName("should return true when ACTIVE event has multiple deadlines and last is in future")
        void shouldReturnTrueWhenMultipleDeadlinesAndLastInFuture() {
            LocalDate futureDate = LocalDate.now().plusDays(30);
            RegistrationDeadlines deadlines = new RegistrationDeadlines(
                    java.util.Optional.of(LocalDate.now().minusDays(5)),
                    java.util.Optional.of(LocalDate.now().plusDays(10)),
                    java.util.Optional.of(LocalDate.now().plusDays(20))
            );
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Multi-Deadline Race").eventDate(futureDate).location("Forest").organizer("Club")
                    .registrationDeadlines(deadlines).build());
            event.publish();

            assertThat(event.areRegistrationsOpen()).isTrue();
        }

        @Test
        @DisplayName("should return false when ACTIVE event has multiple deadlines and all are in the past")
        void shouldReturnFalseWhenAllDeadlinesPassed() {
            LocalDate futureDate = LocalDate.now().plusDays(30);
            RegistrationDeadlines deadlines = new RegistrationDeadlines(
                    java.util.Optional.of(LocalDate.now().minusDays(20)),
                    java.util.Optional.of(LocalDate.now().minusDays(10)),
                    java.util.Optional.of(LocalDate.now().minusDays(1))
            );
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("All Deadlines Passed Race").eventDate(futureDate).location("Forest").organizer("Club")
                    .registrationDeadlines(deadlines).build());
            event.publish();

            assertThat(event.areRegistrationsOpen()).isFalse();
        }

        @Test
        @DisplayName("should reject create when any deadline exceeds event date")
        void shouldRejectCreateWhenDeadlineExceedsEventDate() {
            LocalDate eventDate = LocalDate.of(2026, 6, 1);
            RegistrationDeadlines deadlines = RegistrationDeadlines.of(
                    LocalDate.of(2026, 5, 1),
                    LocalDate.of(2026, 6, 2),
                    null
            );

            assertThatThrownBy(() -> Event.create(EventCreateEventBuilder.builder()
                    .name("Invalid Deadline Event")
                    .eventDate(eventDate)
                    .organizer("OOB")
                    .registrationDeadlines(deadlines)
                    .build()))
                    .isInstanceOf(com.klabis.common.exceptions.BusinessRuleViolationException.class)
                    .hasMessageContaining("deadline");
        }
    }

    @Nested
    @DisplayName("Domain Events (getDomainEvents, clearDomainEvents)")
    class DomainEvents {

        @Test
        @DisplayName("should not register any domain event when event is created")
        void shouldNotRegisterDomainEventWhenCreated() {
            Event event = Event.create(defaultCreateEvent());

            assertThat(event.getDomainEvents()).isEmpty();
        }

        @Test
        @DisplayName("should register EventPublishedEvent when event is published")
        void shouldRegisterEventPublishedEventWhenPublished() {
            Event event = Event.create(defaultCreateEvent());
            event.clearDomainEvents(); // Clear creation event

            event.publish();

            List<Object> domainEvents = event.getDomainEvents();
            assertThat(domainEvents)
                    .hasSize(1)
                    .first()
                    .isInstanceOf(EventPublishedEvent.class);

            EventPublishedEvent publishedEvent = (EventPublishedEvent) domainEvents.get(0);
            assertThat(publishedEvent.eventId()).isEqualTo(event.getId());
        }

        @Test
        @DisplayName("should register EventCancelledEvent when event is cancelled")
        void shouldRegisterEventCancelledEventWhenCancelled() {
            Event event = Event.create(defaultCreateEvent());
            event.clearDomainEvents(); // Clear creation event

            event.cancel();

            List<Object> domainEvents = event.getDomainEvents();
            assertThat(domainEvents)
                    .hasSize(1)
                    .first()
                    .isInstanceOf(EventCancelledEvent.class);

            EventCancelledEvent cancelledEvent = (EventCancelledEvent) domainEvents.get(0);
            assertThat(cancelledEvent.eventId()).isEqualTo(event.getId());
        }

        @Test
        @DisplayName("should register EventFinishedEvent when event is finished")
        void shouldRegisterEventFinishedEventWhenFinished() {
            Event event = Event.create(defaultCreateEvent());
            event.publish();
            event.clearDomainEvents(); // Clear previous events

            event.finish();

            List<Object> domainEvents = event.getDomainEvents();
            assertThat(domainEvents)
                    .hasSize(1)
                    .first()
                    .isInstanceOf(EventFinishedEvent.class);

            EventFinishedEvent finishedEvent = (EventFinishedEvent) domainEvents.get(0);
            assertThat(finishedEvent.eventId()).isEqualTo(event.getId());
        }

        @Test
        @DisplayName("should clear domain events after clearDomainEvents is called")
        void shouldClearDomainEventsAfterClear() {
            Event event = Event.create(defaultCreateEvent());
            event.publish();
            assertThat(event.getDomainEvents()).hasSize(1);

            event.clearDomainEvents();

            assertThat(event.getDomainEvents()).isEmpty();
        }

        @Test
        @DisplayName("should register EventUpdatedEvent when event is updated")
        void shouldRegisterEventUpdatedEventWhenUpdated() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Original Event")
                    .eventDate(LocalDate.of(2025, 7, 10))
                    .location("Original Location")
                    .organizer("Original Organizer")
                    .websiteUrl("https://original.com")
                    .build());
            event.clearDomainEvents(); // Clear creation event

            event.update(EventUpdateEventBuilder.builder()
                    .name("Updated Event")
                    .eventDate(LocalDate.of(2025, 7, 15))
                    .location("Updated Location")
                    .organizer("Updated Organizer")
                    .websiteUrl("https://updated.com")
                    .build());

            List<Object> domainEvents = event.getDomainEvents();
            assertThat(domainEvents)
                    .hasSize(1)
                    .first()
                    .isInstanceOf(EventUpdatedEvent.class);

            EventUpdatedEvent updatedEvent = (EventUpdatedEvent) domainEvents.get(0);
            assertThat(updatedEvent.eventId()).isEqualTo(event.getId());
            assertThat(updatedEvent.occurredAt()).isNotNull();
            assertThat(updatedEvent.origin()).isEqualTo(com.klabis.events.UpdateOrigin.MANUAL);
        }

        @Test
        @DisplayName("should accumulate multiple domain events")
        void shouldAccumulateMultipleDomainEvents() {
            Event event = Event.create(defaultCreateEvent());

            event.publish(); // Adds EventPublishedEvent

            List<Object> domainEvents = event.getDomainEvents();
            assertThat(domainEvents).hasSize(1);
            assertThat(domainEvents.get(0)).isInstanceOf(EventPublishedEvent.class);
        }
    }

    @Nested
    @DisplayName("createFromOris() factory method")
    class CreateFromOrisMethod {

        @Test
        @DisplayName("should create event in DRAFT status with correct field values")
        void shouldCreateEventFromOrisInDraftStatusWithCorrectFields() {
            String name = "Oris Sprint Race";
            LocalDate eventDate = LocalDate.of(2026, 8, 10);
            String location = "Brno City Center";
            String organizer = "OOB";
            WebsiteUrl websiteUrl = WebsiteUrl.of("https://oris.ceskyorientak.cz/Zavod?id=9876");

            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name(name)
                    .eventDate(eventDate)
                    .location(location)
                    .organizer(organizer)
                    .websiteUrl(websiteUrl)
                    .build());

            assertThat(event.getId()).isNotNull();
            assertThat(event.getName()).isEqualTo(name);
            assertThat(event.getEventDate()).isEqualTo(eventDate);
            assertThat(event.getLocation()).isEqualTo(location);
            assertThat(event.getOrganizer()).isEqualTo(organizer);
            assertThat(event.getWebsiteUrl()).isEqualTo(websiteUrl);
            assertThat(event.getStatus()).isEqualTo(EventStatus.DRAFT);
        }

        @Test
        @DisplayName("should not set coordinators (imported events have no coordinator)")
        void shouldNotSetEventCoordinatorId() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Coordinator-less Event")
                    .eventDate(LocalDate.of(2026, 10, 1))
                    .location("Some Place")
                    .organizer("TST")
                    .websiteUrl(WebsiteUrl.of("https://oris.ceskyorientak.cz/Zavod?id=5555"))
                    .build());

            assertThat(event.getCoordinators()).isEmpty();
        }

        @Test
        @DisplayName("should create event from ORIS when location is null")
        void shouldCreateEventFromOrisWhenLocationIsNull() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Event Without Location")
                    .eventDate(LocalDate.of(2026, 11, 1))
                    .location(null)
                    .organizer("OOB")
                    .websiteUrl(null)
                    .build());

            assertThat(event.getLocation()).isNull();
            assertThat(event.getStatus()).isEqualTo(EventStatus.DRAFT);
        }
    }

    @Nested
    @DisplayName("syncFromOris() domain method")
    class SyncFromOrisMethod {

        private Event.SyncFromOris defaultSyncCommand() {
            return EventSyncFromOrisBuilder.builder()
                    .name("Synced Name")
                    .eventDate(LocalDate.of(2026, 9, 1))
                    .location("Synced Location")
                    .organizer("SYN")
                    .websiteUrl(WebsiteUrl.of("https://oris.ceskyorientak.cz/Zavod?id=100"))
                    .registrationDeadlines(RegistrationDeadlines.none())
                    .categories(List.of(EventCategory.create("M21"), EventCategory.create("W35")))
                    .build();
        }

        @Test
        @DisplayName("should overwrite all event fields and publish EventUpdatedEvent for DRAFT event")
        void shouldOverwriteFieldsAndPublishEventForDraftEvent() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Old Name")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .location("Old Location")
                    .organizer("OLD")
                    .build());

            event.syncFromOris(defaultSyncCommand());

            assertThat(event.getName()).isEqualTo("Synced Name");
            assertThat(event.getEventDate()).isEqualTo(LocalDate.of(2026, 9, 1));
            assertThat(event.getLocation()).isEqualTo("Synced Location");
            assertThat(event.getOrganizer()).isEqualTo("SYN");
            assertThat(event.getWebsiteUrl()).isEqualTo(WebsiteUrl.of("https://oris.ceskyorientak.cz/Zavod?id=100"));
            assertThat(event.getCategories()).extracting(EventCategory::name).containsExactlyInAnyOrder("M21", "W35");
            assertThat(event.getDomainEvents()).hasSize(1);
            assertThat(event.getDomainEvents())
                    .anyMatch(e -> e instanceof com.klabis.events.EventUpdatedEvent);

            com.klabis.events.EventUpdatedEvent updatedEvent = event.getDomainEvents().stream()
                    .filter(com.klabis.events.EventUpdatedEvent.class::isInstance)
                    .map(com.klabis.events.EventUpdatedEvent.class::cast)
                    .findFirst()
                    .orElseThrow();
            assertThat(updatedEvent.origin()).isEqualTo(com.klabis.events.UpdateOrigin.SYNCHRONISATION);
        }

        @Test
        @DisplayName("should overwrite all event fields for ACTIVE event")
        void shouldOverwriteFieldsForActiveEvent() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Old Name")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .location("Old Location")
                    .organizer("OLD")
                    .build());
            event.publish();

            event.syncFromOris(defaultSyncCommand());

            assertThat(event.getName()).isEqualTo("Synced Name");
            assertThat(event.getStatus()).isEqualTo(EventStatus.ACTIVE);
        }

        @Test
        @DisplayName("overwrites fields for a FINISHED event without reopening it")
        void shouldOverwriteFieldsForFinishedEventWithoutReopeningIt() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Old Name")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .location("Old Location")
                    .organizer("OLD")
                    .build());
            event.publish();
            event.finish();

            event.syncFromOris(defaultSyncCommand());

            assertThat(event.getName()).isEqualTo("Synced Name");
            assertThat(event.getStatus()).isEqualTo(EventStatus.FINISHED);
        }

        @Test
        @DisplayName("overwrites fields for a CANCELLED event without reopening it")
        void shouldOverwriteFieldsForCancelledEventWithoutReopeningIt() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Old Name")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .location("Old Location")
                    .organizer("OLD")
                    .build());
            event.cancel();

            event.syncFromOris(defaultSyncCommand());

            assertThat(event.getName()).isEqualTo("Synced Name");
            assertThat(event.getStatus()).isEqualTo(EventStatus.CANCELLED);
        }

        @Test
        @DisplayName("should update registrationDeadlines from command")
        void shouldUpdateRegistrationDeadline() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Old Name")
                    .eventDate(LocalDate.of(2026, 9, 10))
                    .location("Location")
                    .organizer("OLD")
                    .build());

            LocalDate d1 = LocalDate.of(2026, 9, 5);
            Event.SyncFromOris commandWithDeadline = EventSyncFromOrisBuilder.builder()
                    .name("Updated")
                    .eventDate(LocalDate.of(2026, 9, 10))
                    .location("Location")
                    .organizer("SYN")
                    .registrationDeadlines(RegistrationDeadlines.single(d1))
                    .categories(List.of())
                    .build();

            event.syncFromOris(commandWithDeadline);

            assertThat(event.getRegistrationDeadlines().deadline1()).contains(d1);
        }
    }

    @Nested
    @DisplayName("editRegistration() – Skupina 1: SI karta")
    class EditRegistrationSiCard {

        private Event activeEventWithFutureDate() {
            return EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(10))
                    .buildPublished();
        }

        private Event activeEventWithRegisteredMember(MemberId memberId, SiCardNumber siCard) {
            Event event = activeEventWithFutureDate();
            event.clearDomainEvents();
            register(event, memberId, siCard, null);
            event.clearDomainEvents();
            return event;
        }

        @Test
        @DisplayName("should update SI card number, preserve id and registeredAt, replace registration in collection")
        void shouldUpdateSiCardPreservingIdAndRegisteredAt() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            SiCardNumber originalSiCard = SiCardNumber.of("123456");
            Event event = activeEventWithRegisteredMember(memberId, originalSiCard);

            UUID originalRegistrationId = event.findRegistration(memberId).get().id();
            var originalRegisteredAt = event.findRegistration(memberId).get().registeredAt();

            SiCardNumber newSiCard = SiCardNumber.of("654321");
            event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(newSiCard)
                    .build());

            assertThat(event.getRegistrations()).hasSize(1);
            var updated = event.findRegistration(memberId).orElseThrow();
            assertThat(updated.siCardNumber()).isEqualTo(newSiCard);
            assertThat(updated.id()).isEqualTo(originalRegistrationId);
            assertThat(updated.registeredAt()).isEqualTo(originalRegisteredAt);
        }

        @Test
        @DisplayName("should throw RegistrationNotFoundException when member is not registered")
        void shouldThrowWhenMemberNotRegistered() {
            Event event = activeEventWithFutureDate();
            MemberId unknownMember = new MemberId(UUID.randomUUID());

            assertThatThrownBy(() -> event.editRegistration(unknownMember, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("111111"))
                    .build()))
                    .isInstanceOf(RegistrationNotFoundException.class)
                    .hasMessageContaining("not registered");
        }

        @Test
        @DisplayName("should throw when event is not ACTIVE")
        void shouldThrowWhenEventNotActive() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            Event draftEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(10))
                    .build();

            assertThatThrownBy(() -> draftEvent.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("111111"))
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("ACTIVE");
        }

        @Test
        @DisplayName("should throw when registrationDeadline has passed")
        void shouldThrowWhenDeadlinePassed() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            SiCardNumber siCard = SiCardNumber.of("123456");
            Event event = EventTestDataBuilder.reconstructed(
                    EventId.generate(), "Test Event", LocalDate.now().plusDays(10),
                    "Location", "Organizer",
                    null, null, null,
                    RegistrationDeadlines.single(LocalDate.now().minusDays(1)),
                    EventStatus.ACTIVE, null,
                    List.of(),
                    null, null,
                    List.of(EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(memberId).siCardNumber(siCard).build())),
                    null
            );

            assertThatThrownBy(() -> event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("654321"))
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("deadline");
        }

        @Test
        @DisplayName("should throw when editing on event date")
        void shouldThrowWhenEditingOnEventDate() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            SiCardNumber siCard = SiCardNumber.of("123456");
            Event event = EventTestDataBuilder.reconstructed(
                    EventId.generate(), "Test Event", LocalDate.now(),
                    "Location", "Organizer",
                    null, null, null, null, EventStatus.ACTIVE, null,
                    List.of(),
                    null, null,
                    List.of(EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(memberId).siCardNumber(siCard).build())),
                    null
            );

            assertThatThrownBy(() -> event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("654321"))
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("on or after event date");
        }

        @Test
        @DisplayName("should throw when editing after event date")
        void shouldThrowWhenEditingAfterEventDate() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            SiCardNumber siCard = SiCardNumber.of("123456");
            Event event = EventTestDataBuilder.reconstructed(
                    EventId.generate(), "Test Event", LocalDate.now().minusDays(1),
                    "Location", "Organizer",
                    null, null, null, null, EventStatus.ACTIVE, null,
                    List.of(),
                    null, null,
                    List.of(EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(memberId).siCardNumber(siCard).build())),
                    null
            );

            assertThatThrownBy(() -> event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("654321"))
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("on or after event date");
        }

        @Test
        @DisplayName("should emit RegistrationEditedEvent for the edited member")
        void shouldEmitRegistrationEditedEvent() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            SiCardNumber originalSiCard = SiCardNumber.of("123456");
            Event event = activeEventWithRegisteredMember(memberId, originalSiCard);

            SiCardNumber newSiCard = SiCardNumber.of("654321");
            event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(newSiCard)
                    .build());

            var domainEvents = event.getDomainEvents();
            assertThat(domainEvents).hasSize(1);
            assertThat(domainEvents.get(0)).isInstanceOf(RegistrationEditedEvent.class);

            RegistrationEditedEvent emitted = (RegistrationEditedEvent) domainEvents.get(0);
            assertThat(emitted.eventId()).isEqualTo(event.getId());
            assertThat(emitted.memberId()).isEqualTo(memberId);
        }
    }

    @Nested
    @DisplayName("Ranking and baseEntryFee – createFromOris()")
    class CreateFromOrisRankingAndFee {

        private static final EventRanking RANKING = EventRanking.of(5, "ŽB", "Žebříček B");
        private static final Money FEE = Money.ofCzk(BigDecimal.valueOf(150));

        @Test
        @DisplayName("should store ranking and baseEntryFee when provided in CreateEventFromOris command")
        void shouldStoreRankingAndFeeFromOrisCreate() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Race")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .location("Forest")
                    .organizer("OOB")
                    .ranking(RANKING)
                    .baseEntryFee(FEE)
                    .build());

            assertThat(event.getRanking()).isEqualTo(RANKING);
            assertThat(event.getBaseEntryFee()).isEqualTo(FEE);
        }

        @Test
        @DisplayName("should store null ranking and null baseEntryFee when not provided in CreateEventFromOris command")
        void shouldStoreNullRankingAndFeeWhenAbsentInOrisCreate() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Race")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .location("Forest")
                    .organizer("OOB")
                    .build());

            assertThat(event.getRanking()).isNull();
            assertThat(event.getBaseEntryFee()).isNull();
        }
    }

    @Nested
    @DisplayName("Ranking and baseEntryFee – syncFromOris()")
    class SyncFromOrisRankingAndFee {

        private static final EventRanking RANKING = EventRanking.of(5, "ŽB", "Žebříček B");
        private static final Money FEE = Money.ofCzk(BigDecimal.valueOf(150));

        @Test
        @DisplayName("should overwrite existing ranking and baseEntryFee during sync")
        void shouldOverwriteRankingAndFeeOnSync() {
            EventRanking oldRanking = EventRanking.of(3, "ČP", "Český pohár");
            Money oldFee = Money.ofCzk(BigDecimal.valueOf(100));

            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Race")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .location("Forest")
                    .organizer("OOB")
                    .ranking(oldRanking)
                    .baseEntryFee(oldFee)
                    .build());

            event.syncFromOris(EventSyncFromOrisBuilder.builder()
                    .name("Synced Race")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .location("Forest")
                    .organizer("OOB")
                    .ranking(RANKING)
                    .baseEntryFee(FEE)
                    .categories(List.of())
                    .build());

            assertThat(event.getRanking()).isEqualTo(RANKING);
            assertThat(event.getBaseEntryFee()).isEqualTo(FEE);
        }

        @Test
        @DisplayName("should set ranking and baseEntryFee to null when absent in sync command")
        void shouldClearRankingAndFeeWhenAbsentInSync() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Race")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .location("Forest")
                    .organizer("OOB")
                    .ranking(RANKING)
                    .baseEntryFee(FEE)
                    .build());

            event.syncFromOris(EventSyncFromOrisBuilder.builder()
                    .name("Synced Race")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .location("Forest")
                    .organizer("OOB")
                    .ranking(null)
                    .baseEntryFee(null)
                    .categories(List.of())
                    .build());

            assertThat(event.getRanking()).isNull();
            assertThat(event.getBaseEntryFee()).isNull();
        }
    }

    @Nested
    @DisplayName("Ranking and baseEntryFee – update()")
    class UpdateRankingAndFee {

        private static final EventRanking RANKING = EventRanking.of(5, "ŽB", "Žebříček B");
        private static final Money FEE = Money.ofCzk(BigDecimal.valueOf(150));

        @Test
        @DisplayName("should set ranking and baseEntryFee when provided in UpdateEvent command")
        void shouldSetRankingAndFeeOnUpdate() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race")
                    .eventDate(DEFAULT_DATE)
                    .location("Forest")
                    .organizer("OOB")
                    .build());

            event.update(EventUpdateEventBuilder.builder()
                    .name("Race")
                    .eventDate(DEFAULT_DATE)
                    .location("Forest")
                    .organizer("OOB")
                    .ranking(RANKING)
                    .baseEntryFee(FEE)
                    .build());

            assertThat(event.getRanking()).isEqualTo(RANKING);
            assertThat(event.getBaseEntryFee()).isEqualTo(FEE);
        }

        @Test
        @DisplayName("should clear ranking and baseEntryFee when not provided in UpdateEvent command")
        void shouldClearRankingAndFeeWhenAbsentInUpdate() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Race")
                    .eventDate(DEFAULT_DATE)
                    .location("Forest")
                    .organizer("OOB")
                    .build());

            event.update(EventUpdateEventBuilder.builder()
                    .name("Race")
                    .eventDate(DEFAULT_DATE)
                    .location("Forest")
                    .organizer("OOB")
                    .ranking(null)
                    .baseEntryFee(null)
                    .build());

            assertThat(event.getRanking()).isNull();
            assertThat(event.getBaseEntryFee()).isNull();
        }
    }

    @Nested
    @DisplayName("editRegistration() – Skupina 2: kategorie")
    class EditRegistrationCategory {

        private static final EventCategory M21 = EventCategory.create("M21");
        private static final EventCategory W35 = EventCategory.create("W35");
        private static final List<EventCategory> CATEGORIES = List.of(M21, W35);

        private Event activeEventWithCategories() {
            return EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(10))
                    .withCategories(CATEGORIES)
                    .buildPublished();
        }

        private Event activeEventWithCategoryAndRegisteredMember(MemberId memberId, EventCategoryId categoryId) {
            Event event = activeEventWithCategories();
            event.clearDomainEvents();
            register(event, memberId, SiCardNumber.of("123456"), categoryId);
            event.clearDomainEvents();
            return event;
        }

        @Test
        @DisplayName("should update category for event with categories")
        void shouldUpdateCategoryForEventWithCategories() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            Event event = activeEventWithCategoryAndRegisteredMember(memberId, M21.id());

            event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456"))
                    .categoryId(W35.id())
                    .build());

            assertThat(event.findRegistration(memberId).get().categoryId()).isEqualTo(W35.id());
        }

        @Test
        @DisplayName("should throw when category is null for event with categories")
        void shouldThrowWhenCategoryNullForEventWithCategories() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            Event event = activeEventWithCategoryAndRegisteredMember(memberId, M21.id());

            assertThatThrownBy(() -> event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456"))
                    .categoryId(null)
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("Category is required");
        }

        @Test
        @DisplayName("should throw when category is not in the event's category list")
        void shouldThrowWhenCategoryNotInEventList() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            Event event = activeEventWithCategoryAndRegisteredMember(memberId, M21.id());

            assertThatThrownBy(() -> event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456"))
                    .categoryId(EventCategoryId.generate())
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("not available");
        }

        @Test
        @DisplayName("should ignore provided category for event without categories")
        void shouldIgnoreProvidedCategoryForEventWithoutCategories() {
            MemberId memberId = new MemberId(UUID.randomUUID());
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(10))
                    .buildPublished();
            event.clearDomainEvents();
            register(event, memberId, SiCardNumber.of("123456"), null);
            event.clearDomainEvents();

            event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("654321"))
                    .categoryId(EventCategoryId.generate())
                    .build());

            assertThat(event.findRegistration(memberId).get().categoryId()).isNull();
        }
    }

    @Nested
    @DisplayName("findCategory() — orphaned registration lookup")
    class FindCategoryLookup {

        @Test
        @DisplayName("should return the category when categoryId exists on the event")
        void shouldReturnCategoryWhenPresent() {
            EventCategory m21 = EventCategory.create("M21");
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(10))
                    .withCategories(List.of(m21))
                    .build();

            assertThat(event.findCategory(m21.id())).contains(m21);
        }

        @Test
        @DisplayName("should return empty when categoryId no longer exists on the event (orphaned)")
        void shouldReturnEmptyWhenCategoryRemoved() {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(10))
                    .withCategories(List.of(EventCategory.create("M21")))
                    .build();

            assertThat(event.findCategory(EventCategoryId.generate())).isEmpty();
        }

        @Test
        @DisplayName("should return empty when categoryId is null")
        void shouldReturnEmptyWhenCategoryIdIsNull() {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(10))
                    .build();

            assertThat(event.findCategory(null)).isEmpty();
        }
    }

    @Nested
    @DisplayName("Coordinators collection")
    class CoordinatorsCollection {

        @Test
        @DisplayName("should store coordinators in insertion order when creating event")
        void shouldStoreCoordinatorsInInsertionOrder() {
            MemberId first = new MemberId(UUID.randomUUID());
            MemberId second = new MemberId(UUID.randomUUID());
            MemberId third = new MemberId(UUID.randomUUID());
            LinkedHashSet<MemberId> coordinators = new LinkedHashSet<>(List.of(first, second, third));

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Coordinator Test Event")
                    .eventDate(DEFAULT_DATE)
                    .location("Location")
                    .organizer("OOB")
                    .coordinators(coordinators)
                    .build());

            assertThat(event.getCoordinators()).containsExactly(first, second, third);
        }

        @Test
        @DisplayName("should store empty coordinators when none provided on create")
        void shouldStoreEmptyCoordinatorsWhenNoneProvided() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("No Coordinator Event")
                    .eventDate(DEFAULT_DATE)
                    .location("Location")
                    .organizer("OOB")
                    .build());

            assertThat(event.getCoordinators()).isEmpty();
        }

        @Test
        @DisplayName("should deduplicate coordinator IDs — LinkedHashSet enforces uniqueness")
        void shouldDeduplicateCoordinatorsOnCreate() {
            MemberId coordinator = new MemberId(UUID.randomUUID());
            LinkedHashSet<MemberId> coords = new LinkedHashSet<>(List.of(coordinator, coordinator));

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Name")
                    .eventDate(DEFAULT_DATE)
                    .location("Location")
                    .organizer("OOB")
                    .coordinators(coords)
                    .build());

            assertThat(event.getCoordinators()).hasSize(1)
                    .containsExactly(coordinator);
        }

        @Test
        @DisplayName("should deduplicate coordinator IDs on update — LinkedHashSet enforces uniqueness")
        void shouldDeduplicateCoordinatorsOnUpdate() {
            MemberId coordinator = new MemberId(UUID.randomUUID());
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Name")
                    .eventDate(DEFAULT_DATE)
                    .location("Location")
                    .organizer("OOB")
                    .build());

            LinkedHashSet<MemberId> withDuplicate = new LinkedHashSet<>(List.of(coordinator, coordinator));

            event.update(EventUpdateEventBuilder.builder()
                    .name("Name")
                    .eventDate(DEFAULT_DATE)
                    .location("Location")
                    .organizer("OOB")
                    .coordinators(withDuplicate)
                    .build());

            assertThat(event.getCoordinators()).hasSize(1).containsExactly(coordinator);
        }

        @Test
        @DisplayName("isCoordinator() returns true for a member in the coordinators collection")
        void isCoordinatorReturnsTrueForMemberInCollection() {
            MemberId coordinator = new MemberId(UUID.randomUUID());
            MemberId other = new MemberId(UUID.randomUUID());
            LinkedHashSet<MemberId> coordinators = new LinkedHashSet<>(List.of(coordinator, other));

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event")
                    .eventDate(DEFAULT_DATE)
                    .location("Location")
                    .organizer("OOB")
                    .coordinators(coordinators)
                    .build());

            assertThat(event.isCoordinator(coordinator)).isTrue();
        }

        @Test
        @DisplayName("isCoordinator() returns false for a member not in the coordinators collection")
        void isCoordinatorReturnsFalseForMemberNotInCollection() {
            MemberId coordinator = new MemberId(UUID.randomUUID());
            MemberId nonCoordinator = new MemberId(UUID.randomUUID());

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event")
                    .eventDate(DEFAULT_DATE)
                    .location("Location")
                    .organizer("OOB")
                    .coordinators(new LinkedHashSet<>(List.of(coordinator)))
                    .build());

            assertThat(event.isCoordinator(nonCoordinator)).isFalse();
        }

        @Test
        @DisplayName("isCoordinator() returns false when coordinators collection is empty")
        void isCoordinatorReturnsFalseWhenCollectionEmpty() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event")
                    .eventDate(DEFAULT_DATE)
                    .location("Location")
                    .organizer("OOB")
                    .build());

            assertThat(event.isCoordinator(new MemberId(UUID.randomUUID()))).isFalse();
        }

        @Test
        @DisplayName("createFromOris() should initialize empty coordinators")
        void createFromOrisShouldInitializeEmptyCoordinators() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("ORIS Event")
                    .eventDate(DEFAULT_DATE)
                    .location("Location")
                    .organizer("OOB")
                    .build());

            assertThat(event.getCoordinators()).isEmpty();
        }

        @Test
        @DisplayName("syncFromOris() should not change coordinators")
        void syncFromOrisShouldNotChangeCoordinators() {
            MemberId coordinator = new MemberId(UUID.randomUUID());
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("ORIS Event")
                    .eventDate(DEFAULT_DATE)
                    .location("Location")
                    .organizer("OOB")
                    .build());

            event.update(EventUpdateEventBuilder.builder()
                    .name("ORIS Event")
                    .eventDate(DEFAULT_DATE)
                    .location("Location")
                    .organizer("OOB")
                    .coordinators(new LinkedHashSet<>(List.of(coordinator)))
                    .build());
            event.clearDomainEvents();

            event.syncFromOris(EventSyncFromOrisBuilder.builder()
                    .name("Synced Name")
                    .eventDate(DEFAULT_DATE)
                    .location("Location")
                    .organizer("SYN")
                    .categories(List.of())
                    .build());

            assertThat(event.getCoordinators()).containsExactly(coordinator);
        }

        @Test
        @DisplayName("update() should replace coordinators with the new collection in insertion order")
        void updateShouldReplaceCoordinators() {
            MemberId first = new MemberId(UUID.randomUUID());
            MemberId second = new MemberId(UUID.randomUUID());

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event")
                    .eventDate(DEFAULT_DATE)
                    .location("Location")
                    .organizer("OOB")
                    .coordinators(new LinkedHashSet<>(List.of(first)))
                    .build());

            event.update(EventUpdateEventBuilder.builder()
                    .name("Event")
                    .eventDate(DEFAULT_DATE)
                    .location("Location")
                    .organizer("OOB")
                    .coordinators(new LinkedHashSet<>(List.of(second, first)))
                    .build());

            assertThat(event.getCoordinators()).containsExactly(second, first);
        }
    }

    @Nested
    @DisplayName("syncFromOris() category merge by orisId")
    class SyncFromOrisCategoryMerge {

        @Test
        @DisplayName("renames a category matched by orisId and keeps its id and registrations")
        void renamesCategoryMatchedByOrisIdAndKeepsRegistrations() {
            EventCategory m21 = new EventCategory(EventCategoryId.generate(), "42", "M21", null);
            // registerMember() below refuses to register on or after the event date, so this date
            // has to stay in the future as the suite ages — DEFAULT_DATE is relative for the same
            // reason.
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Race")
                    .eventDate(DEFAULT_DATE)
                    .location("Forest")
                    .organizer("OOB")
                    .categories(List.of(m21))
                    .build());
            event.publish();
            MemberId memberId = new MemberId(UUID.randomUUID());
            register(event, memberId, SiCardNumber.of("12345"), m21.id());

            EventCategory renamed = new EventCategory(EventCategoryId.generate(), "42", "M21 Elite", null);
            event.syncFromOris(EventSyncFromOrisBuilder.builder()
                    .name("Race")
                    .eventDate(DEFAULT_DATE)
                    .location("Forest")
                    .organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.none())
                    .categories(List.of(renamed))
                    .build());

            assertThat(event.getCategories()).hasSize(1);
            EventCategory updated = event.getCategories().get(0);
            assertThat(updated.id()).isEqualTo(m21.id());
            assertThat(updated.name()).isEqualTo("M21 Elite");
            assertThat(event.getRegistrations()).extracting(EventRegistration::categoryId)
                    .containsExactly(m21.id());
        }

        @Test
        @DisplayName("keeps a manually added category (orisId = null) that is absent from ORIS data")
        void keepsManuallyAddedCategoryWithNullOrisId() {
            EventCategory orisCategory = new EventCategory(EventCategoryId.generate(), "42", "M21", null);
            EventCategory manualCategory = EventCategory.create("Volunteers");
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Race")
                    .eventDate(LocalDate.of(2026, 9, 10))
                    .location("Forest")
                    .organizer("OOB")
                    .categories(List.of(orisCategory, manualCategory))
                    .build());
            event.publish();

            event.syncFromOris(EventSyncFromOrisBuilder.builder()
                    .name("Race")
                    .eventDate(LocalDate.of(2026, 9, 10))
                    .location("Forest")
                    .organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.none())
                    .categories(List.of(orisCategory))
                    .build());

            assertThat(event.getCategories()).extracting(EventCategory::name)
                    .containsExactlyInAnyOrder("M21", "Volunteers");
        }

        @Test
        @DisplayName("removes a category with orisId missing from incoming data and preserves registrations without category")
        void removesCategoryMissingFromIncomingDataAndPreservesRegistrations() {
            EventCategory m21 = new EventCategory(EventCategoryId.generate(), "42", "M21", null);
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Race")
                    .eventDate(DEFAULT_DATE)
                    .location("Forest")
                    .organizer("OOB")
                    .categories(List.of(m21))
                    .build());
            event.publish();
            MemberId memberId = new MemberId(UUID.randomUUID());
            register(event, memberId, SiCardNumber.of("12345"), m21.id());

            event.syncFromOris(EventSyncFromOrisBuilder.builder()
                    .name("Race")
                    .eventDate(DEFAULT_DATE)
                    .location("Forest")
                    .organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.none())
                    .categories(List.of())
                    .build());

            assertThat(event.getCategories()).isEmpty();
            assertThat(event.getRegistrations()).hasSize(1);
            EventRegistration registration = event.getRegistrations().get(0);
            assertThat(event.findCategory(registration.categoryId())).isEmpty();
        }

        @Test
        @DisplayName("adds a new category with no orisId match among existing categories")
        void addsNewCategoryWithNoMatch() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Race")
                    .eventDate(LocalDate.of(2026, 9, 10))
                    .location("Forest")
                    .organizer("OOB")
                    .categories(List.of())
                    .build());
            event.publish();

            EventCategory brandNew = new EventCategory(EventCategoryId.generate(), "77", "W21", null);
            event.syncFromOris(EventSyncFromOrisBuilder.builder()
                    .name("Race")
                    .eventDate(LocalDate.of(2026, 9, 10))
                    .location("Forest")
                    .organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.none())
                    .categories(List.of(brandNew))
                    .build());

            assertThat(event.getCategories()).extracting(EventCategory::name).containsExactly("W21");
        }
    }

    @Nested
    @DisplayName("category uniqueness validation")
    class CategoryUniquenessValidation {

        @Test
        @DisplayName("create() should reject two categories with the same name")
        void createShouldRejectDuplicateCategoryName() {
            EventCategory first = EventCategory.create("M21");
            EventCategory duplicate = new EventCategory(EventCategoryId.generate(), null, "M21", null);

            assertThatThrownBy(() -> Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(DEFAULT_DATE).location("Forest").organizer("Club")
                    .categories(List.of(first, duplicate))
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("name");
        }

        @Test
        @DisplayName("create() should reject two categories with the same orisId")
        void createShouldRejectDuplicateOrisId() {
            EventCategory first = new EventCategory(EventCategoryId.generate(), "42", "M21", null);
            EventCategory duplicate = new EventCategory(EventCategoryId.generate(), "42", "W21", null);

            assertThatThrownBy(() -> Event.create(EventCreateEventBuilder.builder()
                    .name("Race").eventDate(DEFAULT_DATE).location("Forest").organizer("Club")
                    .categories(List.of(first, duplicate))
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("orisId");
        }

        @Test
        @DisplayName("update() should reject two categories with the same name")
        void updateShouldRejectDuplicateCategoryName() {
            Event event = Event.create(defaultCreateEvent());
            EventCategoryUpdate first = new EventCategoryUpdate(null, "M21", null);
            EventCategoryUpdate duplicate = new EventCategoryUpdate(null, "M21", null);

            assertThatThrownBy(() -> event.update(EventUpdateEventBuilder.builder()
                    .name("Race").eventDate(DEFAULT_DATE).location("Forest").organizer("Club")
                    .categoryChanges(List.of(first, duplicate))
                    .build()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("name");
        }

        @Test
        @DisplayName("update() should allow categories with no orisId set (multiple nulls)")
        void updateShouldAllowMultipleNullOrisIds() {
            Event event = Event.create(defaultCreateEvent());
            EventCategoryUpdate first = new EventCategoryUpdate(null, "M21", null);
            EventCategoryUpdate second = new EventCategoryUpdate(null, "W21", null);

            event.update(EventUpdateEventBuilder.builder()
                    .name("Race").eventDate(DEFAULT_DATE).location("Forest").organizer("Club")
                    .categoryChanges(List.of(first, second))
                    .build());

            assertThat(event.getCategories()).extracting(EventCategory::name).containsExactly("M21", "W21");
        }
    }

    @Nested
    @DisplayName("Registration domain events carry the update origin")
    class RegistrationEventOrigin {

        @Test
        @DisplayName("should mark register, edit and unregister as MANUAL")
        void shouldMarkManualOperationsAsManual() {
            Event event = EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(10)).buildPublished();
            event.clearDomainEvents();
            MemberId memberId = new MemberId(UUID.randomUUID());

            register(event, memberId, SiCardNumber.of("123456"), null);
            event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("654321")).build());
            event.unregisterMember(new Event.UnregisterMember(memberId));

            assertThat(event.getDomainEvents()).hasSize(3);
            assertThat(((MemberRegisteredForEventEvent) event.getDomainEvents().get(0)).origin())
                    .isEqualTo(UpdateOrigin.MANUAL);
            assertThat(((RegistrationEditedEvent) event.getDomainEvents().get(1)).origin())
                    .isEqualTo(UpdateOrigin.MANUAL);
            assertThat(((MemberUnregisteredFromEventEvent) event.getDomainEvents().get(2)).origin())
                    .isEqualTo(UpdateOrigin.MANUAL);
        }
    }

    @Nested
    @DisplayName("syncRegistrationFromOris()")
    class SyncRegistrationFromOrisMethod {

        private final MemberId memberId = new MemberId(UUID.randomUUID());
        private final Instant orisTime = Instant.parse("2026-03-01T10:15:30Z");

        private Event.SyncRegistrationFromOris orisEntry(String categoryOrisId) {
            return EventSyncRegistrationFromOrisBuilder.builder()
                    .categoryOrisId(categoryOrisId)
                    .siCardNumber(SiCardNumber.of("123456"))
                    .wantsToRentSi(true)
                    .orisNote(RegistrationNote.ofNullable("from ORIS"))
                    .registeredAt(orisTime)
                    .build();
        }

        private Event eventWithOrisCategories() {
            return EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withCategories(List.of(EventCategory.createFromOris("101", "M21"),
                            EventCategory.createFromOris("102", "W21")))
                    .buildPublished();
        }

        @Test
        @DisplayName("should create the registration from ORIS values with the ORIS registration time")
        void shouldCreateRegistrationFromOrisValues() {
            Event event = eventWithOrisCategories();
            event.clearDomainEvents();

            event.syncRegistrationFromOris(memberId, orisEntry("102"));

            EventRegistration registration = event.findRegistration(memberId).orElseThrow();
            assertThat(registration.categoryId()).isEqualTo(event.getCategories().get(1).id());
            assertThat(registration.siCardNumber()).isEqualTo(SiCardNumber.of("123456"));
            assertThat(registration.wantsToRentSi()).isTrue();
            assertThat(RegistrationNote.textOrNull(registration.orisNote())).isEqualTo("from ORIS");
            assertThat(registration.registeredAt()).isEqualTo(orisTime);
            assertThat(registration.internalNote()).isNull();
            assertThat(registration.wantsSharedTransport()).isFalse();
        }

        @Test
        @DisplayName("should publish MemberRegisteredForEventEvent with SYNCHRONISATION origin")
        void shouldPublishEventWithSynchronisationOrigin() {
            Event event = eventWithOrisCategories();
            event.clearDomainEvents();

            event.syncRegistrationFromOris(memberId, orisEntry("101"));

            assertThat(event.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    MemberRegisteredForEventEvent.class, emitted -> {
                        assertThat(emitted.memberId()).isEqualTo(memberId);
                        assertThat(emitted.origin()).isEqualTo(UpdateOrigin.SYNCHRONISATION);
                    });
        }

        @Test
        @DisplayName("should ignore the registration deadline and event date")
        void shouldIgnoreRegistrationWindow() {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(2))
                    .withRegistrationDeadline(LocalDate.now().minusDays(1))
                    .withCategories(List.of(EventCategory.createFromOris("101", "M21")))
                    .buildPublished();

            event.syncRegistrationFromOris(memberId, orisEntry("101"));

            assertThat(event.findRegistration(memberId)).isPresent();
        }

        @Test
        @DisplayName("should ignore the SI policy")
        void shouldIgnoreSiPolicy() {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withSiPolicy(new SiPolicy(SiUsage.REQUIRED, false))
                    .withCategories(List.of(EventCategory.createFromOris("101", "M21")))
                    .buildPublished();

            event.syncRegistrationFromOris(memberId, EventSyncRegistrationFromOrisBuilder.builder()
                    .categoryOrisId("101").wantsToRentSi(true).registeredAt(orisTime).build());

            EventRegistration registration = event.findRegistration(memberId).orElseThrow();
            assertThat(registration.siCardNumber()).isNull();
            assertThat(registration.wantsToRentSi()).isTrue();
        }

        @Test
        @DisplayName("should register a member who is blocked from registering in Klabis (the block is not a domain concern)")
        void shouldRegisterSanctionedMember() {
            Event event = eventWithOrisCategories();

            event.syncRegistrationFromOris(memberId, orisEntry("101"));

            assertThat(event.getRegistrations()).hasSize(1);
        }

        @Test
        @DisplayName("should fall back to now when ORIS gave no creation time")
        void shouldFallBackToNowWithoutOrisTime() {
            Event event = eventWithOrisCategories();

            event.syncRegistrationFromOris(memberId, EventSyncRegistrationFromOrisBuilder.builder()
                    .categoryOrisId("101").build());

            assertThat(event.findRegistration(memberId).orElseThrow().registeredAt()).isNotNull();
        }

        @Test
        @DisplayName("should take ORIS values over an existing registration and keep Klabis time, internal note and shared choices")
        void shouldAdoptExistingRegistration() {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withSharedTransportEnabled(true)
                    .withCategories(List.of(EventCategory.createFromOris("101", "M21"),
                            EventCategory.createFromOris("102", "W21")))
                    .buildPublished();
            event.registerMember(memberId, EventRegisterCommandBuilder.builder()
                    .siCardNumber("654321")
                    .categoryId(event.getCategories().get(0).id())
                    .transport(new com.klabis.events.domain.TransportChoice.WantsTransport())
                    .internalNote(RegistrationNote.ofNullable("internal"))
                    .orisNote(RegistrationNote.ofNullable("klabis note"))
                    .build());
            EventRegistration before = event.findRegistration(memberId).orElseThrow();
            event.clearDomainEvents();

            event.syncRegistrationFromOris(memberId, orisEntry("102"));

            assertThat(event.getRegistrations()).hasSize(1);
            EventRegistration after = event.findRegistration(memberId).orElseThrow();
            assertThat(after.id()).isEqualTo(before.id());
            assertThat(after.registeredAt()).isEqualTo(before.registeredAt());
            assertThat(after.categoryId()).isEqualTo(event.getCategories().get(1).id());
            assertThat(after.siCardNumber()).isEqualTo(SiCardNumber.of("123456"));
            assertThat(after.wantsToRentSi()).isTrue();
            assertThat(RegistrationNote.textOrNull(after.orisNote())).isEqualTo("from ORIS");
            assertThat(RegistrationNote.textOrNull(after.internalNote())).isEqualTo("internal");
            assertThat(after.wantsSharedTransport()).isTrue();
            assertThat(event.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    RegistrationEditedEvent.class,
                    emitted -> assertThat(emitted.origin()).isEqualTo(UpdateOrigin.SYNCHRONISATION));
        }

        @Test
        @DisplayName("should keep the excuse and presence when ORIS values are taken over or the entry goes missing")
        void shouldKeepExcuseAndPresenceOnOrisUpdate() {
            Event event = eventWithOrisCategories();
            event.registerMember(memberId, EventRegisterCommandBuilder.builder().siCardNumber("654321")
                    .categoryId(event.getCategories().get(0).id()).build());
            event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), event.getEventDate());
            Excuse excuse = event.findRegistration(memberId).orElseThrow().excuse();

            event.syncRegistrationFromOris(memberId, orisEntry("102"));
            assertThat(event.findRegistration(memberId).orElseThrow().excuse()).isEqualTo(excuse);

            event.markRegistrationMissingInOris(memberId);
            assertThat(event.findRegistration(memberId).orElseThrow().excuse()).isEqualTo(excuse);

            event.syncRegistrationFromOris(memberId, orisEntry("101"));
            EventRegistration after = event.findRegistration(memberId).orElseThrow();
            assertThat(after.excuse()).isEqualTo(excuse);
            assertThat(after.missingInOris()).isFalse();
        }

        @Test
        @DisplayName("should keep the presence mark when ORIS values are taken over or the entry goes missing")
        void shouldKeepPresenceOnOrisUpdate() {
            EventRegistration present = EventRegistration.reconstruct(UUID.randomUUID(), Instant.now(),
                    EventRegistrationCreateEventRegistrationBuilder.builder().memberId(memberId).build(), false, null,
                    true);
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withCategories(List.of(EventCategory.createFromOris("101", "M21")))
                    .addRegistration(present)
                    .buildPublished();

            event.syncRegistrationFromOris(memberId, orisEntry("101"));
            assertThat(event.findRegistration(memberId).orElseThrow().present()).isTrue();

            event.markRegistrationMissingInOris(memberId);
            assertThat(event.findRegistration(memberId).orElseThrow().present()).isTrue();
        }

        @Test
        @DisplayName("should throw a retryable exception when the category is not synchronised yet")
        void shouldThrowRetryableWhenCategoryUnknown() {
            Event event = eventWithOrisCategories();

            assertThatThrownBy(() -> event.syncRegistrationFromOris(memberId, orisEntry("999")))
                    .isInstanceOf(OrisCategoryNotYetSynchronisedException.class)
                    .isInstanceOf(com.klabis.sync.domain.RetryableSyncFailureException.class);
            assertThat(event.getRegistrations()).isEmpty();
        }

        @Test
        @DisplayName("should leave the category empty when neither the event nor the entry has one")
        void shouldLeaveCategoryEmptyWhenNeitherHasOne() {
            Event event = EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(30)).buildPublished();

            event.syncRegistrationFromOris(memberId, orisEntry(null));

            assertThat(event.findRegistration(memberId).orElseThrow().categoryId()).isNull();
        }

        @Test
        @DisplayName("should mark an existing registration missing in ORIS when the entry is absent, keeping it and its values")
        void shouldMarkRegistrationMissingWhenAbsent() {
            Event event = eventWithOrisCategories();
            event.syncRegistrationFromOris(memberId, orisEntry("102"));
            event.clearDomainEvents();

            event.markRegistrationMissingInOris(memberId);

            EventRegistration registration = event.findRegistration(memberId).orElseThrow();
            assertThat(registration.missingInOris()).isTrue();
            assertThat(registration.siCardNumber()).isEqualTo(SiCardNumber.of("123456"));
            assertThat(registration.categoryId()).isEqualTo(event.getCategories().get(1).id());
            assertThat(event.getRegistrations()).hasSize(1);
        }

        @Test
        @DisplayName("should do nothing when the entry is absent and there is no registration")
        void shouldDoNothingWhenAbsentAndNoRegistration() {
            Event event = eventWithOrisCategories();
            event.clearDomainEvents();

            event.markRegistrationMissingInOris(memberId);

            assertThat(event.getRegistrations()).isEmpty();
            assertThat(event.getDomainEvents()).isEmpty();
        }

        @Test
        @DisplayName("should clear the mark and take the ORIS values when the entry returns")
        void shouldClearMarkWhenEntryReturns() {
            Event event = eventWithOrisCategories();
            event.syncRegistrationFromOris(memberId, orisEntry("101"));
            event.markRegistrationMissingInOris(memberId);

            event.syncRegistrationFromOris(memberId, orisEntry("102"));

            EventRegistration registration = event.findRegistration(memberId).orElseThrow();
            assertThat(registration.missingInOris()).isFalse();
            assertThat(registration.categoryId()).isEqualTo(event.getCategories().get(1).id());
        }

        @Test
        @DisplayName("should keep the mark when the registration is edited in Klabis")
        void shouldKeepMarkOnManualEdit() {
            Event event = eventWithOrisCategories();
            event.syncRegistrationFromOris(memberId, orisEntry("101"));
            event.markRegistrationMissingInOris(memberId);

            event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("654321"))
                    .categoryId(event.getCategories().get(0).id())
                    .build());

            assertThat(event.findRegistration(memberId).orElseThrow().missingInOris()).isTrue();
        }

        @Test
        @DisplayName("should throw retryable when the entry has a class but the event has no categories yet")
        void shouldThrowRetryableWhenEventHasNoCategoriesYet() {
            Event event = EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(30)).buildPublished();

            assertThatThrownBy(() -> event.syncRegistrationFromOris(memberId, orisEntry("101")))
                    .isInstanceOf(OrisCategoryNotYetSynchronisedException.class);
        }
    }

    @Nested
    @DisplayName("update() category change resolution")
    class UpdateCategoryResolution {

        private Event eventWith(EventCategory... categories) {
            return EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withCategories(List.of(categories))
                    .build();
        }

        private Event.UpdateEvent updateWith(Event event, EventCategoryUpdate... changes) {
            return EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .categoryChanges(List.of(changes))
                    .build();
        }

        @Test
        @DisplayName("a change naming an existing category keeps its id and orisId and adopts the new name and fee")
        void keepsIdAndOrisIdOfExistingCategory() {
            EventCategory m21 = new EventCategory(EventCategoryId.generate(), "42", "M21", null);
            Event event = eventWith(m21);
            Money fee = Money.ofCzk(BigDecimal.valueOf(200));

            event.update(updateWith(event, new EventCategoryUpdate(m21.id(), "M21 Elite", fee)));

            assertThat(event.getCategories()).hasSize(1);
            EventCategory updated = event.getCategories().get(0);
            assertThat(updated.id()).isEqualTo(m21.id());
            assertThat(updated.orisId()).isEqualTo("42");
            assertThat(updated.name()).isEqualTo("M21 Elite");
            assertThat(updated.fee()).contains(fee);
        }

        @Test
        @DisplayName("a change naming a category that does not belong to the event is rejected")
        void rejectsUnknownCategoryId() {
            Event event = eventWith(EventCategory.create("M21"));
            EventCategoryId foreignId = EventCategoryId.generate();

            assertThatThrownBy(() -> event.update(updateWith(event,
                    new EventCategoryUpdate(foreignId, "M21", null))))
                    .isInstanceOf(UnknownEventCategoryException.class)
                    .hasMessageContaining(foreignId.toString());
        }

        @Test
        @DisplayName("a change without an id becomes a new category with a generated id")
        void generatesIdForChangeWithoutId() {
            Event event = eventWith();

            event.update(updateWith(event, new EventCategoryUpdate(null, "W21", null)));

            assertThat(event.getCategories()).hasSize(1);
            EventCategory created = event.getCategories().get(0);
            assertThat(created.id()).isNotNull();
            assertThat(created.orisId()).isNull();
            assertThat(created.name()).isEqualTo("W21");
        }

        @Test
        @DisplayName("a current category no change names is dropped")
        void dropsCurrentCategoryAbsentFromChanges() {
            EventCategory m21 = EventCategory.create("M21");
            EventCategory w35 = EventCategory.create("W35");
            Event event = eventWith(m21, w35);

            event.update(updateWith(event, new EventCategoryUpdate(m21.id(), "M21", null)));

            assertThat(event.getCategories()).extracting(EventCategory::id).containsExactly(m21.id());
        }

        @Test
        @DisplayName("duplicate names are still rejected after resolution")
        void rejectsDuplicateNamesAfterResolution() {
            EventCategory m21 = EventCategory.create("M21");
            Event event = eventWith(m21);

            assertThatThrownBy(() -> event.update(updateWith(event,
                    new EventCategoryUpdate(m21.id(), "W21", null),
                    new EventCategoryUpdate(null, "W21", null))))
                    .isInstanceOf(DuplicateCategoryNameException.class);
        }

        @Test
        @DisplayName("empty changes clear all categories")
        void emptyChangesClearCategories() {
            Event event = eventWith(EventCategory.create("M21"));

            event.update(updateWith(event));

            assertThat(event.getCategories()).isEmpty();
        }

        @Test
        @DisplayName("an unknown category id is reported ahead of the not-updatable status error")
        void reportsUnknownCategoryBeforeStatusError() {
            EventCategory m21 = EventCategory.create("M21");
            Event event = eventWith(m21);
            event.publish();
            event.finish();
            EventCategoryId foreignId = EventCategoryId.generate();

            assertThatThrownBy(() -> event.update(updateWith(event,
                    new EventCategoryUpdate(foreignId, "M21", null))))
                    .isInstanceOf(UnknownEventCategoryException.class)
                    .hasMessageContaining(foreignId.toString());
        }
    }

    @Nested
    @DisplayName("Allowed registration window")
    class AllowedRegistrationWindowRules {

        private final MemberId registered = new MemberId(UUID.randomUUID());
        private final MemberId newcomer = new MemberId(UUID.randomUUID());

        private Event eventWithRegisteredMember(LocalDate eventDate, RegistrationDeadlines deadlines, EventStatus status) {
            return EventTestDataBuilder.reconstructed(
                    EventId.generate(), "Test Event", eventDate,
                    "Location", "Organizer",
                    null, null, null,
                    deadlines,
                    status, status == EventStatus.CANCELLED ? "rain" : null,
                    List.of(),
                    null, null,
                    List.of(EventRegistration.create(EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(registered).siCardNumber(SiCardNumber.of("123456")).build())),
                    null
            );
        }

        enum Action {REGISTER, EDIT, UNREGISTER}

        enum Situation {
            AFTER_DEADLINE, ON_EVENT_DATE, CANCELLED, DRAFT
        }

        private Event eventIn(Situation situation) {
            return switch (situation) {
                case AFTER_DEADLINE -> eventWithRegisteredMember(LocalDate.now().plusDays(10),
                        RegistrationDeadlines.single(LocalDate.now().minusDays(1)), EventStatus.ACTIVE);
                case ON_EVENT_DATE -> eventWithRegisteredMember(LocalDate.now(),
                        RegistrationDeadlines.single(LocalDate.now().minusDays(1)), EventStatus.ACTIVE);
                case CANCELLED -> eventWithRegisteredMember(LocalDate.now().plusDays(10),
                        RegistrationDeadlines.none(), EventStatus.CANCELLED);
                case DRAFT -> eventWithRegisteredMember(LocalDate.now().plusDays(10),
                        RegistrationDeadlines.none(), EventStatus.DRAFT);
            };
        }

        private void perform(Action action, Event event, AllowedRegistrationWindow window) {
            switch (action) {
                case REGISTER -> event.registerMember(newcomer, register(), window);
                case EDIT -> event.editRegistration(registered, edit(), window);
                case UNREGISTER -> event.unregisterMember(new Event.UnregisterMember(registered), window);
            }
        }

        private void assertApplied(Action action, Event event) {
            switch (action) {
                case REGISTER -> assertThat(event.findRegistration(newcomer)).isPresent();
                case EDIT -> assertThat(event.findRegistration(registered).orElseThrow().siCardNumber())
                        .isEqualTo(SiCardNumber.of("654321"));
                case UNREGISTER -> assertThat(event.findRegistration(registered)).isEmpty();
            }
        }

        private Event.EditRegistrationCommand edit() {
            return EventEditRegistrationCommandBuilder.builder().siCardNumber(SiCardNumber.of("654321")).build();
        }

        private Event.RegisterCommand register() {
            return EventRegisterCommandBuilder.builder().siCardNumber("123456").build();
        }

        @ParameterizedTest(name = "UNTIL_EVENT_DATE accepts {0} after the deadline")
        @EnumSource(Action.class)
        void untilEventDateAcceptsAfterDeadline(Action action) {
            Event event = eventIn(Situation.AFTER_DEADLINE);

            perform(action, event, AllowedRegistrationWindow.UNTIL_EVENT_DATE);

            assertApplied(action, event);
        }

        static Stream<Arguments> refusedChanges() {
            List<Arguments> cases = new ArrayList<>();
            for (Action action : Action.values()) {
                cases.add(Arguments.of(AllowedRegistrationWindow.UNTIL_EVENT_DATE, action, Situation.ON_EVENT_DATE, "on or after event date"));
                cases.add(Arguments.of(AllowedRegistrationWindow.UNTIL_EVENT_DATE, action, Situation.CANCELLED, "ACTIVE"));
                cases.add(Arguments.of(AllowedRegistrationWindow.UNTIL_EVENT_DATE, action, Situation.DRAFT, "ACTIVE"));
                cases.add(Arguments.of(AllowedRegistrationWindow.REGULAR, action, Situation.AFTER_DEADLINE, "deadline"));
            }
            return cases.stream();
        }

        @ParameterizedTest(name = "{0} refuses {1} when the event is {2}")
        @MethodSource("refusedChanges")
        void refusesChange(AllowedRegistrationWindow window, Action action, Situation situation, String reason) {
            Event event = eventIn(situation);

            assertThatThrownBy(() -> perform(action, event, window))
                    .isInstanceOf(RegistrationNotOpenException.class)
                    .hasMessageContaining(reason);
        }

        @Test
        @DisplayName("REGULAR still accepts changes before the deadline")
        void regularAcceptsBeforeDeadline() {
            Event event = eventWithRegisteredMember(LocalDate.now().plusDays(10),
                    RegistrationDeadlines.single(LocalDate.now().plusDays(1)), EventStatus.ACTIVE);

            event.registerMember(newcomer, register(), AllowedRegistrationWindow.REGULAR);

            assertThat(event.findRegistration(newcomer)).isPresent();
        }
    }

    @Nested
    @DisplayName("Acting user on registration events")
    class ActingUserOnRegistrationEvents {

        private final MemberId member = new MemberId(UUID.randomUUID());
        private final UserId actor = UserId.newId();

        private Event activeEvent() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Oblastní žebříček").eventDate(LocalDate.now().plusDays(30))
                    .location("Les").organizer("OOB").build());
            event.publish();
            event.clearDomainEvents();
            return event;
        }

        private Event.RegisterCommand registerCommand() {
            return EventRegisterCommandBuilder.builder().siCardNumber("123456").build();
        }

        @Test
        @DisplayName("manual registration carries the acting user")
        void registrationCarriesActor() {
            Event event = activeEvent();

            event.registerMember(member, registerCommand(), AllowedRegistrationWindow.REGULAR, actor);

            assertThat(event.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    MemberRegisteredForEventEvent.class, e -> {
                        assertThat(e.actor()).isEqualTo(actor);
                        assertThat(e.origin()).isEqualTo(UpdateOrigin.MANUAL);
                    });
        }

        @Test
        @DisplayName("manual unregistration carries the acting user and the reason")
        void unregistrationCarriesActorAndReason() {
            Event event = activeEvent();
            event.registerMember(member, registerCommand());
            event.clearDomainEvents();

            event.unregisterMember(new Event.UnregisterMember(member, actor, "Akce je plná"),
                    AllowedRegistrationWindow.REGULAR);

            assertThat(event.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    MemberUnregisteredFromEventEvent.class, e -> {
                        assertThat(e.actor()).isEqualTo(actor);
                        assertThat(e.reason()).isEqualTo("Akce je plná");
                    });
        }

        @Test
        @DisplayName("unregistration without an acting user (system) carries neither actor nor reason")
        void systemUnregistrationCarriesNoActor() {
            Event event = activeEvent();
            event.registerMember(member, registerCommand());
            event.clearDomainEvents();

            event.unregisterMember(new Event.UnregisterMember(member));

            assertThat(event.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    MemberUnregisteredFromEventEvent.class, e -> {
                        assertThat(e.actor()).isNull();
                        assertThat(e.reason()).isNull();
                    });
        }

        @Test
        @DisplayName("synchronisation from ORIS carries no acting user")
        void synchronisationCarriesNoActor() {
            Event event = activeEvent();

            event.syncRegistrationFromOris(member, EventSyncRegistrationFromOrisBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456"))
                    .registeredAt(Instant.parse("2026-03-01T10:15:30Z"))
                    .build());

            assertThat(event.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    MemberRegisteredForEventEvent.class, e -> {
                        assertThat(e.actor()).isNull();
                        assertThat(e.origin()).isEqualTo(UpdateOrigin.SYNCHRONISATION);
                    });
        }
    }
}
