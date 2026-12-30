package com.klabis.events.application;

import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.SecurityContextAuthorizationEvaluator;
import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TaggableRef;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.users.Authority;
import com.klabis.events.EventId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.domain.*;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for EventManagementPort.
 * <p>
 * Tests event management business logic including creation, updates,
 * status transitions, and querying with proper validation.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("EventManagementPort Unit Tests")
class EventManagementServiceTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private Members members;

    @Mock
    private TaggingPort taggingPort;

    @Mock
    private AuthorizationEvaluator authorizationEvaluator;

    private EventManagementPort service;

    @BeforeEach
    void setUp() {
        service = serviceDecidingOver(authorizationEvaluator);
    }

    private EventManagementPort serviceDecidingOver(AuthorizationEvaluator evaluator) {
        return new EventManagementService(eventRepository, members, taggingPort, evaluator, ApplicationClock.asClock(),
                new EventActingCapacity(evaluator));
    }

    @Nested
    @DisplayName("getEventDetail() method")
    class GetEventDetailMethod {

        @BeforeEach
        void decideOverTheSecurityContext() {
            service = serviceDecidingOver(SecurityContextAuthorizationEvaluator.create());
        }

        @AfterEach
        void clearSecurityContext() {
            SecurityContextHolder.clearContext();
        }

        private Event publishedEvent(boolean transport, boolean accommodation, int transportTakers, int accommodationTakers) {
            List<EventRegistration> registrations = new java.util.ArrayList<>();
            for (int i = 0; i < transportTakers; i++) {
                registrations.add(com.klabis.events.EventTestDataBuilder.aRegistrationWithSharedServices(
                        new MemberId(UUID.randomUUID()), SiCardNumber.of("123456"), true, false));
            }
            for (int i = 0; i < accommodationTakers; i++) {
                registrations.add(com.klabis.events.EventTestDataBuilder.aRegistrationWithSharedServices(
                        new MemberId(UUID.randomUUID()), SiCardNumber.of("123456"), false, true));
            }
            return com.klabis.events.EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withSharedTransportEnabled(transport)
                    .withSharedAccommodationEnabled(accommodation)
                    .addRegistrations(registrations)
                    .buildPublished();
        }

        private void allowRegistrationOverview(Event event, boolean allowed) {
            when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));
            UUID coordinatedEvent = allowed ? event.getId().value() : UUID.randomUUID();
            SecurityContextHolder.getContext().setAuthentication(KlabisAuthenticationFactory.createAuthenticationToken(
                    JwtParams.member(UUID.randomUUID()), TestSnapshots.of(Set.of(), Map.of(
                            Authority.EVENTS_MANAGE_REGISTRATIONS, Set.of(TargetRef.event(coordinatedEvent))))));
        }

        @Test
        @DisplayName("allowed viewer gets the tally of each enabled offer")
        void allowedViewerGetsBothCounts() {
            Event event = publishedEvent(true, true, 2, 1);
            allowRegistrationOverview(event, true);

            EventDetail detail = service.getEventDetail(event.getId(), false);

            assertThat(detail.event()).isSameAs(event);
            assertThat(detail.sharedServicesSummary())
                    .isEqualTo(new EventDetail.SharedServicesSummary(new EventDetail.ServiceSummary(2, null, 0, 2, null, 0),
                            new EventDetail.ServiceSummary(1, null, 0, 1, null, 0)));
        }

        @Test
        @DisplayName("an offer that is not enabled has no count")
        void disabledOfferHasNoCount() {
            Event event = publishedEvent(true, false, 1, 0);
            allowRegistrationOverview(event, true);

            assertThat(service.getEventDetail(event.getId(), false).sharedServicesSummary())
                    .isEqualTo(new EventDetail.SharedServicesSummary(new EventDetail.ServiceSummary(1, null, 0, 1, null, 0), null));
        }

        private Event busEvent(Capacity capacity, int requests, int excused) {
            List<EventRegistration> registrations = new java.util.ArrayList<>();
            Instant base = Instant.parse("2026-01-01T10:00:00Z");
            for (int i = 0; i < requests; i++) {
                registrations.add(com.klabis.events.EventTestDataBuilder.aRegistrationRequestingTransport(
                        new MemberId(UUID.randomUUID()), base.plusSeconds(i)));
            }
            for (int i = 0; i < excused; i++) {
                registrations.add(com.klabis.events.EventTestDataBuilder.aRegistrationRequestingTransport(
                        new MemberId(UUID.randomUUID()), base.plusSeconds(1000 + i),
                        new com.klabis.events.domain.Excuse(
                                com.klabis.events.domain.ExcuseReason.of("Nemoc"), base.plusSeconds(2000))));
            }
            return com.klabis.events.EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withTransportOffer(TransportOffer.of(TransportMode.CLUB_BUS, capacity))
                    .addRegistrations(registrations)
                    .buildPublished();
        }

        private EventDetail.ServiceSummary transportSummary(Event event) {
            allowRegistrationOverview(event, true);
            return service.getEventDetail(event.getId(), false).sharedServicesSummary().sharedTransport();
        }

        @Test
        @DisplayName("limited capacity reports places taken, capacity and no substitutes")
        void limitedCapacityWithFreePlaces() {
            Event event = busEvent(Capacity.limited(15, Substitutes.limited(3)), 12, 0);

            assertThat(transportSummary(event)).isEqualTo(new EventDetail.ServiceSummary(12, 15, 0, 12, 3, 0));
        }

        @Test
        @DisplayName("full limited capacity reports the substitutes waiting")
        void limitedCapacityWithSubstitutes() {
            Event event = busEvent(Capacity.limited(15, Substitutes.limited(3)), 17, 0);

            assertThat(transportSummary(event)).isEqualTo(new EventDetail.ServiceSummary(15, 15, 2, 17, 0, 2));
        }

        @Test
        @DisplayName("unlimited capacity reports all requests, no capacity and no substitutes")
        void unlimitedCapacity() {
            Event event = busEvent(Capacity.unlimited(), 4, 0);

            assertThat(transportSummary(event)).isEqualTo(new EventDetail.ServiceSummary(4, null, 0, 4, null, 0));
        }

        @Test
        @DisplayName("excused members are not counted")
        void excusedNotCounted() {
            Event event = busEvent(Capacity.limited(15, Substitutes.limited(3)), 3, 2);

            assertThat(transportSummary(event)).isEqualTo(new EventDetail.ServiceSummary(3, 15, 0, 3, 12, 0));
        }

        @Test
        @DisplayName("no requests reports zero")
        void zeroRequests() {
            Event event = busEvent(Capacity.unlimited(), 0, 0);

            assertThat(transportSummary(event)).isEqualTo(new EventDetail.ServiceSummary(0, null, 0, 0, null, 0));
        }

        private Event carEvent(TransportOffer offer, List<com.klabis.events.domain.Car> cars, int inCars,
                                int notInCars) {
            Instant base = Instant.parse("2026-01-01T10:00:00Z");
            List<EventRegistration> registrations = new java.util.ArrayList<>();
            for (int i = 0; i < inCars; i++) {
                registrations.add(com.klabis.events.EventTestDataBuilder.aRegistrationSeatedInCar(
                        new MemberId(UUID.randomUUID()), base.plusSeconds(i), cars.get(i % cars.size()).id()));
            }
            for (int i = 0; i < notInCars; i++) {
                registrations.add(com.klabis.events.EventTestDataBuilder.aRegistrationRequestingTransport(
                        new MemberId(UUID.randomUUID()), base.plusSeconds(100 + i)));
            }
            return com.klabis.events.EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withTransportOffer(offer)
                    .withCars(cars)
                    .addRegistrations(registrations)
                    .buildPublished();
        }

        private static com.klabis.events.domain.Car aCar(int seats) {
            return new com.klabis.events.domain.Car(com.klabis.events.domain.CarId.newId(),
                    com.klabis.common.users.UserId.newId(), new com.klabis.events.domain.CarSeats(seats), null);
        }

        @Test
        @DisplayName("carpool mode counts car seats and seated passengers")
        void carpoolCountsCarSeats() {
            Event event = carEvent(TransportOffer.of(TransportMode.CARPOOL), List.of(aCar(3), aCar(2)), 4, 2);

            assertThat(transportSummary(event)).isEqualTo(new EventDetail.ServiceSummary(4, 5, 0, 6, 1, 1));
        }

        @Test
        @DisplayName("carpool mode without any car reports zero of zero places")
        void carpoolWithoutCars() {
            Event event = carEvent(TransportOffer.of(TransportMode.CARPOOL), List.of(), 0, 3);

            assertThat(transportSummary(event)).isEqualTo(new EventDetail.ServiceSummary(0, 0, 0, 3, 0, 3));
        }

        @Test
        @DisplayName("combined mode adds car seats to the bus capacity and keeps bus substitutes")
        void combinedCountsBusAndCars() {
            Event event = carEvent(
                    TransportOffer.of(TransportMode.COMBINED, Capacity.limited(10, Substitutes.limited(5))),
                    List.of(aCar(3)), 3, 12);

            assertThat(transportSummary(event)).isEqualTo(new EventDetail.ServiceSummary(13, 13, 2, 15, 0, 2));
        }

        @Test
        @DisplayName("combined mode with an unlimited bus reports all members who want transport")
        void combinedUnlimitedBus() {
            Event event = carEvent(TransportOffer.of(TransportMode.COMBINED), List.of(aCar(3)), 3, 5);

            assertThat(transportSummary(event)).isEqualTo(new EventDetail.ServiceSummary(8, null, 0, 8, null, 0));
        }

        private Event accommodationEvent(Capacity capacity, int requests, int excused) {
            List<EventRegistration> registrations = new java.util.ArrayList<>();
            Instant base = Instant.parse("2026-01-01T10:00:00Z");
            for (int i = 0; i < requests; i++) {
                registrations.add(com.klabis.events.EventTestDataBuilder.aRegistrationRequestingAccommodation(
                        new MemberId(UUID.randomUUID()), base.plusSeconds(i)));
            }
            for (int i = 0; i < excused; i++) {
                registrations.add(com.klabis.events.EventTestDataBuilder.aRegistrationRequestingAccommodation(
                        new MemberId(UUID.randomUUID()), base.plusSeconds(1000 + i),
                        new com.klabis.events.domain.Excuse(
                                com.klabis.events.domain.ExcuseReason.of("Nemoc"), base.plusSeconds(2000))));
            }
            return com.klabis.events.EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withSharedAccommodationEnabled(true)
                    .withAccommodationCapacity(capacity)
                    .addRegistrations(registrations)
                    .buildPublished();
        }

        private EventDetail.ServiceSummary accommodationSummary(Event event) {
            allowRegistrationOverview(event, true);
            return service.getEventDetail(event.getId(), false).sharedServicesSummary().sharedAccommodation();
        }

        @Test
        @DisplayName("accommodation line shows beds taken, capacity and substitutes waiting")
        void accommodationLineWithCapacityAndSubstitutes() {
            Event event = accommodationEvent(Capacity.limited(20, Substitutes.limited(3)), 23, 0);

            assertThat(accommodationSummary(event)).isEqualTo(new EventDetail.ServiceSummary(20, 20, 3, 23, 0, 3));
        }

        @Test
        @DisplayName("accommodation line without capacity counts all requests")
        void accommodationLineWithoutCapacity() {
            Event event = accommodationEvent(Capacity.unlimited(), 4, 0);

            assertThat(accommodationSummary(event)).isEqualTo(new EventDetail.ServiceSummary(4, null, 0, 4, null, 0));
        }

        @Test
        @DisplayName("excused members are not counted in the accommodation line")
        void accommodationLineSkipsExcused() {
            Event event = accommodationEvent(Capacity.unlimited(), 2, 1);

            assertThat(accommodationSummary(event)).isEqualTo(new EventDetail.ServiceSummary(2, null, 0, 2, null, 0));
        }

        @Test
        @DisplayName("accommodation line is present with zero when nobody asked")
        void accommodationLineWithNobody() {
            Event event = accommodationEvent(Capacity.limited(5, Substitutes.limited(1)), 0, 0);

            assertThat(accommodationSummary(event)).isEqualTo(new EventDetail.ServiceSummary(0, 5, 0, 0, 5, 0));
        }

        @Test
        @DisplayName("viewer who may not overview registrations gets no summary")
        void deniedViewerGetsNoSummary() {
            Event event = publishedEvent(true, true, 1, 1);
            allowRegistrationOverview(event, false);

            assertThat(service.getEventDetail(event.getId(), false).sharedServicesSummary()).isNull();
        }

        @Test
        @DisplayName("event without any enabled offer has no summary")
        void noOfferNoSummary() {
            Event event = publishedEvent(false, false, 0, 0);
            when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));

            assertThat(service.getEventDetail(event.getId(), false).sharedServicesSummary()).isNull();
        }

        @Test
        @DisplayName("DRAFT event has no summary")
        void draftHasNoSummary() {
            Event draft = com.klabis.events.EventTestDataBuilder.anEvent()
                    .withSharedTransportEnabled(true)
                    .build();
            when(eventRepository.findById(draft.getId())).thenReturn(Optional.of(draft));

            assertThat(service.getEventDetail(draft.getId(), true).sharedServicesSummary()).isNull();
        }

        @Test
        @DisplayName("hides a DRAFT event from a viewer who may not see drafts")
        void hidesDraft() {
            Event draft = com.klabis.events.EventTestDataBuilder.anEvent().build();
            when(eventRepository.findById(draft.getId())).thenReturn(Optional.of(draft));

            assertThatThrownBy(() -> service.getEventDetail(draft.getId(), false))
                    .isInstanceOf(EventNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("createEvent() method")
    class CreateEventMethod {

        @Test
        @DisplayName("should create event with valid command and return EventId")
        void shouldCreateEventWithValidCommand() {
            // Given
            MemberId coordinatorId = new MemberId(UUID.randomUUID());
            Event.CreateEvent command = EventCreateEventBuilder.builder()
                    .name("Spring Cup 2026")
                    .eventDate(LocalDate.of(2026, 3, 15))
                    .location("Forest Park")
                    .organizer("OOB")
                    .websiteUrl("https://example.com/spring-cup")
                    .coordinators(new LinkedHashSet<>(List.of(coordinatorId)))
                    .build();

            when(members.findByIds(any(Collection.class))).thenReturn(Map.of(coordinatorId, aCoordinatorDto(coordinatorId)));
            Event event = Event.create(command);
            when(eventRepository.save(any(Event.class))).thenReturn(event);

            // When
            Event result = service.createEvent(command);

            // Then
            assertThat(result).isEqualTo(event);
            verify(eventRepository).save(any(Event.class));
        }

        @Test
        @DisplayName("should create event without optional fields")
        void shouldCreateEventWithoutOptionalFields() {
            // Given
            Event.CreateEvent command = EventCreateEventBuilder.builder()
                    .name("Autumn Race 2026")
                    .eventDate(LocalDate.of(2026, 10, 12))
                    .location("City Park")
                    .organizer("PRG")
                    .build();

            Event event = Event.create(command);
            when(eventRepository.save(any(Event.class))).thenReturn(event);

            // When
            Event result = service.createEvent(command);

            // Then
            assertThat(result).isEqualTo(event);
            verify(eventRepository).save(any(Event.class));
        }

        @Test
        @DisplayName("should create event with multiple coordinators — all preserved")
        void shouldCreateEventWithMultipleCoordinators() {
            // Given
            MemberId coordinator1 = new MemberId(UUID.randomUUID());
            MemberId coordinator2 = new MemberId(UUID.randomUUID());
            LinkedHashSet<MemberId> coordinators = new LinkedHashSet<>(List.of(coordinator1, coordinator2));

            Event.CreateEvent command = EventCreateEventBuilder.builder()
                    .name("Multi-Coord Cup 2026")
                    .eventDate(LocalDate.of(2026, 4, 20))
                    .location("Ridge Trail")
                    .organizer("OOB")
                    .coordinators(coordinators)
                    .build();

            when(members.findByIds(any(Collection.class))).thenReturn(Map.of(
                    coordinator1, aCoordinatorDto(coordinator1),
                    coordinator2, aCoordinatorDto(coordinator2)
            ));
            Event event = Event.create(command);
            when(eventRepository.save(any(Event.class))).thenReturn(event);

            // When
            Event result = service.createEvent(command);

            // Then
            assertThat(result.getCoordinators()).containsExactlyInAnyOrder(coordinator1, coordinator2);
        }

        @Test
        @DisplayName("should deduplicate coordinator — same MemberId appears only once on created event")
        void shouldDeduplicateDuplicateCoordinator() {
            // Given
            MemberId coordinator = new MemberId(UUID.randomUUID());
            // LinkedHashSet deduplicates at command construction time
            LinkedHashSet<MemberId> coordinators = new LinkedHashSet<>(List.of(coordinator, coordinator));

            Event.CreateEvent command = EventCreateEventBuilder.builder()
                    .name("Dedup Race 2026")
                    .eventDate(LocalDate.of(2026, 5, 10))
                    .location("Town Square")
                    .organizer("PRG")
                    .coordinators(coordinators)
                    .build();

            when(members.findByIds(any(Collection.class))).thenReturn(Map.of(coordinator, aCoordinatorDto(coordinator)));
            Event event = Event.create(command);
            when(eventRepository.save(any(Event.class))).thenReturn(event);

            // When
            Event result = service.createEvent(command);

            // Then
            assertThat(result.getCoordinators())
                    .containsExactly(coordinator)
                    .hasSize(1);
        }
    }

    @Nested
    @DisplayName("updateEvent() method")
    class UpdateEventMethod {

        @Test
        @DisplayName("should update event in DRAFT status")
        void shouldUpdateEventInDraftStatus() {
            // Given
            EventId eventId = EventId.generate();
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Old Name").eventDate(LocalDate.of(2026, 5, 1))
                    .location("Old Location").organizer("OOB").build());

            Event.UpdateEvent command = EventUpdateEventBuilder.builder()
                    .name("Updated Name").eventDate(LocalDate.of(2026, 5, 15))
                    .location("Updated Location").organizer("PRG")
                    .websiteUrl("https://updated.com").build();

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
            when(eventRepository.save(any(Event.class))).thenReturn(event);

            // When
            service.updateEvent(eventId, command);

            // Then
            verify(eventRepository).save(any(Event.class));
        }

        @Test
        @DisplayName("should update event in ACTIVE status")
        void shouldUpdateEventInActiveStatus() {
            // Given
            EventId eventId = EventId.generate();
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location").organizer("OOB").build());
            event.publish();

            Event.UpdateEvent command = EventUpdateEventBuilder.builder()
                    .name("Updated Event").eventDate(LocalDate.of(2026, 6, 15))
                    .location("New Location").organizer("PRG").build();

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
            when(eventRepository.save(any(Event.class))).thenReturn(event);

            // When
            service.updateEvent(eventId, command);

            // Then
            verify(eventRepository).save(any(Event.class));
        }

        @Test
        @DisplayName("should reject update for FINISHED event")
        void shouldRejectUpdateForFinishedEvent() {
            // Given
            EventId eventId = EventId.generate();
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location").organizer("OOB").build());
            event.publish();
            event.finish();

            Event.UpdateEvent command = EventUpdateEventBuilder.builder()
                    .name("Updated Event").eventDate(LocalDate.of(2026, 6, 15))
                    .location("New Location").organizer("PRG").build();

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

            // When & Then
            assertThatThrownBy(() -> service.updateEvent(eventId, command))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("FINISHED");
        }

        @Test
        @DisplayName("should reject update for CANCELLED event")
        void shouldRejectUpdateForCancelledEvent() {
            // Given
            EventId eventId = EventId.generate();
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location").organizer("OOB").build());
            event.cancel();

            Event.UpdateEvent command = EventUpdateEventBuilder.builder()
                    .name("Updated Event").eventDate(LocalDate.of(2026, 6, 15))
                    .location("New Location").organizer("PRG").build();

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

            // When & Then
            assertThatThrownBy(() -> service.updateEvent(eventId, command))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("CANCELLED");
        }

        @Test
        @DisplayName("should throw EventNotFoundException when event does not exist")
        void shouldThrowExceptionWhenEventNotFound() {
            // Given
            UUID eventId = UUID.randomUUID();
            Event.UpdateEvent command = EventUpdateEventBuilder.builder()
                    .name("Updated Event").eventDate(LocalDate.of(2026, 6, 15))
                    .location("New Location").organizer("PRG").build();

            when(eventRepository.findById(any(EventId.class))).thenReturn(Optional.empty());

            // When & Then
            assertThatThrownBy(() -> service.updateEvent(new EventId(eventId), command))
                    .isInstanceOf(EventNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("publishEvent() method")
    class PublishEventMethod {

        @Test
        @DisplayName("should publish event in DRAFT status")
        void shouldPublishDraftEvent() {
            // Given
            EventId eventId = EventId.generate();
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location").organizer("OOB").build());

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
            when(eventRepository.save(any(Event.class))).thenReturn(event);

            // When
            service.publishEvent(eventId);

            // Then
            verify(eventRepository).save(any(Event.class));
        }

        @Test
        @DisplayName("should throw EventNotFoundException when event does not exist")
        void shouldThrowExceptionWhenEventNotFound() {
            // Given
            UUID eventId = UUID.randomUUID();
            when(eventRepository.findById(any(EventId.class))).thenReturn(Optional.empty());

            // When & Then
            assertThatThrownBy(() -> service.publishEvent(new EventId(eventId)))
                    .isInstanceOf(EventNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("cancelEvent() method")
    class CancelEventMethod {

        @Test
        @DisplayName("should cancel event in DRAFT status")
        void shouldCancelDraftEvent() {
            // Given
            EventId eventId = EventId.generate();
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location").organizer("OOB").build());

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
            when(eventRepository.save(any(Event.class))).thenReturn(event);

            // When
            service.cancelEvent(eventId, Event.CancelEvent.withoutReason());

            // Then
            verify(eventRepository).save(any(Event.class));
        }

        @Test
        @DisplayName("should cancel event in ACTIVE status")
        void shouldCancelActiveEvent() {
            // Given
            EventId eventId = EventId.generate();
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location").organizer("OOB").build());
            event.publish();

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
            when(eventRepository.save(any(Event.class))).thenReturn(event);

            // When
            service.cancelEvent(eventId, Event.CancelEvent.withoutReason());

            // Then
            verify(eventRepository).save(any(Event.class));
        }

        @Test
        @DisplayName("should throw EventNotFoundException when event does not exist")
        void shouldThrowExceptionWhenEventNotFound() {
            // Given
            UUID eventId = UUID.randomUUID();
            when(eventRepository.findById(any(EventId.class))).thenReturn(Optional.empty());

            // When & Then
            assertThatThrownBy(() -> service.cancelEvent(new EventId(eventId), Event.CancelEvent.withoutReason()))
                    .isInstanceOf(EventNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("getEvent() method")
    class GetEventMethod {

        @Test
        @DisplayName("should return event details when event exists and caller may see drafts")
        void shouldReturnEventDetails() {
            // Given
            EventId eventId = EventId.generate();
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Forest Park").organizer("OOB")
                    .websiteUrl("https://example.com")
                    .coordinators(new LinkedHashSet<>(List.of(new MemberId(UUID.randomUUID()))))
                    .build());

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));

            // When
            Event result = service.getEvent(eventId, true);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.getName()).isEqualTo("Test Event");
            assertThat(result.getLocation()).isEqualTo("Forest Park");
            assertThat(result.getOrganizer()).isEqualTo("OOB");
            assertThat(result.getStatus()).isEqualTo(EventStatus.DRAFT);
        }

        @Test
        @DisplayName("should throw EventNotFoundException when event does not exist")
        void shouldThrowExceptionWhenEventNotFound() {
            // Given
            UUID eventId = UUID.randomUUID();
            when(eventRepository.findById(any(EventId.class))).thenReturn(Optional.empty());

            // When & Then
            assertThatThrownBy(() -> service.getEvent(new EventId(eventId), true))
                    .isInstanceOf(EventNotFoundException.class);
        }

        @Test
        @DisplayName("should hide DRAFT event from caller who may not see drafts")
        void shouldThrowEventNotFoundForDraftEventWhenCannotManage() {
            // Given
            EventId eventId = EventId.generate();
            Event draftEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Draft Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location").organizer("OOB").build());

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(draftEvent));

            // When & Then
            assertThatThrownBy(() -> service.getEvent(eventId, false))
                    .isInstanceOf(EventNotFoundException.class);
        }

        @Test
        @DisplayName("should return ACTIVE event to non-manager")
        void shouldReturnActiveEventForNonManager() {
            // Given
            EventId eventId = EventId.generate();
            Event activeEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Active Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location").organizer("OOB").build());
            activeEvent.publish();

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(activeEvent));

            // When
            Event result = service.getEvent(eventId, false);

            // Then
            assertThat(result.getStatus()).isEqualTo(EventStatus.ACTIVE);
        }

        @Test
        @DisplayName("should return CANCELLED event to non-manager — list hiding does not apply to detail")
        void shouldReturnCancelledEventForNonManager() {
            // Given
            EventId eventId = EventId.generate();
            Event cancelledEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Cancelled Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location").organizer("OOB").build());
            cancelledEvent.publish();
            cancelledEvent.cancel(Event.CancelEvent.withoutReason());

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(cancelledEvent));

            // When
            Event result = service.getEvent(eventId, false);

            // Then
            assertThat(result.getStatus()).isEqualTo(EventStatus.CANCELLED);
        }
    }

    @Nested
    @DisplayName("listEvents() method")
    class ListEventsMethod {

        private void callerIsManager() {
            when(authorizationEvaluator.has(Authority.EVENTS_MANAGE)).thenReturn(true);
        }

        @Test
        @DisplayName("registeredByMe restricts the filter to the caller's registrations")
        void shouldRestrictToCallerRegistrations() {
            Pageable pageable = PageRequest.of(0, 10);
            MemberId caller = new MemberId(UUID.randomUUID());
            callerIsManager();
            when(eventRepository.findAll(any(EventFilter.class), eq(pageable))).thenReturn(Page.empty(pageable));

            service.listEvents(EventFilter.all(), true, false, pageable, caller);

            verify(eventRepository).findAll(EventFilter.all().withRegisteredBy(caller), pageable);
        }

        @Test
        @DisplayName("notRegisteredByMe restricts the filter to events the caller is not registered for")
        void shouldRestrictToEventsWithoutCallerRegistration() {
            Pageable pageable = PageRequest.of(0, 10);
            MemberId caller = new MemberId(UUID.randomUUID());
            callerIsManager();
            when(eventRepository.findAll(any(EventFilter.class), eq(pageable))).thenReturn(Page.empty(pageable));

            service.listEvents(EventFilter.all(), false, true, pageable, caller);

            verify(eventRepository).findAll(EventFilter.all().withNotRegisteredBy(caller), pageable);
        }

        @Test
        @DisplayName("a caller without a member profile asking for registeredByMe gets an empty page without a query")
        void shouldReturnEmptyPageForNonMemberAskingRegisteredByMe() {
            Pageable pageable = PageRequest.of(0, 10);

            Page<Event> result = service.listEvents(EventFilter.all(), true, false, pageable, null);

            assertThat(result).isEmpty();
            assertThat(result.getPageable()).isEqualTo(pageable);
            verifyNoInteractions(eventRepository);
        }

        @Test
        @DisplayName("a caller without a member profile asking for notRegisteredByMe gets an empty page without a query")
        void shouldReturnEmptyPageForNonMemberAskingNotRegisteredByMe() {
            Pageable pageable = PageRequest.of(0, 10);

            Page<Event> result = service.listEvents(EventFilter.all(), false, true, pageable, null);

            assertThat(result).isEmpty();
            verifyNoInteractions(eventRepository);
        }

        @Test
        @DisplayName("listAllEvents ignores the caller's draft and cancelled visibility")
        void shouldListAllEventsUnrestricted() {
            Event event = EventTestDataBuilder.anEvent().build();
            when(eventRepository.findAll(EventFilter.all(), Pageable.unpaged())).thenReturn(new PageImpl<>(List.of(event)));

            assertThat(service.listAllEvents(EventFilter.all())).containsExactly(event);
            verifyNoInteractions(authorizationEvaluator);
        }

        @Test
        @FixedApplicationClock("2025-02-01T10:00:00Z")
        @DisplayName("deadlineWithin is resolved against today into an absolute range")
        void shouldResolveDeadlineWithinAgainstToday() {
            Pageable pageable = PageRequest.of(0, 10);
            when(eventRepository.findAll(any(EventFilter.class), eq(pageable))).thenReturn(Page.empty(pageable));

            callerIsManager();

            service.listEvents(EventFilter.all().withDeadlineWithin(java.time.Period.ofDays(7)), false, false, pageable, null);

            ArgumentCaptor<EventFilter> captor = ArgumentCaptor.forClass(EventFilter.class);
            verify(eventRepository).findAll(captor.capture(), eq(pageable));
            assertThat(captor.getValue().deadlineFrom()).isEqualTo(LocalDate.of(2025, 2, 1));
            assertThat(captor.getValue().deadlineTo()).isEqualTo(LocalDate.of(2025, 2, 8));
            assertThat(captor.getValue().deadlineWithin()).isNull();
        }

        @Test
        @DisplayName("tag filter is resolved into the ids of events carrying the tag")
        void shouldRestrictToTaggedEvents() {
            TagId tag = new TagId(UUID.randomUUID());
            UUID taggedEvent = UUID.randomUUID();
            Pageable pageable = PageRequest.of(0, 10);
            when(taggingPort.objectsTaggedWithAny(Set.of(tag), TaggableType.EVENT)).thenReturn(Set.of(taggedEvent));
            when(eventRepository.findAll(any(EventFilter.class), eq(pageable))).thenReturn(Page.empty(pageable));

            callerIsManager();

            service.listEvents(EventFilter.all().withTag(tag), false, false, pageable, null);

            ArgumentCaptor<EventFilter> captor = ArgumentCaptor.forClass(EventFilter.class);
            verify(eventRepository).findAll(captor.capture(), eq(pageable));
            assertThat(captor.getValue().eventIds()).containsExactly(new EventId(taggedEvent));
        }

        @Test
        @DisplayName("unknown tag gives an empty page")
        void shouldReturnEmptyPageForUnknownTag() {
            TagId unknown = new TagId(UUID.randomUUID());
            Pageable pageable = PageRequest.of(0, 10);
            when(taggingPort.objectsTaggedWithAny(Set.of(unknown), TaggableType.EVENT)).thenReturn(Set.of());
            when(eventRepository.findAll(any(EventFilter.class), eq(pageable)))
                    .thenAnswer(invocation -> ((EventFilter) invocation.getArgument(0)).eventIds().isEmpty()
                            ? Page.empty(pageable)
                            : new PageImpl<>(List.of(Event.create(EventCreateEventBuilder.builder()
                            .name("E").eventDate(LocalDate.of(2026, 6, 1)).location("L").organizer("OOB").build()))));

            callerIsManager();

            Page<Event> result = service.listEvents(EventFilter.all().withTag(unknown), false, false, pageable, null);

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("tag filter is resolved also when draft visibility is limited")
        void shouldResolveTagWithLimitedDraftVisibility() {
            TagId tag = new TagId(UUID.randomUUID());
            UUID taggedEvent = UUID.randomUUID();
            Pageable pageable = PageRequest.of(0, 10);
            when(taggingPort.objectsTaggedWithAny(Set.of(tag), TaggableType.EVENT)).thenReturn(Set.of(taggedEvent));
            when(eventRepository.findAll(any(EventFilter.class), eq(pageable))).thenReturn(Page.empty(pageable));

            service.listEvents(EventFilter.all().withTag(tag), false, false, pageable, null);

            ArgumentCaptor<EventFilter> captor = ArgumentCaptor.forClass(EventFilter.class);
            verify(eventRepository).findAll(captor.capture(), eq(pageable));
            assertThat(captor.getValue().eventIds()).containsExactly(new EventId(taggedEvent));
        }

        @Test
        @DisplayName("manager sees all events including DRAFT when filter is none()")
        void shouldReturnPaginatedEventsForManager() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            Event event1 = Event.create(EventCreateEventBuilder.builder()
                    .name("Event 1").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location 1").organizer("OOB").build());
            Event event2 = Event.create(EventCreateEventBuilder.builder()
                    .name("Event 2").eventDate(LocalDate.of(2026, 7, 1))
                    .location("Location 2").organizer("PRG").build());

            Page<Event> eventPage = new PageImpl<>(List.of(event1, event2), pageable, 2);
            when(eventRepository.findAll(EventFilter.all(), pageable)).thenReturn(eventPage);

            // When
            callerIsManager();

            Page<Event> result = service.listEvents(EventFilter.all(), false, false, pageable, null);

            // Then
            assertThat(result.getContent()).hasSize(2);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Event 1");
            assertThat(result.getContent().get(1).getName()).isEqualTo("Event 2");
        }

        @Test
        @DisplayName("non-manager without a member profile sees events excluding DRAFT and CANCELLED when filter is none()")
        void shouldExcludeDraftAndCancelledEventsForNonManagerWithoutMemberProfile() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            Event activeEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Active Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location").organizer("OOB").build());
            activeEvent.publish();

            EventFilter expectedFilter = EventFilter.byNotHavingStatus(EventStatus.CANCELLED).withDraftsLimitedTo(Set.of());
            Page<Event> eventPage = new PageImpl<>(List.of(activeEvent), pageable, 1);
            when(eventRepository.findAll(expectedFilter, pageable)).thenReturn(eventPage);

            // When
            Page<Event> result = service.listEvents(EventFilter.all(), false, false, pageable, null);

            // Then
            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getStatus()).isEqualTo(EventStatus.ACTIVE);
        }

        @Test
        @DisplayName("non-manager without draft grants requesting DRAFT only gets DRAFT limited to no events")
        void shouldNarrowDraftOnlyRequestToNoStatusForNonManager() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            EventFilter expectedFilter = EventFilter.byStatus(EventStatus.DRAFT).withDraftsLimitedTo(Set.of());
            when(eventRepository.findAll(expectedFilter, pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

            // When
            Page<Event> result = service.listEvents(EventFilter.byStatus(EventStatus.DRAFT), false, false, pageable, null);

            // Then
            verify(eventRepository).findAll(expectedFilter, pageable);
            assertThat(result.getContent()).isEmpty();
        }

        @Test
        @DisplayName("manager requesting DRAFT status gets DRAFT events")
        void shouldReturnDraftEventsForManagerRequestingDraft() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            Event draftEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Draft Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location").organizer("OOB").build());

            Page<Event> eventPage = new PageImpl<>(List.of(draftEvent), pageable, 1);
            when(eventRepository.findAll(EventFilter.byStatus(EventStatus.DRAFT), pageable)).thenReturn(eventPage);

            // When
            callerIsManager();

            Page<Event> result = service.listEvents(EventFilter.byStatus(EventStatus.DRAFT), false, false, pageable, null);

            // Then
            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getStatus()).isEqualTo(EventStatus.DRAFT);
        }

        @Test
        @DisplayName("should filter events by ACTIVE status for both manager and non-manager")
        void shouldFilterEventsByActiveStatus() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Active Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location").organizer("OOB").build());
            event.publish();

            Page<Event> eventPage = new PageImpl<>(List.of(event), pageable, 1);
            when(eventRepository.findAll(EventFilter.byStatus(EventStatus.ACTIVE).withDraftsLimitedTo(Set.of()), pageable)).thenReturn(eventPage);

            // When
            Page<Event> result = service.listEvents(EventFilter.byStatus(EventStatus.ACTIVE), false, false, pageable, null);

            // Then
            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getStatus()).isEqualTo(EventStatus.ACTIVE);
        }

        @Test
        @DisplayName("non-manager with a member profile gets cancelled events narrowed to their registrations")
        void shouldNarrowCancelledEventsToViewerRegistrations() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            MemberId viewer = new MemberId(UUID.randomUUID());
            Event cancelledEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Cancelled Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location").organizer("OOB").build());
            cancelledEvent.cancel(Event.CancelEvent.withoutReason());

            EventFilter expectedFilter = EventFilter.all()
                    .withDraftsLimitedTo(Set.of()).withCancelledVisibleTo(viewer);
            when(eventRepository.findAll(expectedFilter, pageable))
                    .thenReturn(new PageImpl<>(List.of(cancelledEvent), pageable, 1));

            // When
            Page<Event> result = service.listEvents(EventFilter.all(), false, false, pageable, viewer);

            // Then
            verify(eventRepository).findAll(expectedFilter, pageable);
            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getStatus()).isEqualTo(EventStatus.CANCELLED);
        }

        @Test
        @DisplayName("non-manager without a member profile gets CANCELLED events excluded entirely")
        void shouldExcludeCancelledEventsForViewerWithoutMemberProfile() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            EventFilter expectedFilter = EventFilter.byNotHavingStatus(EventStatus.CANCELLED).withDraftsLimitedTo(Set.of());
            when(eventRepository.findAll(expectedFilter, pageable))
                    .thenReturn(new PageImpl<>(List.of(), pageable, 0));

            // When
            Page<Event> result = service.listEvents(EventFilter.all(), false, false, pageable, null);

            // Then
            verify(eventRepository).findAll(expectedFilter, pageable);
            assertThat(result.getTotalElements()).isZero();
        }

        @Test
        @DisplayName("viewer without a member profile filtering CANCELLED only gets a filter matching no status")
        void shouldNarrowCancelledOnlyRequestToNoStatusForViewerWithoutMemberProfile() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            EventFilter expectedFilter = EventFilter.byStatus().withDraftsLimitedTo(Set.of());
            when(eventRepository.findAll(expectedFilter, pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

            // When
            Page<Event> result = service.listEvents(EventFilter.byStatus(EventStatus.CANCELLED), false, false, pageable, null);

            // Then
            verify(eventRepository).findAll(expectedFilter, pageable);
            assertThat(result.getContent()).isEmpty();
        }

        @Test
        @DisplayName("viewer with a member profile filtering CANCELLED only gets their own cancelled events")
        void shouldNarrowCancelledOnlyRequestForMemberViewer() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            MemberId viewer = new MemberId(UUID.randomUUID());
            Event cancelledEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Cancelled Event").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location").organizer("OOB").build());
            cancelledEvent.cancel(Event.CancelEvent.withoutReason());

            EventFilter expectedFilter = EventFilter.byStatus(EventStatus.CANCELLED).withDraftsLimitedTo(Set.of()).withCancelledVisibleTo(viewer);
            when(eventRepository.findAll(expectedFilter, pageable))
                    .thenReturn(new PageImpl<>(List.of(cancelledEvent), pageable, 1));

            // When
            Page<Event> result = service.listEvents(EventFilter.byStatus(EventStatus.CANCELLED), false, false, pageable, viewer);

            // Then
            verify(eventRepository).findAll(expectedFilter, pageable);
            assertThat(result.getContent()).hasSize(1);
        }

        @Test
        @DisplayName("non-manager with draft grants gets DRAFT limited to the granted events instead of excluded")
        void shouldLimitDraftsToGrantedEvents() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            EventId granted = EventId.generate();
            EventFilter expectedFilter = EventFilter.all()
                    .withDraftsLimitedTo(Set.of(granted))
                    .withExcludedStatus(EventStatus.CANCELLED);
            when(eventRepository.findAll(expectedFilter, pageable))
                    .thenReturn(new PageImpl<>(List.of(), pageable, 0));

            // When
            when(authorizationEvaluator.targetIdsOf(Authority.EVENTS_EDIT, TargetType.EVENT))
                    .thenReturn(Set.of(granted.value()));

            service.listEvents(EventFilter.all(), false, false, pageable, null);

            // Then
            verify(eventRepository).findAll(expectedFilter, pageable);
        }

        @Test
        @DisplayName("manager keeps every cancelled event — viewer member id is ignored")
        void shouldIgnoreViewerMemberIdForManager() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            MemberId viewer = new MemberId(UUID.randomUUID());
            EventFilter requested = EventFilter.byStatus(EventStatus.CANCELLED);
            when(eventRepository.findAll(requested, pageable))
                    .thenReturn(new PageImpl<>(List.of(), pageable, 0));

            // When
            callerIsManager();

            service.listEvents(requested, false, false, pageable, viewer);

            // Then
            verify(eventRepository).findAll(requested, pageable);
        }

        @Test
        @DisplayName("member viewer requesting DRAFT only gets a filter matching no status")
        void shouldNarrowDraftOnlyRequestToNoStatusForMemberViewer() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            MemberId viewer = new MemberId(UUID.randomUUID());
            EventFilter expectedFilter = EventFilter.byStatus(EventStatus.DRAFT).withDraftsLimitedTo(Set.of()).withCancelledVisibleTo(viewer);
            when(eventRepository.findAll(expectedFilter, pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

            // When
            Page<Event> result = service.listEvents(EventFilter.byStatus(EventStatus.DRAFT), false, false, pageable, viewer);

            // Then
            verify(eventRepository).findAll(expectedFilter, pageable);
            assertThat(result.getContent()).isEmpty();
        }

        @Test
        @DisplayName("a status set that already excludes DRAFT but allows CANCELLED still gets the cancelled rule applied")
        void shouldApplyCancelledRuleWhenFilterAlreadyExcludesDraft() {
            // Given: {ACTIVE, CANCELLED} — DRAFT cannot appear, CANCELLED still can
            Pageable pageable = PageRequest.of(0, 10);
            MemberId viewer = new MemberId(UUID.randomUUID());
            EventFilter requested = EventFilter.byStatus(EventStatus.ACTIVE, EventStatus.CANCELLED);
            EventFilter expectedFilter = requested.withDraftsLimitedTo(Set.of()).withCancelledVisibleTo(viewer);
            when(eventRepository.findAll(expectedFilter, pageable))
                    .thenReturn(new PageImpl<>(List.of(), pageable, 0));

            // When
            service.listEvents(requested, false, false, pageable, viewer);

            // Then
            verify(eventRepository).findAll(expectedFilter, pageable);
        }

        @Test
        @DisplayName("non-manager without a member profile requesting {DRAFT, CANCELLED} gets CANCELLED excluded and DRAFT limited to no events")
        void shouldNarrowDraftAndCancelledRequestToNoStatusForViewerWithoutMemberProfile() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            EventFilter expectedFilter = EventFilter.byStatus(EventStatus.DRAFT).withDraftsLimitedTo(Set.of());
            when(eventRepository.findAll(expectedFilter, pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

            // When
            Page<Event> result = service.listEvents(EventFilter.byStatus(EventStatus.DRAFT, EventStatus.CANCELLED), false, false, pageable, null);

            // Then
            verify(eventRepository).findAll(expectedFilter, pageable);
            assertThat(result.getContent()).isEmpty();
        }
    }

    @Nested
    @DisplayName("finishExpiredActiveEvents() method")
    class FinishExpiredActiveEventsMethod {

        @Test
        @FixedApplicationClock("2025-02-01T23:30:00Z")
        @DisplayName("should finish all ACTIVE events with past dates and save each one")
        void shouldFinishActiveEventsWithPastDates() {
            // Given
            LocalDate today = LocalDate.of(2025, 2, 1);
            LocalDate pastDate = LocalDate.of(2025, 1, 15);

            Event event1 = Event.create(EventCreateEventBuilder.builder()
                    .name("Event 1").eventDate(pastDate).location("Location 1").organizer("OOB").build());
            event1.publish();

            Event event2 = Event.create(EventCreateEventBuilder.builder()
                    .name("Event 2").eventDate(pastDate).location("Location 2").organizer("PRG").build());
            event2.publish();

            when(eventRepository.findAll(EventFilter.activeEventsWithDateBefore(today), Pageable.unpaged())).thenReturn(new PageImpl<>(List.of(event1, event2)));
            when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));

            // When
            service.finishExpiredActiveEvents();

            // Then
            assertThat(event1.getStatus()).isEqualTo(EventStatus.FINISHED);
            assertThat(event2.getStatus()).isEqualTo(EventStatus.FINISHED);
            verify(eventRepository).save(event1);
            verify(eventRepository).save(event2);
        }

        @Test
        @FixedApplicationClock("2025-02-01T23:30:00Z")
        @DisplayName("should not finish any event when no ACTIVE events with past dates exist")
        void shouldNotFinishAnyEventWhenNoneExpired() {
            // Given
            LocalDate today = LocalDate.of(2025, 2, 1);
            when(eventRepository.findAll(EventFilter.activeEventsWithDateBefore(today), Pageable.unpaged())).thenReturn(new PageImpl<>(List.of()));

            // When
            service.finishExpiredActiveEvents();

            // Then
            verify(eventRepository, never()).save(any(Event.class));
        }
    }

    @Nested
    @DisplayName("coordinator existence validation")
    class CoordinatorValidationMethod {

        @Test
        @DisplayName("should throw CoordinatorNotFoundException when coordinator does not exist on create")
        void shouldThrowWhenCoordinatorNotFoundOnCreate() {
            // Given
            MemberId missingCoordinator = new MemberId(UUID.randomUUID());
            Event.CreateEvent command = EventCreateEventBuilder.builder()
                    .name("Mystery Race 2026")
                    .eventDate(LocalDate.of(2026, 9, 5))
                    .location("Unknown Trail")
                    .organizer("OOB")
                    .coordinators(new LinkedHashSet<>(List.of(missingCoordinator)))
                    .build();

            when(members.findByIds(any(Collection.class))).thenReturn(Map.of());

            // When & Then
            assertThatThrownBy(() -> service.createEvent(command))
                    .isInstanceOf(CoordinatorNotFoundException.class);
            verify(eventRepository, never()).save(any(Event.class));
        }

        @Test
        @DisplayName("should throw CoordinatorNotFoundException when coordinator does not exist on update")
        void shouldThrowWhenCoordinatorNotFoundOnUpdate() {
            // Given
            EventId eventId = EventId.generate();
            MemberId missingCoordinator = new MemberId(UUID.randomUUID());
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Existing Event").eventDate(LocalDate.of(2026, 7, 1))
                    .location("Location").organizer("OOB").build());

            Event.UpdateEvent command = EventUpdateEventBuilder.builder()
                    .name("Updated Event").eventDate(LocalDate.of(2026, 7, 15))
                    .location("New Location").organizer("PRG")
                    .coordinators(new LinkedHashSet<>(List.of(missingCoordinator)))
                    .build();

            when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
            when(members.findByIds(any(Collection.class))).thenReturn(Map.of());

            // When & Then
            assertThatThrownBy(() -> service.updateEvent(eventId, command))
                    .isInstanceOf(CoordinatorNotFoundException.class);
            verify(eventRepository, never()).save(any(Event.class));
        }

        @Test
        @DisplayName("should not validate coordinators when coordinator list is empty on create")
        void shouldSkipValidationWhenNoCoordinatorsOnCreate() {
            // Given
            Event.CreateEvent command = EventCreateEventBuilder.builder()
                    .name("Simple Race 2026")
                    .eventDate(LocalDate.of(2026, 11, 1))
                    .location("City Center")
                    .organizer("PRG")
                    .build();

            Event event = Event.create(command);
            when(eventRepository.save(any(Event.class))).thenReturn(event);

            // When — no exception expected, members.findByIds should not be called
            service.createEvent(command);

            // Then
            verify(members, never()).findByIds(any());
            verify(eventRepository).save(any(Event.class));
        }
    }

    private MemberDto aCoordinatorDto(MemberId memberId) {
        return new MemberDto(memberId.value(), "Test", "Coordinator", "coordinator@example.com", null, LocalDateTime.now(), null);
    }


    @Nested
    @DisplayName("event tags")
    class EventTags {

        private final TagId ownTag = TagId.generate();
        private final TagId foreignTag = TagId.generate();

        private Event activeEvent() {
            return com.klabis.events.EventTestDataBuilder.anEvent().buildPublished();
        }

        @Test
        @DisplayName("changeEventTags() delegates to the tagging component for an ACTIVE event")
        void shouldChangeTagsOfActiveEvent() {
            Event event = activeEvent();
            when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));

            service.changeEventTags(event.getId(), Set.of(ownTag));

            verify(taggingPort).changeTags(new TaggableRef(TaggableType.EVENT, event.getId().value()), Set.of(ownTag));
        }

        @Test
        @DisplayName("changeEventTags() refuses an event that is not ACTIVE")
        void shouldRefuseNonActiveEvent() {
            Event draft = com.klabis.events.EventTestDataBuilder.anEvent().build();
            when(eventRepository.findById(draft.getId())).thenReturn(Optional.of(draft));

            assertThatThrownBy(() -> service.changeEventTags(draft.getId(), Set.of(ownTag)))
                    .isInstanceOf(EventTagsNotChangeableException.class);
            verify(taggingPort, never()).changeTags(any(), any());
        }

        @Test
        @DisplayName("changeEventTags() fails for an unknown event")
        void shouldFailForUnknownEvent() {
            EventId unknown = new EventId(UUID.randomUUID());
            when(eventRepository.findById(unknown)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.changeEventTags(unknown, Set.of()))
                    .isInstanceOf(EventNotFoundException.class);
        }

        @Test
        @DisplayName("assignedTagSelection() delegates to the tagging port for the event")
        void shouldReturnAttachedAssignableTags() {
            Event event = activeEvent();
            when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));
            when(taggingPort.assignedSelection(new TaggableRef(TaggableType.EVENT, event.getId().value())))
                    .thenReturn(Set.of(ownTag));

            assertThat(service.assignedTagSelection(event.getId())).containsExactly(ownTag);
        }
    }
}
