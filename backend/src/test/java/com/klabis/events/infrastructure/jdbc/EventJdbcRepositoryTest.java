package com.klabis.events.infrastructure.jdbc;

import com.klabis.common.domain.Money;
import com.klabis.common.mvc.etag.EntityTag;
import com.klabis.CleanupTestData;
import com.klabis.events.EventAssert;
import com.klabis.events.EventCategory;
import com.klabis.events.EventCategoryId;
import com.klabis.events.EventCapacityReached;
import com.klabis.events.EventCategoryUpdate;
import com.klabis.events.EventId;
import com.klabis.events.EventTypeId;
import com.klabis.events.domain.*;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.Repository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.context.jdbc.Sql;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Currency;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static com.klabis.events.EventTestDataBuilder.register;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for Event aggregate with Spring Data JDBC.
 * <p>
 * Tests cover:
 * - CRUD operations (save, findById)
 * - Event with all fields (including optional websiteUrl, coordinatorId)
 * - Event with registrations (aggregate persistence)
 * - Pagination (findAll with Pageable)
 * - Filtering by status
 * - Filtering by organizer
 * - Filtering by date range (from/to)
 * - Filtering active events with date before via EventFilter (for auto-completion scheduler)
 * - Optimistic locking
 * - Unique constraint on (event_id, member_id) in registrations
 */
@DisplayName("Event JDBC Repository Tests")
@DataJdbcTest(includeFilters = @ComponentScan.Filter(
        type = FilterType.ANNOTATION,
        value = {Repository.class}))
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@RecordApplicationEvents
@CleanupTestData
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = {
        "DELETE FROM calendar.calendar_items",
        "DELETE FROM events.events",
        "DELETE FROM events.event_types",
        "INSERT INTO members.members (id, registration_number, first_name, last_name, date_of_birth, nationality, gender, email, phone, street, city, postal_code, country, is_active, created_at, created_by, modified_at, modified_by, version) VALUES ('11111111-1111-1111-1111-111111111111', 'TEST001', 'Test', 'Member1', '2000-01-01', 'CZ', 'MALE', 'test1@example.com', '+420111111111', 'Street 1', 'City 1', '11000', 'CZ', true, CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, 'test', 0)",
        "INSERT INTO members.members (id, registration_number, first_name, last_name, date_of_birth, nationality, gender, email, phone, street, city, postal_code, country, is_active, created_at, created_by, modified_at, modified_by, version) VALUES ('22222222-2222-2222-2222-222222222222', 'TEST002', 'Test', 'Member2', '2000-01-01', 'CZ', 'MALE', 'test2@example.com', '+420111111112', 'Street 2', 'City 2', '11000', 'CZ', true, CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, 'test', 0)",
        "INSERT INTO members.members (id, registration_number, first_name, last_name, date_of_birth, nationality, gender, email, phone, street, city, postal_code, country, is_active, created_at, created_by, modified_at, modified_by, version) VALUES ('33333333-3333-3333-3333-333333333333', 'TEST003', 'Test', 'Member3', '2000-01-01', 'CZ', 'MALE', 'test3@example.com', '+420111111113', 'Street 3', 'City 3', '11000', 'CZ', true, CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, 'test', 0)"
})
class EventJdbcRepositoryTest {

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private EventTypeRepository eventTypeRepository;

    @Autowired
    private ApplicationEvents applicationEvents;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * Fixed test member IDs for foreign key constraints.
     * These are inserted via class-level @Sql annotation.
     */
    private static final UUID TEST_MEMBER_1_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID TEST_MEMBER_2_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID TEST_MEMBER_3_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    @BeforeEach
    void setUp() {
        // Each test runs in a transaction that is rolled back after completion,
        // ensuring test isolation without manual cleanup
    }

    @Nested
    @DisplayName("save() and findById() - round-trip with all fields")
    class SaveAndFindByIdWithAllFields {

        @Test
        @DisplayName("should save and find event with all required fields")
        void shouldSaveAndFindEventWithAllRequiredFields() {
            // Given
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("City Orienteering Championship")
                    .eventDate(LocalDate.of(2026, 6, 15))
                    .location("Prague City Center")
                    .organizer("Prague OC")
                    .build());

            // When
            Event savedEvent = eventRepository.save(event);
            Optional<Event> foundEvent = eventRepository.findById(savedEvent.getId());

            // Then
            assertThat(foundEvent).isPresent();
            Event retrieved = foundEvent.get();
            EventAssert.assertThat(retrieved)
                    .hasId(savedEvent.getId())
                    .hasName("City Orienteering Championship")
                    .hasDate(LocalDate.of(2026, 6, 15))
                    .hasLocation("Prague City Center")
                    .hasOrganizer("Prague OC")
                    .hasWebsiteUrl(null)
                    .hasStatus(EventStatus.DRAFT);
        }

        @Test
        @DisplayName("should round-trip member info")
        void shouldRoundTripMemberInfo() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Info Race")
                    .eventDate(LocalDate.of(2026, 6, 15))
                    .organizer("OOB")
                    .memberInfo("Sraz v 8:00 u nádraží")
                    .build());

            Event saved = eventRepository.save(event);

            assertThat(eventRepository.findById(saved.getId()).orElseThrow().getMemberInfo())
                    .contains("Sraz v 8:00 u nádraží");
        }

        @Test
        @DisplayName("should save and find event with all fields including optional")
        void shouldSaveAndFindEventWithAllFieldsIncludingOptional() {
            // Given
            String websiteUrl = "https://example.com/event";
            MemberId coordinatorId = new MemberId(TEST_MEMBER_1_ID);

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Forest Sprint Race")
                    .eventDate(LocalDate.of(2026, 7, 20))
                    .location("Brno Forest")
                    .organizer("Brno OC")
                    .websiteUrl(websiteUrl)
                    .coordinators(new LinkedHashSet<>(List.of(coordinatorId)))
                    .build());

            // When
            Event savedEvent = eventRepository.save(event);
            Optional<Event> foundEvent = eventRepository.findById(savedEvent.getId());

            // Then
            assertThat(foundEvent).isPresent();
            Event retrieved = foundEvent.get();
            assertThat(retrieved.getId()).isEqualTo(savedEvent.getId());
            assertThat(retrieved.getName()).isEqualTo("Forest Sprint Race");
            assertThat(retrieved.getEventDate()).isEqualTo(LocalDate.of(2026, 7, 20));
            assertThat(retrieved.getLocation()).isEqualTo("Brno Forest");
            assertThat(retrieved.getOrganizer()).isEqualTo("Brno OC");
            assertThat(retrieved.getWebsiteUrl()).isNotNull();
            assertThat(retrieved.getWebsiteUrl().value()).isEqualTo("https://example.com/event");
            assertThat(retrieved.getCoordinators()).containsExactly(coordinatorId);
            assertThat(retrieved.getStatus()).isEqualTo(EventStatus.DRAFT);
        }

        @Test
        @DisplayName("should persist and load eventTypeId (round-trip)")
        void shouldPersistAndLoadEventTypeId() {
            // Given — create an EventType to use as FK target
            EventType eventType = eventTypeRepository.save(
                    EventType.create(
                            new EventType.CreateEventType("Trénink", "#00ff00", 1, null), 1));
            EventTypeId expectedTypeId = eventType.getId();

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Typed Event")
                    .eventDate(LocalDate.of(2026, 8, 10))
                    .location("Forest")
                    .organizer("OOB")
                    .eventTypeId(expectedTypeId)
                    .build());

            // When
            Event saved = eventRepository.save(event);
            Optional<Event> loaded = eventRepository.findById(saved.getId());

            // Then
            assertThat(loaded).isPresent();
            EventAssert.assertThat(loaded.get()).hasEventTypeId(expectedTypeId);
        }

        @Test
        @DisplayName("should persist and load event with no eventTypeId (null round-trip)")
        void shouldPersistAndLoadEventWithNoEventTypeId() {
            // Given
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Untyped Event")
                    .eventDate(LocalDate.of(2026, 9, 5))
                    .location("City")
                    .organizer("OOB")
                    .build());

            // When
            Event saved = eventRepository.save(event);
            Optional<Event> loaded = eventRepository.findById(saved.getId());

            // Then
            assertThat(loaded).isPresent();
            EventAssert.assertThat(loaded.get()).hasEventTypeId(null);
        }

        @Test
        @DisplayName("should return empty when event not found")
        void shouldReturnEmptyWhenEventNotFound() {
            // Given
            EventId nonExistentId = new EventId(UUID.randomUUID());

            // When
            Optional<Event> foundEvent = eventRepository.findById(nonExistentId);

            // Then
            assertThat(foundEvent).isEmpty();
        }
    }

    @Nested
    @DisplayName("capacity reached events")
    class CapacityReachedEvents {

        @Test
        @DisplayName("a load-change-save cycle publishes one event per flipped kind, and none when nothing flips")
        void publishesOnePerFlippedKind() {
            Event created = Event.create(EventCreateEventBuilder.builder()
                    .name("Capacity Event").eventDate(LocalDate.now().plusDays(60)).organizer("OOB")
                    .coordinators(new LinkedHashSet<>(List.of(new MemberId(TEST_MEMBER_3_ID))))
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS,
                            Capacity.limited(1, Substitutes.none())))
                    .sharedAccommodationEnabled(true)
                    .accommodationCapacity(Capacity.limited(1, Substitutes.none()))
                    .build());
            created.publish();
            EventId id = eventRepository.save(created).getId();
            applicationEvents.clear();

            Event loaded = eventRepository.findById(id).orElseThrow();
            loaded.registerMember(new MemberId(TEST_MEMBER_1_ID), EventRegisterCommandBuilder.builder()
                    .siCardNumber("123456").transport(new com.klabis.events.domain.TransportChoice.WantsTransport()).wantsSharedAccommodation(true).build());
            eventRepository.save(loaded);

            assertThat(applicationEvents.stream(EventCapacityReached.class).toList())
                    .extracting(EventCapacityReached::kind)
                    .containsExactlyInAnyOrder(EventCapacityReached.Kind.TRANSPORT,
                            EventCapacityReached.Kind.ACCOMMODATION);
            assertThat(applicationEvents.stream(EventCapacityReached.class).toList())
                    .allSatisfy(e -> assertThat(e.coordinators()).containsExactly(new MemberId(TEST_MEMBER_3_ID)));

            applicationEvents.clear();
            Event reloaded = eventRepository.findById(id).orElseThrow();
            reloaded.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(reloaded)).name("Renamed").build());
            eventRepository.save(reloaded);

            assertThat(applicationEvents.stream(EventCapacityReached.class)).isEmpty();
        }
    }

    @Nested
    @DisplayName("save() and findById() - event with registrations")
    class SaveAndFindEventWithRegistrations {

        @Test
        @DisplayName("should save and find event with registrations (aggregate persistence)")
        void shouldSaveAndFindEventWithRegistrations() {
            // Given
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event with Registrations")
                    .eventDate(LocalDate.now().plusDays(60))
                    .location("Test Location")
                    .organizer("Test OC")
                    .build());
            event.publish();

            MemberId member1Id = new MemberId(TEST_MEMBER_1_ID);
            MemberId member2Id = new MemberId(TEST_MEMBER_2_ID);
            SiCardNumber siCard1 = new SiCardNumber("123456");
            SiCardNumber siCard2 = new SiCardNumber("789012");

            register(event, member1Id, siCard1, null);
            register(event, member2Id, siCard2, null);

            // When
            Event savedEvent = eventRepository.save(event);
            Optional<Event> foundEvent = eventRepository.findById(savedEvent.getId());

            // Then
            assertThat(foundEvent).isPresent();
            Event retrieved = foundEvent.get();
            assertThat(retrieved.getRegistrations()).hasSize(2);
            assertThat(retrieved.getRegistrations())
                    .extracting(EventRegistration::memberId)
                    .containsExactlyInAnyOrder(member1Id, member2Id);
            assertThat(retrieved.getRegistrations())
                    .extracting(EventRegistration::siCardNumber)
                    .containsExactlyInAnyOrder(siCard1, siCard2);
        }
    }

    @Nested
    @DisplayName("save() and findById() - registration notes")
    class SaveAndFindRegistrationNotes {

        @Test
        @DisplayName("should persist and reload both notes, and null notes stay null")
        void shouldRoundTripNotes() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Notes Event")
                    .eventDate(LocalDate.now().plusDays(60))
                    .location("Test Location")
                    .organizer("Test OC")
                    .build());
            event.publish();
            MemberId withNotes = new MemberId(TEST_MEMBER_1_ID);
            MemberId withoutNotes = new MemberId(TEST_MEMBER_2_ID);
            event.registerMember(withNotes, EventRegisterCommandBuilder.builder().siCardNumber("123456").internalNote(RegistrationNote.ofNullable("internal")).orisNote(RegistrationNote.ofNullable("oris")).build());
            register(event, withoutNotes, new SiCardNumber("789012"), null);

            Event saved = eventRepository.save(event);
            Event retrieved = eventRepository.findById(saved.getId()).orElseThrow();

            EventRegistration noted = retrieved.findRegistration(withNotes).orElseThrow();
            assertThat(noted.internalNote()).isEqualTo(RegistrationNote.ofNullable("internal"));
            assertThat(noted.orisNote()).isEqualTo(RegistrationNote.ofNullable("oris"));
            EventRegistration plain = retrieved.findRegistration(withoutNotes).orElseThrow();
            assertThat(plain.internalNote()).isNull();
            assertThat(plain.orisNote()).isNull();
        }

        @Test
        @DisplayName("should persist and reload the missing-in-ORIS mark")
        void shouldRoundTripMissingInOrisMark() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Mark Event")
                    .eventDate(LocalDate.now().plusDays(60))
                    .location("Test Location")
                    .organizer("Test OC")
                    .build());
            event.publish();
            MemberId marked = new MemberId(TEST_MEMBER_1_ID);
            MemberId plain = new MemberId(TEST_MEMBER_2_ID);
            register(event, marked, new SiCardNumber("123456"), null);
            register(event, plain, new SiCardNumber("789012"), null);
            event.markRegistrationMissingInOris(marked);

            Event retrieved = eventRepository.findById(eventRepository.save(event).getId()).orElseThrow();

            assertThat(retrieved.findRegistration(marked).orElseThrow().missingInOris()).isTrue();
            assertThat(retrieved.findRegistration(plain).orElseThrow().missingInOris()).isFalse();
        }

        @Test
        @DisplayName("should persist and reload the excuse and drop it once withdrawn")
        void shouldRoundTripExcuse() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Excuse Event")
                    .eventDate(LocalDate.now().plusDays(60))
                    .registrationDeadlines(RegistrationDeadlines.single(LocalDate.now().plusDays(10)))
                    .location("Test Location")
                    .organizer("Test OC")
                    .build());
            event.publish();
            MemberId excused = new MemberId(TEST_MEMBER_1_ID);
            MemberId plain = new MemberId(TEST_MEMBER_2_ID);
            register(event, excused, new SiCardNumber("123456"), null);
            register(event, plain, new SiCardNumber("789012"), null);
            LocalDate afterDeadline = LocalDate.now().plusDays(20);
            event.excuseRegistration(excused, ExcuseReason.of("Nemoc"), afterDeadline);

            Event retrieved = eventRepository.findById(eventRepository.save(event).getId()).orElseThrow();

            Excuse excuse = retrieved.findRegistration(excused).orElseThrow().excuse();
            assertThat(excuse.reason()).isEqualTo(ExcuseReason.of("Nemoc"));
            assertThat(excuse.excusedAt()).isNotNull();
            assertThat(retrieved.findRegistration(plain).orElseThrow().excuse()).isNull();
            assertThat(retrieved.findRegistration(excused).orElseThrow().present()).isFalse();

            retrieved.withdrawExcuse(excused, afterDeadline);
            Event withdrawn = eventRepository.findById(eventRepository.save(retrieved).getId()).orElseThrow();
            assertThat(withdrawn.findRegistration(excused).orElseThrow().excuse()).isNull();
        }

        @Test
        @DisplayName("should persist and reload a registration without SI number and the rental request")
        void shouldRoundTripAbsentSiNumberAndRental() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Rental Event")
                    .eventDate(LocalDate.now().plusDays(60))
                    .location("Test Location")
                    .organizer("Test OC")
                    .build());
            event.publish();
            MemberId renting = new MemberId(TEST_MEMBER_1_ID);
            MemberId owning = new MemberId(TEST_MEMBER_2_ID);
            event.registerMember(renting, EventRegisterCommandBuilder.builder().wantsToRentSi(true).build());
            register(event, owning, new SiCardNumber("789012"), null);

            Event saved = eventRepository.save(event);
            Event retrieved = eventRepository.findById(saved.getId()).orElseThrow();

            EventRegistration rented = retrieved.findRegistration(renting).orElseThrow();
            assertThat(rented.siCardNumber()).isNull();
            assertThat(rented.wantsToRentSi()).isTrue();
            EventRegistration own = retrieved.findRegistration(owning).orElseThrow();
            assertThat(own.siCardNumber()).isEqualTo(new SiCardNumber("789012"));
            assertThat(own.wantsToRentSi()).isFalse();
        }
    }

    @Nested
    @DisplayName("findAll() - pagination")
    class FindAllWithPagination {

        @Test
        @DisplayName("should return paginated events")
        void shouldReturnPaginatedEvents() {
            // Given - create 5 events
            String[] organizers = {"OOB", "PRG", "BRN", "OST", "LIB"};
            for (int i = 0; i < 5; i++) {
                Event event = Event.create(EventCreateEventBuilder.builder()
                        .name("Event " + (i + 1))
                        .eventDate(LocalDate.of(2026, 6, i + 1))
                        .location("Location " + (i + 1))
                        .organizer(organizers[i])
                        .build());
                eventRepository.save(event);
            }

            Pageable pageable = PageRequest.of(0, 2);

            // When
            Page<Event> page = eventRepository.findAll(EventFilter.all(), pageable);

            // Then
            assertThat(page.getContent()).hasSize(2);
            assertThat(page.getTotalElements()).isEqualTo(5);
            assertThat(page.getTotalPages()).isEqualTo(3);
            assertThat(page.getNumber()).isEqualTo(0);
        }

        @Test
        @DisplayName("should sort by domain property names")
        void shouldSortByDomainPropertyNames() {
            int[] deadlineDays = {1, 3, 2};
            for (int i = 0; i < 3; i++) {
                eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                        .name("Event " + i)
                        .eventDate(LocalDate.of(2026, 6, 10 - i))
                        .registrationDeadlines(RegistrationDeadlines.single(LocalDate.of(2026, 5, deadlineDays[i])))
                        .location("Location").organizer("OOB").build()));
            }

            Page<Event> byDate = eventRepository.findAll(EventFilter.all(),
                    PageRequest.of(0, 10, Sort.by("eventDate")));
            Page<Event> byDeadlineDesc = eventRepository.findAll(EventFilter.all(),
                    PageRequest.of(0, 10, Sort.by("registrationDeadline").descending()));

            assertThat(byDate.getContent()).extracting(Event::getName).containsExactly("Event 2", "Event 1", "Event 0");
            assertThat(byDeadlineDesc.getContent()).extracting(Event::getName).containsExactly("Event 1", "Event 2", "Event 0");
        }

        @Test
        @DisplayName("should return empty page when no events exist")
        void shouldReturnEmptyPageWhenNoEventsExist() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);

            // When
            Page<Event> page = eventRepository.findAll(EventFilter.all(), pageable);

            // Then
            assertThat(page.getContent()).isEmpty();
            assertThat(page.getTotalElements()).isZero();
        }
    }

    @Nested
    @DisplayName("Filter by status")
    class FilterByStatus {

        @Test
        @DisplayName("should filter events by status")
        void shouldFilterEventsByStatus() {
            // Given
            Event draftEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Draft Event").eventDate(LocalDate.of(2026, 6, 10))
                    .location("Location A").organizer("OOB").build());
            eventRepository.save(draftEvent);

            Event activeEvent1 = Event.create(EventCreateEventBuilder.builder()
                    .name("Active Event 1").eventDate(LocalDate.of(2026, 6, 11))
                    .location("Location B").organizer("PRG").build());
            activeEvent1.publish();
            eventRepository.save(activeEvent1);

            Event activeEvent2 = Event.create(EventCreateEventBuilder.builder()
                    .name("Active Event 2").eventDate(LocalDate.of(2026, 6, 12))
                    .location("Location C").organizer("BRN").build());
            activeEvent2.publish();
            eventRepository.save(activeEvent2);

            Pageable pageable = PageRequest.of(0, 10);

            // When
            Page<Event> activePage = eventRepository.findAll(EventFilter.byStatus(EventStatus.ACTIVE), pageable);
            Page<Event> draftPage = eventRepository.findAll(EventFilter.byStatus(EventStatus.DRAFT), pageable);

            // Then
            assertThat(activePage.getContent()).hasSize(2);
            assertThat(activePage.getContent())
                    .extracting(Event::getName)
                    .containsExactlyInAnyOrder("Active Event 1", "Active Event 2");

            assertThat(draftPage.getContent()).hasSize(1);
            assertThat(draftPage.getContent().get(0).getName()).isEqualTo("Draft Event");
        }

        @Test
        @DisplayName("should return empty page when filter allows no status")
        void shouldReturnEmptyPageWhenFilterAllowsNoStatus() {
            // Given
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Draft Event").eventDate(LocalDate.of(2026, 6, 10))
                    .location("Location A").organizer("OOB").build()));

            // When
            Page<Event> page = eventRepository.findAll(EventFilter.byStatus(), PageRequest.of(0, 10));

            // Then
            assertThat(page.getContent()).isEmpty();
            assertThat(page.getTotalElements()).isZero();
        }
    }

    @Nested
    @DisplayName("Filter by organizer")
    class FilterByOrganizer {

        @Test
        @DisplayName("should filter events by organizer")
        void shouldFilterEventsByOrganizer() {
            // Given
            Event event1 = Event.create(EventCreateEventBuilder.builder()
                    .name("Event 1").eventDate(LocalDate.of(2026, 6, 10))
                    .location("Location A").organizer("Prague OC").build());
            eventRepository.save(event1);

            Event event2 = Event.create(EventCreateEventBuilder.builder()
                    .name("Event 2").eventDate(LocalDate.of(2026, 6, 11))
                    .location("Location B").organizer("Prague OC").build());
            eventRepository.save(event2);

            Event event3 = Event.create(EventCreateEventBuilder.builder()
                    .name("Event 3").eventDate(LocalDate.of(2026, 6, 12))
                    .location("Location C").organizer("Brno OC").build());
            eventRepository.save(event3);

            Pageable pageable = PageRequest.of(0, 10);

            // When
            Page<Event> praguePage = eventRepository.findAll(EventFilter.byOrganizer("Prague OC"), pageable);
            Page<Event> brnoPage = eventRepository.findAll(EventFilter.byOrganizer("Brno OC"), pageable);

            // Then
            assertThat(praguePage.getContent()).hasSize(2);
            assertThat(praguePage.getContent())
                    .extracting(Event::getName)
                    .containsExactlyInAnyOrder("Event 1", "Event 2");

            assertThat(brnoPage.getContent()).hasSize(1);
            assertThat(brnoPage.getContent().get(0).getName()).isEqualTo("Event 3");
        }
    }

    @Nested
    @DisplayName("Filter by date range")
    class FilterByDateRange {

        @Test
        @DisplayName("should filter events by date range (from and to)")
        void shouldFilterEventsByDateRange() {
            // Given
            Event event1 = Event.create(EventCreateEventBuilder.builder()
                    .name("Event 1").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location A").organizer("OOB").build());
            eventRepository.save(event1);

            Event event2 = Event.create(EventCreateEventBuilder.builder()
                    .name("Event 2").eventDate(LocalDate.of(2026, 6, 15))
                    .location("Location B").organizer("PRG").build());
            eventRepository.save(event2);

            Event event3 = Event.create(EventCreateEventBuilder.builder()
                    .name("Event 3").eventDate(LocalDate.of(2026, 6, 30))
                    .location("Location C").organizer("BRN").build());
            eventRepository.save(event3);

            Pageable pageable = PageRequest.of(0, 10);

            // When
            Page<Event> rangePage = eventRepository.findAll(
                    EventFilter.byDateRange(LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 20)),
                    pageable
            );

            // Then
            assertThat(rangePage.getContent()).hasSize(1);
            assertThat(rangePage.getContent().get(0).getName()).isEqualTo("Event 2");
        }

        @Test
        @DisplayName("should include events on boundary dates")
        void shouldIncludeEventsOnBoundaryDates() {
            // Given
            Event event1 = Event.create(EventCreateEventBuilder.builder()
                    .name("Event on start date").eventDate(LocalDate.of(2026, 6, 1))
                    .location("Location A").organizer("OOB").build());
            eventRepository.save(event1);

            Event event2 = Event.create(EventCreateEventBuilder.builder()
                    .name("Event on end date").eventDate(LocalDate.of(2026, 6, 30))
                    .location("Location B").organizer("PRG").build());
            eventRepository.save(event2);

            Pageable pageable = PageRequest.of(0, 10);

            // When
            Page<Event> rangePage = eventRepository.findAll(
                    EventFilter.byDateRange(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30)),
                    pageable
            );

            // Then
            assertThat(rangePage.getContent()).hasSize(2);
            assertThat(rangePage.getContent())
                    .extracting(Event::getName)
                    .containsExactlyInAnyOrder("Event on start date", "Event on end date");
        }
    }

    @Nested
    @DisplayName("activeEventsWithDateBefore() filter — for auto-completion scheduler")
    class ActiveEventsWithDateBeforeFilter {

        @Test
        @DisplayName("should find active events with date before specified date")
        void shouldFindActiveEventsWithDateBefore() {
            // Given
            Event activeEvent1 = Event.create(EventCreateEventBuilder.builder()
                    .name("Active Event 1").eventDate(LocalDate.of(2026, 1, 10))
                    .location("Location A").organizer("OOB").build());
            activeEvent1.publish();
            eventRepository.save(activeEvent1);

            Event activeEvent2 = Event.create(EventCreateEventBuilder.builder()
                    .name("Active Event 2").eventDate(LocalDate.of(2026, 1, 15))
                    .location("Location B").organizer("PRG").build());
            activeEvent2.publish();
            eventRepository.save(activeEvent2);

            Event futureEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Future Active Event").eventDate(LocalDate.of(2026, 2, 20))
                    .location("Location C").organizer("BRN").build());
            futureEvent.publish();
            eventRepository.save(futureEvent);

            Event draftEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Draft Event").eventDate(LocalDate.of(2026, 1, 12))
                    .location("Location D").organizer("OST").build());
            eventRepository.save(draftEvent);

            // When
            var pastEvents = eventRepository.findAll(
                    EventFilter.activeEventsWithDateBefore(LocalDate.of(2026, 1, 20)),
                    Pageable.unpaged()
            ).getContent();

            // Then
            assertThat(pastEvents).hasSize(2);
            assertThat(pastEvents)
                    .extracting(Event::getName)
                    .containsExactlyInAnyOrder("Active Event 1", "Active Event 2");
        }
    }

    @Nested
    @DisplayName("Fingerprint of the edit forms after save and load")
    class FingerprintAfterReload {

        private static EventCreateEventBuilder anEvent() {
            return EventCreateEventBuilder.builder()
                    .name("Race")
                    .eventDate(LocalDate.now().plusDays(30))
                    .organizer("ZBM");
        }

        static Stream<Arguments> eventForms() {
            return Stream.of(
                    argumentSet("fully filled", anEvent()
                            .location("Forest")
                            .websiteUrl("https://race.example")
                            .coordinators(new LinkedHashSet<>(List.of(
                                    new MemberId(TEST_MEMBER_1_ID), new MemberId(TEST_MEMBER_2_ID))))
                            .registrationDeadlines(RegistrationDeadlines.single(LocalDate.now().plusDays(10)))
                            .categories(List.of(EventCategory.create("H21", Money.ofCzk(new BigDecimal("100.00"))),
                                    EventCategory.create("D21"), EventCategory.create("H35")))
                            .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS,
                                    Capacity.limited(30, Substitutes.limited(3))))
                            .sharedAccommodationEnabled(true)
                            .accommodationCapacity(Capacity.limited(20, Substitutes.unlimited()))
                            .siPolicy(new SiPolicy(SiUsage.NOT_USED, true))
                            .memberInfo("Bring a map")
                            .baseEntryFee(Money.ofCzk(new BigDecimal("150.50")))
                            .build()),
                    argumentSet("blank and missing values", anEvent()
                            .location("")
                            .memberInfo("   ")
                            .coordinators(new LinkedHashSet<>())
                            .registrationDeadlines(null)
                            .categories(null)
                            .transportOffer(null)
                            .sharedAccommodationEnabled(null)
                            .build()));
        }

        @ParameterizedTest
        @MethodSource("eventForms")
        @DisplayName("of the event edit form is the same")
        void eventFormIsStable(Event.CreateEvent command) {
            Event event = Event.create(command);
            EntityTag opened = EntityTag.fingerprintOf(Event.UpdateEvent.from(event));

            eventRepository.save(event);

            Event loaded = eventRepository.findById(event.getId()).orElseThrow();
            assertThat(EntityTag.fingerprintOf(Event.UpdateEvent.from(loaded))).isEqualTo(opened);
        }

        @Test
        @DisplayName("of the registration edit form is the same, also with notes which get trimmed or dropped")
        void registrationFormIsStable() {
            MemberId member = new MemberId(TEST_MEMBER_1_ID);
            Event event = Event.create(anEvent()
                    .sharedAccommodationEnabled(true)
                    .transportOffer(TransportOffer.of(TransportMode.CARPOOL))
                    .build());
            event.publish();
            event.registerMember(member, EventRegisterCommandBuilder.builder()
                    .siCardNumber("111111")
                    .transport(new TransportChoice.WantsTransport())
                    .internalNote(RegistrationNote.ofNullable("  first note  "))
                    .orisNote(RegistrationNote.ofNullable("   "))
                    .build());
            EntityTag opened = registrationTag(event, member);

            eventRepository.save(event);

            Event loaded = eventRepository.findById(event.getId()).orElseThrow();
            assertThat(registrationTag(loaded, member)).isEqualTo(opened);
        }

        private static EntityTag registrationTag(Event event, MemberId member) {
            return EntityTag.fingerprintOf(Event.EditRegistrationCommand.from(event, member).orElseThrow());
        }
    }

    @Nested
    @DisplayName("Optimistic locking")
    class OptimisticLocking {

        @Test
        @DisplayName("should refuse saving an outdated copy of an event")
        void shouldRefuseSavingOutdatedCopy() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .build());
            event.publish();
            EventId eventId = eventRepository.save(event).getId();
            Event current = eventRepository.findById(eventId).orElseThrow();
            Event outdated = eventRepository.findById(eventId).orElseThrow();
            register(current, new MemberId(TEST_MEMBER_1_ID), new SiCardNumber("111111"), null);
            eventRepository.save(current);

            register(outdated, new MemberId(TEST_MEMBER_2_ID), new SiCardNumber("222222"), null);

            assertThatThrownBy(() -> eventRepository.save(outdated))
                    .isInstanceOf(OptimisticLockingFailureException.class);
        }
    }

    @Nested
    @DisplayName("Unique key on (event_id, member_id)")
    class UniqueKeyEventMember {

        @Test
        @DisplayName("should reject a second registration row of the same member for the event")
        void shouldRejectSecondRegistrationRowOfSameMember() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Test Event")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .build());
            event.publish();
            register(event, new MemberId(TEST_MEMBER_1_ID), new SiCardNumber("111111"), null);
            EventId eventId = eventRepository.save(event).getId();

            assertThatThrownBy(() -> jdbcTemplate.update(
                    "INSERT INTO events.event_registrations (id, event_id, member_id) VALUES (?, ?, ?)",
                    UUID.randomUUID(), eventId.value(), TEST_MEMBER_1_ID))
                    .isInstanceOf(DuplicateKeyException.class)
                    .hasMessageContaining("uk_event_registrations_event_member");
        }
    }

    @Nested
    @DisplayName("Cancellation reason persistence")
    class CancellationReasonPersistence {

        @Test
        @DisplayName("should persist cancellation reason when event is cancelled with reason")
        void shouldPersistCancellationReason() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event To Cancel")
                    .eventDate(LocalDate.of(2026, 9, 10))
                    .location("Location")
                    .organizer("OOB")
                    .build());
            event.cancel(new Event.CancelEvent("Bad weather forecast"));

            Event saved = eventRepository.save(event);
            Event found = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(found.getStatus()).isEqualTo(EventStatus.CANCELLED);
            assertThat(found.getCancellationReason()).contains("Bad weather forecast");
        }

        @Test
        @DisplayName("should persist empty cancellation reason when event is cancelled without reason")
        void shouldPersistNoCancellationReason() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event To Cancel No Reason")
                    .eventDate(LocalDate.of(2026, 9, 11))
                    .location("Location")
                    .organizer("OOB")
                    .build());
            event.cancel();

            Event saved = eventRepository.save(event);
            Event found = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(found.getStatus()).isEqualTo(EventStatus.CANCELLED);
            assertThat(found.getCancellationReason()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Null location round-trip")
    class NullLocationRoundTrip {

        @Test
        @DisplayName("should save and reload event with null location")
        void shouldSaveAndReloadEventWithNullLocation() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event Without Location")
                    .eventDate(LocalDate.of(2026, 9, 20))
                    .location(null)
                    .organizer("OOB")
                    .build());

            Event saved = eventRepository.save(event);
            Optional<Event> found = eventRepository.findById(saved.getId());

            assertThat(found).isPresent();
            assertThat(found.get().getLocation()).isNull();
        }
    }

    @Nested
    @DisplayName("Fulltext filter — name and location matching")
    class FulltextFilter {

        @Test
        @DisplayName("should match event by partial name (case-insensitive)")
        void shouldMatchByPartialNameCaseInsensitive() {
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Podzimní Kolo Orientace")
                    .eventDate(LocalDate.of(2026, 10, 5))
                    .location("Praha")
                    .organizer("OOB")
                    .build()));
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Jarní závod")
                    .eventDate(LocalDate.of(2026, 4, 5))
                    .location("Brno")
                    .organizer("OOB")
                    .build()));
            Pageable pageable = PageRequest.of(0, 10);

            Page<Event> result = eventRepository.findAll(EventFilter.all().withFulltext("podzimni"), pageable);

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Podzimní Kolo Orientace");
        }

        @Test
        @DisplayName("should match event by partial location (case-insensitive)")
        void shouldMatchByPartialLocationCaseInsensitive() {
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Závod A")
                    .eventDate(LocalDate.of(2026, 10, 5))
                    .location("Jihlava centrum")
                    .organizer("OOB")
                    .build()));
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Závod B")
                    .eventDate(LocalDate.of(2026, 4, 5))
                    .location("Brno")
                    .organizer("OOB")
                    .build()));
            Pageable pageable = PageRequest.of(0, 10);

            Page<Event> result = eventRepository.findAll(EventFilter.all().withFulltext("JIHLAVA"), pageable);

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Závod A");
        }

        @Test
        @DisplayName("should match event by name without diacritics")
        void shouldMatchByNameWithoutDiacritics() {
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Šárka Open")
                    .eventDate(LocalDate.of(2026, 10, 5))
                    .location("Praha")
                    .organizer("OOB")
                    .build()));
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Jarní kolo")
                    .eventDate(LocalDate.of(2026, 4, 5))
                    .location("Brno")
                    .organizer("OOB")
                    .build()));
            Pageable pageable = PageRequest.of(0, 10);

            Page<Event> result = eventRepository.findAll(EventFilter.all().withFulltext("sarka"), pageable);

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Šárka Open");
        }

        @Test
        @DisplayName("should match event by location without diacritics")
        void shouldMatchByLocationWithoutDiacritics() {
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Závod X")
                    .eventDate(LocalDate.of(2026, 10, 5))
                    .location("Černava les")
                    .organizer("OOB")
                    .build()));
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Závod Y")
                    .eventDate(LocalDate.of(2026, 4, 5))
                    .location("Brno")
                    .organizer("OOB")
                    .build()));
            Pageable pageable = PageRequest.of(0, 10);

            Page<Event> result = eventRepository.findAll(EventFilter.all().withFulltext("cernav"), pageable);

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Závod X");
        }

        @Test
        @DisplayName("should return all events when fulltext query is null")
        void shouldReturnAllEventsWhenFulltextQueryIsNull() {
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Event Alpha")
                    .eventDate(LocalDate.of(2026, 10, 5))
                    .location("Praha")
                    .organizer("OOB")
                    .build()));
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Event Beta")
                    .eventDate(LocalDate.of(2026, 4, 5))
                    .location("Brno")
                    .organizer("OOB")
                    .build()));
            Pageable pageable = PageRequest.of(0, 10);

            Page<Event> result = eventRepository.findAll(EventFilter.all(), pageable);

            assertThat(result.getContent()).hasSize(2);
        }

        @Test
        @DisplayName("should return empty when fulltext query matches nothing")
        void shouldReturnEmptyWhenNoMatch() {
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Závod v Praze")
                    .eventDate(LocalDate.of(2026, 10, 5))
                    .location("Praha")
                    .organizer("OOB")
                    .build()));
            Pageable pageable = PageRequest.of(0, 10);

            Page<Event> result = eventRepository.findAll(EventFilter.all().withFulltext("Ostrava"), pageable);

            assertThat(result.getContent()).isEmpty();
        }

        @Test
        @DisplayName("multi-word search excludes events missing any token")
        void shouldExcludeEventsWithMissingToken() {
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Podzimní kolo")
                    .eventDate(LocalDate.of(2026, 10, 5))
                    .location("Praha")
                    .organizer("OOB")
                    .build()));
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Podzimní závod")
                    .eventDate(LocalDate.of(2026, 10, 6))
                    .location("Brno")
                    .organizer("OOB")
                    .build()));
            Pageable pageable = PageRequest.of(0, 10);

            Page<Event> result = eventRepository.findAll(EventFilter.all().withFulltext("podzimni kolo"), pageable);

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Podzimní kolo");
        }

        @Test
        @DisplayName("token can match name in one event and location in another")
        void shouldMatchTokenInEitherNameOrLocation() {
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Praha Open")
                    .eventDate(LocalDate.of(2026, 10, 5))
                    .location("Letna")
                    .organizer("OOB")
                    .build()));
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Letni zavod")
                    .eventDate(LocalDate.of(2026, 7, 5))
                    .location("Praha")
                    .organizer("OOB")
                    .build()));
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Brno kolo")
                    .eventDate(LocalDate.of(2026, 5, 5))
                    .location("Brno")
                    .organizer("OOB")
                    .build()));
            Pageable pageable = PageRequest.of(0, 10);

            Page<Event> result = eventRepository.findAll(EventFilter.all().withFulltext("Praha"), pageable);

            assertThat(result.getContent()).hasSize(2);
            assertThat(result.getContent())
                    .extracting(Event::getName)
                    .containsExactlyInAnyOrder("Praha Open", "Letni zavod");
        }

        @Test
        @DisplayName("should match event even when location is null (only name is searched)")
        void shouldMatchByNameWhenLocationIsNull() {
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Čeřínek klasika")
                    .eventDate(LocalDate.of(2026, 10, 5))
                    .location(null)
                    .organizer("OOB")
                    .build()));
            Pageable pageable = PageRequest.of(0, 10);

            Page<Event> result = eventRepository.findAll(EventFilter.all().withFulltext("cerinek"), pageable);

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Čeřínek klasika");
        }
    }

    @Nested
    @DisplayName("Filter by registeredBy — member registration filter")
    class FilterByRegisteredBy {

        @Test
        @DisplayName("should return only event where member is registered, not the one without registration")
        void shouldReturnOnlyEventWithMatchingRegistration() {
            MemberId registeredMember = new MemberId(TEST_MEMBER_1_ID);
            MemberId otherMember = new MemberId(TEST_MEMBER_2_ID);

            Event eventWithRegistration = Event.create(EventCreateEventBuilder.builder()
                    .name("Event With Registration")
                    .eventDate(LocalDate.now().plusDays(60))
                    .location("Praha")
                    .organizer("OOB")
                    .build());
            eventWithRegistration.publish();
            register(eventWithRegistration, registeredMember, new SiCardNumber("111111"), null);
            eventRepository.save(eventWithRegistration);

            Event eventWithoutRegistration = Event.create(EventCreateEventBuilder.builder()
                    .name("Event Without Registration")
                    .eventDate(LocalDate.now().plusDays(61))
                    .location("Brno")
                    .organizer("PRG")
                    .build());
            eventWithoutRegistration.publish();
            register(eventWithoutRegistration, otherMember, new SiCardNumber("222222"), null);
            eventRepository.save(eventWithoutRegistration);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withRegisteredBy(registeredMember),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Event With Registration");
        }

        @Test
        @DisplayName("should return empty when member has no registrations")
        void shouldReturnEmptyWhenMemberHasNoRegistrations() {
            MemberId memberWithNoRegistrations = new MemberId(TEST_MEMBER_3_ID);

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Some Event")
                    .eventDate(LocalDate.now().plusDays(60))
                    .location("Praha")
                    .organizer("OOB")
                    .build());
            event.publish();
            register(event, new MemberId(TEST_MEMBER_1_ID), new SiCardNumber("111111"), null);
            eventRepository.save(event);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withRegisteredBy(memberWithNoRegistrations),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent()).isEmpty();
        }

        @Test
        @DisplayName("should include CANCELLED events with a matching registration")
        void shouldIncludeCancelledEventsWithMatchingRegistration() {
            MemberId member = new MemberId(TEST_MEMBER_1_ID);

            Event cancelledEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Cancelled Event")
                    .eventDate(LocalDate.now().plusDays(30))
                    .location("Ostrava")
                    .organizer("OOB")
                    .build());
            cancelledEvent.publish();
            register(cancelledEvent, member, new SiCardNumber("111111"), null);
            cancelledEvent.cancel();
            eventRepository.save(cancelledEvent);

            Event activeEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Active Event")
                    .eventDate(LocalDate.now().plusDays(120))
                    .location("Praha")
                    .organizer("PRG")
                    .build());
            activeEvent.publish();
            eventRepository.save(activeEvent);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withRegisteredBy(member),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Cancelled Event");
        }

        @Test
        @DisplayName("should include FINISHED events with a matching registration")
        void shouldIncludeFinishedEventsWithMatchingRegistration() {
            MemberId member = new MemberId(TEST_MEMBER_1_ID);

            // Register while ACTIVE (future date), then advance to FINISHED via persist + direct status transition
            Event finishedEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Finished Event")
                    .eventDate(LocalDate.now().plusDays(90))
                    .location("Liberec")
                    .organizer("OOB")
                    .build());
            finishedEvent.publish();
            register(finishedEvent, member, new SiCardNumber("111111"), null);
            eventRepository.save(finishedEvent);
            // Reload, finish, and re-save
            Event reload = eventRepository.findById(finishedEvent.getId()).orElseThrow();
            reload.finish();
            eventRepository.save(reload);

            Event draftEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Draft Event")
                    .eventDate(LocalDate.now().plusDays(60))
                    .location("Praha")
                    .organizer("PRG")
                    .build());
            eventRepository.save(draftEvent);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withRegisteredBy(member),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Finished Event");
        }

        @Test
        @DisplayName("should combine registeredBy with fulltext filter using AND semantics")
        void shouldCombineRegisteredByWithFulltext() {
            MemberId member = new MemberId(TEST_MEMBER_1_ID);

            Event matchingEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Praha Open")
                    .eventDate(LocalDate.now().plusDays(60))
                    .location("Praha")
                    .organizer("OOB")
                    .build());
            matchingEvent.publish();
            register(matchingEvent, member, new SiCardNumber("111111"), null);
            eventRepository.save(matchingEvent);

            Event registeredButNoMatch = Event.create(EventCreateEventBuilder.builder()
                    .name("Brno kolo")
                    .eventDate(LocalDate.now().plusDays(61))
                    .location("Brno")
                    .organizer("PRG")
                    .build());
            registeredButNoMatch.publish();
            register(registeredButNoMatch, member, new SiCardNumber("222222"), null);
            eventRepository.save(registeredButNoMatch);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withRegisteredBy(member).withFulltext("Praha"),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Praha Open");
        }
    }

    @Nested
    @DisplayName("Filter by cancelledVisibleTo — cancelled visibility rule")
    class FilterByCancelledVisibleTo {

        @Test
        @DisplayName("should return the member's cancelled event and every non-cancelled event, hiding others' cancelled ones")
        void shouldReturnOnlyOwnCancelledEventPlusNonCancelledEvents() {
            MemberId member = new MemberId(TEST_MEMBER_1_ID);

            Event ownCancelled = Event.create(EventCreateEventBuilder.builder()
                    .name("Own Cancelled")
                    .eventDate(LocalDate.now().plusDays(30))
                    .organizer("OOB")
                    .build());
            ownCancelled.publish();
            register(ownCancelled, member, new SiCardNumber("111111"), null);
            ownCancelled.cancel();
            eventRepository.save(ownCancelled);

            Event someoneElsesCancelled = Event.create(EventCreateEventBuilder.builder()
                    .name("Someone Elses Cancelled")
                    .eventDate(LocalDate.now().plusDays(31))
                    .organizer("OOB")
                    .build());
            someoneElsesCancelled.publish();
            register(someoneElsesCancelled, new MemberId(TEST_MEMBER_2_ID), new SiCardNumber("222222"), null);
            someoneElsesCancelled.cancel();
            eventRepository.save(someoneElsesCancelled);

            Event activeEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Active Event")
                    .eventDate(LocalDate.now().plusDays(32))
                    .organizer("OOB")
                    .build());
            activeEvent.publish();
            eventRepository.save(activeEvent);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withCancelledVisibleTo(member),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent())
                    .extracting(Event::getName)
                    .containsExactlyInAnyOrder("Own Cancelled", "Active Event");
        }

        @Test
        @DisplayName("should return the member's own cancelled event when also filtering by their registrations")
        void shouldReturnOwnCancelledEventWhenFilteringByRegisteredBy() {
            MemberId member = new MemberId(TEST_MEMBER_1_ID);

            Event ownCancelled = Event.create(EventCreateEventBuilder.builder()
                    .name("Own Cancelled")
                    .eventDate(LocalDate.now().plusDays(30))
                    .organizer("OOB")
                    .build());
            ownCancelled.publish();
            register(ownCancelled, member, new SiCardNumber("111111"), null);
            ownCancelled.cancel();
            eventRepository.save(ownCancelled);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withRegisteredBy(member).withCancelledVisibleTo(member),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent())
                    .extracting(Event::getName)
                    .containsExactly("Own Cancelled");
        }

        @Test
        @DisplayName("should count only the visible rows so the page total matches the content")
        void shouldCountOnlyVisibleRows() {
            MemberId member = new MemberId(TEST_MEMBER_1_ID);

            Event ownCancelled = Event.create(EventCreateEventBuilder.builder()
                    .name("Own Cancelled")
                    .eventDate(LocalDate.now().plusDays(30))
                    .organizer("OOB")
                    .build());
            ownCancelled.publish();
            register(ownCancelled, member, new SiCardNumber("111111"), null);
            ownCancelled.cancel();
            eventRepository.save(ownCancelled);

            Event someoneElsesCancelled = Event.create(EventCreateEventBuilder.builder()
                    .name("Someone Elses Cancelled")
                    .eventDate(LocalDate.now().plusDays(31))
                    .organizer("OOB")
                    .build());
            someoneElsesCancelled.publish();
            register(someoneElsesCancelled, new MemberId(TEST_MEMBER_2_ID), new SiCardNumber("222222"), null);
            someoneElsesCancelled.cancel();
            eventRepository.save(someoneElsesCancelled);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withCancelledVisibleTo(member),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getTotalElements()).isEqualTo(1);
            assertThat(result.getContent()).extracting(Event::getName).containsExactly("Own Cancelled");
        }

        @Test
        @DisplayName("should return no cancelled events when the member has none registered — empty id list branch")
        void shouldExcludeAllCancelledEventsWhenMemberHasNoCancelledRegistrations() {
            MemberId member = new MemberId(TEST_MEMBER_3_ID);

            Event cancelledEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Cancelled Event")
                    .eventDate(LocalDate.now().plusDays(30))
                    .organizer("OOB")
                    .build());
            cancelledEvent.publish();
            register(cancelledEvent, new MemberId(TEST_MEMBER_1_ID), new SiCardNumber("111111"), null);
            cancelledEvent.cancel();
            eventRepository.save(cancelledEvent);

            Event activeEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Active Event")
                    .eventDate(LocalDate.now().plusDays(31))
                    .organizer("OOB")
                    .build());
            activeEvent.publish();
            eventRepository.save(activeEvent);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withCancelledVisibleTo(member),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent()).extracting(Event::getName).containsExactly("Active Event");
        }

        @Test
        @DisplayName("should AND the visibility rule with the fulltext pre-filter")
        void shouldCombineWithFulltextPreFilter() {
            MemberId member = new MemberId(TEST_MEMBER_1_ID);

            Event ownCancelledMatching = Event.create(EventCreateEventBuilder.builder()
                    .name("Praha Cup")
                    .eventDate(LocalDate.now().plusDays(30))
                    .organizer("OOB")
                    .build());
            ownCancelledMatching.publish();
            register(ownCancelledMatching, member, new SiCardNumber("111111"), null);
            ownCancelledMatching.cancel();
            eventRepository.save(ownCancelledMatching);

            Event ownCancelledNotMatching = Event.create(EventCreateEventBuilder.builder()
                    .name("Brno Cup")
                    .eventDate(LocalDate.now().plusDays(31))
                    .organizer("OOB")
                    .build());
            ownCancelledNotMatching.publish();
            register(ownCancelledNotMatching, member, new SiCardNumber("222222"), null);
            ownCancelledNotMatching.cancel();
            eventRepository.save(ownCancelledNotMatching);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withFulltext("Praha").withCancelledVisibleTo(member),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent()).extracting(Event::getName).containsExactly("Praha Cup");
        }

        @Test
        @DisplayName("should AND the visibility disjunction with a non-empty status set — the disjunction must stay a nested group")
        void shouldAndVisibilityDisjunctionWithStatusSetOnOrganizer() {
            MemberId member = new MemberId(TEST_MEMBER_1_ID);

            Event orgACancelled = Event.create(EventCreateEventBuilder.builder()
                    .name("Org A Cancelled")
                    .eventDate(LocalDate.now().plusDays(30))
                    .organizer("OrgA")
                    .build());
            orgACancelled.publish();
            register(orgACancelled, member, new SiCardNumber("111111"), null);
            orgACancelled.cancel();
            eventRepository.save(orgACancelled);

            Event orgBCancelled = Event.create(EventCreateEventBuilder.builder()
                    .name("Org B Cancelled")
                    .eventDate(LocalDate.now().plusDays(31))
                    .organizer("OrgB")
                    .build());
            orgBCancelled.publish();
            register(orgBCancelled, member, new SiCardNumber("222222"), null);
            orgBCancelled.cancel();
            eventRepository.save(orgBCancelled);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.byStatus(EventStatus.CANCELLED).withOrganizer("OrgA").withCancelledVisibleTo(member),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent()).extracting(Event::getName).containsExactly("Org A Cancelled");
            assertThat(result.getTotalElements()).isEqualTo(1);
        }

        @Test
        @DisplayName("should AND the visibility disjunction with a date range — the disjunction must stay a nested group")
        void shouldAndVisibilityDisjunctionWithDateRange() {
            MemberId member = new MemberId(TEST_MEMBER_1_ID);
            LocalDate today = LocalDate.now();

            Event inWindowCancelled = Event.create(EventCreateEventBuilder.builder()
                    .name("In Window Cancelled")
                    .eventDate(today.plusDays(10))
                    .organizer("OOB")
                    .build());
            inWindowCancelled.publish();
            register(inWindowCancelled, member, new SiCardNumber("111111"), null);
            inWindowCancelled.cancel();
            eventRepository.save(inWindowCancelled);

            Event outOfWindowCancelled = Event.create(EventCreateEventBuilder.builder()
                    .name("Out Of Window Cancelled")
                    .eventDate(today.plusDays(20))
                    .organizer("OOB")
                    .build());
            outOfWindowCancelled.publish();
            register(outOfWindowCancelled, member, new SiCardNumber("222222"), null);
            outOfWindowCancelled.cancel();
            eventRepository.save(outOfWindowCancelled);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.byStatus(EventStatus.CANCELLED)
                            .withDateRange(today.plusDays(9), today.plusDays(11))
                            .withCancelledVisibleTo(member),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent()).extracting(Event::getName).containsExactly("In Window Cancelled");
            assertThat(result.getTotalElements()).isEqualTo(1);
        }

        @Test
        @DisplayName("byStatus(ACTIVE) yields no rows even when cancelledVisibleTo is set")
        void shouldReturnNothingWhenFilterExcludesCancelled() {
            MemberId member = new MemberId(TEST_MEMBER_1_ID);

            Event cancelledEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Cancelled Event")
                    .eventDate(LocalDate.now().plusDays(30))
                    .organizer("OOB")
                    .build());
            cancelledEvent.publish();
            register(cancelledEvent, member, new SiCardNumber("111111"), null);
            cancelledEvent.cancel();
            eventRepository.save(cancelledEvent);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.byStatus(EventStatus.ACTIVE).withCancelledVisibleTo(member),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Filter by draftsLimitedTo — draft visibility rule")
    class FilterByDraftsLimitedTo {

        private Event draft(String name, int daysAhead) {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name(name)
                    .eventDate(LocalDate.now().plusDays(daysAhead))
                    .organizer("OOB")
                    .build());
            return eventRepository.save(event);
        }

        private Event active(String name, int daysAhead) {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name(name)
                    .eventDate(LocalDate.now().plusDays(daysAhead))
                    .organizer("OOB")
                    .build());
            event.publish();
            return eventRepository.save(event);
        }

        @Test
        @DisplayName("should return only the listed DRAFT events plus every non-DRAFT event")
        void shouldLimitDraftsToGivenIds() {
            Event visibleDraft = draft("Visible Draft", 30);
            draft("Hidden Draft", 31);
            active("Active Event", 32);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withDraftsLimitedTo(Set.of(visibleDraft.getId())),
                    PageRequest.of(0, 10));

            assertThat(result.getContent()).extracting(Event::getName)
                    .containsExactlyInAnyOrder("Visible Draft", "Active Event");
            assertThat(result.getTotalElements()).isEqualTo(2);
        }

        @Test
        @DisplayName("empty set hides every DRAFT event")
        void emptySetHidesAllDrafts() {
            draft("Draft", 30);
            active("Active Event", 32);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withDraftsLimitedTo(Set.of()),
                    PageRequest.of(0, 10));

            assertThat(result.getContent()).extracting(Event::getName).containsExactly("Active Event");
        }

        @Test
        @DisplayName("null leaves DRAFT events unrestricted")
        void nullIsUnrestricted() {
            draft("Draft", 30);
            active("Active Event", 32);

            Page<Event> result = eventRepository.findAll(EventFilter.all(), PageRequest.of(0, 10));

            assertThat(result.getContent()).hasSize(2);
        }

        @Test
        @DisplayName("combined with status=DRAFT returns only the listed drafts")
        void combinedWithDraftStatus() {
            Event visibleDraft = draft("Visible Draft", 30);
            draft("Hidden Draft", 31);
            active("Active Event", 32);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.byStatus(EventStatus.DRAFT).withDraftsLimitedTo(Set.of(visibleDraft.getId())),
                    PageRequest.of(0, 10));

            assertThat(result.getContent()).extracting(Event::getName).containsExactly("Visible Draft");
        }

        @Test
        @DisplayName("combined with status=DRAFT and an empty set returns nothing")
        void combinedWithDraftStatusAndEmptySet() {
            draft("Draft", 30);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.byStatus(EventStatus.DRAFT).withDraftsLimitedTo(Set.of()),
                    PageRequest.of(0, 10));

            assertThat(result.getContent()).isEmpty();
        }

        @Test
        @DisplayName("combined with cancelledVisibleTo applies both rules independently")
        void combinedWithCancelledVisibleTo() {
            MemberId member = new MemberId(TEST_MEMBER_1_ID);
            Event visibleDraft = draft("Visible Draft", 30);
            draft("Hidden Draft", 31);

            Event ownCancelled = active("Own Cancelled", 32);
            register(ownCancelled, member, new SiCardNumber("111111"), null);
            ownCancelled.cancel();
            eventRepository.save(ownCancelled);

            Event otherCancelled = active("Other Cancelled", 33);
            register(otherCancelled, new MemberId(TEST_MEMBER_2_ID), new SiCardNumber("222222"), null);
            otherCancelled.cancel();
            eventRepository.save(otherCancelled);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all()
                            .withDraftsLimitedTo(Set.of(visibleDraft.getId()))
                            .withCancelledVisibleTo(member),
                    PageRequest.of(0, 10));

            assertThat(result.getContent()).extracting(Event::getName)
                    .containsExactlyInAnyOrder("Visible Draft", "Own Cancelled");
        }
    }

    @Nested
    @DisplayName("Filter by deadlineWithin — nearest future deadline in window")
    class FilterByDeadlineWithin {

        @Test
        @DisplayName("should return event whose single deadline falls within the window")
        void shouldReturnEventWithDeadlineInWindow() {
            LocalDate today = LocalDate.now();

            Event eventInWindow = Event.create(EventCreateEventBuilder.builder()
                    .name("In Window Event")
                    .eventDate(today.plusDays(30))
                    .organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.single(today.plusDays(5)))
                    .build());
            eventInWindow.publish();
            eventRepository.save(eventInWindow);

            Event eventOutsideWindow = Event.create(EventCreateEventBuilder.builder()
                    .name("Outside Window Event")
                    .eventDate(today.plusDays(60))
                    .organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.single(today.plusDays(14)))
                    .build());
            eventOutsideWindow.publish();
            eventRepository.save(eventOutsideWindow);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withDeadlineRange(today, today.plusDays(7)),
                    Pageable.unpaged()
            );

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("In Window Event");
        }

        @Test
        @DisplayName("should return event whose second deadline is the nearest future one and it falls in window")
        void shouldUseNearestFutureDeadlineWhenFirstIsInPast() {
            LocalDate today = LocalDate.now();

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Second Deadline In Window")
                    .eventDate(today.plusDays(30))
                    .organizer("OOB")
                    .registrationDeadlines(new RegistrationDeadlines(
                            java.util.Optional.of(today.minusDays(5)),
                            java.util.Optional.of(today.plusDays(4)),
                            java.util.Optional.empty()))
                    .build());
            event.publish();
            eventRepository.save(event);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withDeadlineRange(today, today.plusDays(7)),
                    Pageable.unpaged()
            );

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Second Deadline In Window");
        }

        @Test
        @DisplayName("should exclude event with no deadlines configured")
        void shouldExcludeEventWithNoDeadlines() {
            LocalDate today = LocalDate.now();

            Event noDeadlineEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("No Deadline Event")
                    .eventDate(today.plusDays(10))
                    .organizer("OOB")
                    .build());
            noDeadlineEvent.publish();
            eventRepository.save(noDeadlineEvent);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withDeadlineRange(today, today.plusDays(7)),
                    Pageable.unpaged()
            );

            assertThat(result.getContent()).isEmpty();
        }

        @Test
        @DisplayName("should include event whose deadline falls exactly on today (boundary)")
        void shouldIncludeEventWithDeadlineOnToday() {
            LocalDate today = LocalDate.now();

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Deadline Today")
                    .eventDate(today.plusDays(30))
                    .organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.single(today))
                    .build());
            event.publish();
            eventRepository.save(event);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withDeadlineRange(today, today.plusDays(7)),
                    Pageable.unpaged()
            );

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Deadline Today");
        }

        @Test
        @DisplayName("should include event whose deadline falls exactly on the last day of the window (boundary)")
        void shouldIncludeEventWithDeadlineOnLastDayOfWindow() {
            LocalDate today = LocalDate.now();

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Deadline On Window End")
                    .eventDate(today.plusDays(30))
                    .organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.single(today.plusDays(7)))
                    .build());
            event.publish();
            eventRepository.save(event);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withDeadlineRange(today, today.plusDays(7)),
                    Pageable.unpaged()
            );

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Deadline On Window End");
        }
    }

    @Nested
    @DisplayName("Filter by notRegisteredBy — excludes events where member is registered")
    class FilterByNotRegisteredBy {

        @Test
        @DisplayName("should return events where member is not registered, exclude those where member is registered")
        void shouldReturnOnlyEventsWhereNotRegistered() {
            MemberId member = new MemberId(TEST_MEMBER_1_ID);

            Event registeredEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Registered Event")
                    .eventDate(LocalDate.now().plusDays(30))
                    .organizer("OOB")
                    .build());
            registeredEvent.publish();
            register(registeredEvent, member, new SiCardNumber("111111"), null);
            eventRepository.save(registeredEvent);

            Event notRegisteredEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Not Registered Event")
                    .eventDate(LocalDate.now().plusDays(31))
                    .organizer("OOB")
                    .build());
            notRegisteredEvent.publish();
            eventRepository.save(notRegisteredEvent);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withNotRegisteredBy(member),
                    Pageable.unpaged()
            );

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Not Registered Event");
        }

        @Test
        @DisplayName("should return all events when member has no registrations")
        void shouldReturnAllEventsWhenMemberHasNoRegistrations() {
            MemberId memberWithNoRegistrations = new MemberId(TEST_MEMBER_3_ID);

            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Event A").eventDate(LocalDate.now().plusDays(10)).organizer("OOB").build()));
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Event B").eventDate(LocalDate.now().plusDays(11)).organizer("OOB").build()));

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withNotRegisteredBy(memberWithNoRegistrations),
                    Pageable.unpaged()
            );

            assertThat(result.getContent()).hasSize(2);
        }

        @Test
        @DisplayName("should return empty when member is registered to all events")
        void shouldReturnEmptyWhenMemberRegisteredToAllEvents() {
            MemberId member = new MemberId(TEST_MEMBER_1_ID);

            Event event1 = Event.create(EventCreateEventBuilder.builder()
                    .name("Event 1").eventDate(LocalDate.now().plusDays(30)).organizer("OOB").build());
            event1.publish();
            register(event1, member, new SiCardNumber("111111"), null);
            eventRepository.save(event1);

            Event event2 = Event.create(EventCreateEventBuilder.builder()
                    .name("Event 2").eventDate(LocalDate.now().plusDays(31)).organizer("OOB").build());
            event2.publish();
            register(event2, member, new SiCardNumber("222222"), null);
            eventRepository.save(event2);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withNotRegisteredBy(member),
                    Pageable.unpaged()
            );

            assertThat(result.getContent()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Combined deadlineWithin + notRegisteredBy — dashboard widget query")
    class CombinedDeadlineAndNotRegisteredFilter {

        @Test
        @DisplayName("should return only ACTIVE events with deadline in window where member is not registered")
        void shouldReturnActiveEventsWithDeadlineInWindowWhereNotRegistered() {
            LocalDate today = LocalDate.now();
            MemberId member = new MemberId(TEST_MEMBER_1_ID);

            // Event A: ACTIVE, deadline in window, member NOT registered → should be in result
            Event matchingEvent = Event.create(EventCreateEventBuilder.builder()
                    .name("Matching Event")
                    .eventDate(today.plusDays(30))
                    .organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.single(today.plusDays(5)))
                    .build());
            matchingEvent.publish();
            eventRepository.save(matchingEvent);

            // Event B: ACTIVE, deadline in window, member IS registered → excluded by notRegisteredBy
            Event alreadyRegistered = Event.create(EventCreateEventBuilder.builder()
                    .name("Already Registered Event")
                    .eventDate(today.plusDays(31))
                    .organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.single(today.plusDays(6)))
                    .build());
            alreadyRegistered.publish();
            register(alreadyRegistered, member, new SiCardNumber("111111"), null);
            eventRepository.save(alreadyRegistered);

            // Event C: ACTIVE, deadline outside window → excluded by deadlineWithin
            Event deadlineOutsideWindow = Event.create(EventCreateEventBuilder.builder()
                    .name("Outside Window Event")
                    .eventDate(today.plusDays(60))
                    .organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.single(today.plusDays(20)))
                    .build());
            deadlineOutsideWindow.publish();
            eventRepository.save(deadlineOutsideWindow);

            EventFilter filter = EventFilter.byStatus(EventStatus.ACTIVE)
                    .withDeadlineRange(today, today.plusDays(7))
                    .withNotRegisteredBy(member);

            Page<Event> result = eventRepository.findAll(filter, Pageable.unpaged());

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Matching Event");
        }
    }

    @Nested
    @DisplayName("RegistrationDeadlines persistence — round-trip")
    class RegistrationDeadlinesPersistence {

        @Test
        @DisplayName("should persist and reload event with three deadlines")
        void shouldPersistAndReloadThreeDeadlines() {
            LocalDate d1 = LocalDate.of(2026, 4, 1);
            LocalDate d2 = LocalDate.of(2026, 5, 1);
            LocalDate d3 = LocalDate.of(2026, 6, 1);

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Three Deadline Race")
                    .eventDate(LocalDate.of(2026, 7, 1))
                    .organizer("OOB")
                    .registrationDeadlines(new RegistrationDeadlines(
                            java.util.Optional.of(d1),
                            java.util.Optional.of(d2),
                            java.util.Optional.of(d3)))
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getRegistrationDeadlines().deadline1()).contains(d1);
            assertThat(reloaded.getRegistrationDeadlines().deadline2()).contains(d2);
            assertThat(reloaded.getRegistrationDeadlines().deadline3()).contains(d3);
        }

        @Test
        @DisplayName("should persist and reload event with single deadline")
        void shouldPersistAndReloadSingleDeadline() {
            LocalDate d1 = LocalDate.of(2026, 5, 15);

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Single Deadline Race")
                    .eventDate(LocalDate.of(2026, 6, 1))
                    .organizer("OOB")
                    .registrationDeadlines(RegistrationDeadlines.single(d1))
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getRegistrationDeadlines().deadline1()).contains(d1);
            assertThat(reloaded.getRegistrationDeadlines().deadline2()).isEmpty();
            assertThat(reloaded.getRegistrationDeadlines().deadline3()).isEmpty();
        }

        @Test
        @DisplayName("should persist and reload event with no deadlines")
        void shouldPersistAndReloadNoDeadlines() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("No Deadline Race")
                    .eventDate(LocalDate.of(2026, 6, 1))
                    .organizer("OOB")
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getRegistrationDeadlines().isEmpty()).isTrue();
        }
    }

    @Nested
    @DisplayName("EventRanking persistence — round-trip")
    class EventRankingPersistence {

        @Test
        @DisplayName("should persist and reload event ranking with all three fields")
        void shouldPersistAndReloadEventRanking() {
            EventRanking ranking = EventRanking.of(3, "MN", "Mistrovství národa");
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Ranking Event")
                    .eventDate(LocalDate.of(2026, 9, 1))
                    .location("Forest")
                    .organizer("OOB")
                    .ranking(ranking)
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getRanking()).isNotNull();
            assertThat(reloaded.getRanking().levelId()).isEqualTo(3);
            assertThat(reloaded.getRanking().shortName()).isEqualTo("MN");
            assertThat(reloaded.getRanking().name()).isEqualTo("Mistrovství národa");
        }

        @Test
        @DisplayName("should persist and reload event with null ranking")
        void shouldPersistAndReloadNullRanking() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("No Ranking Event")
                    .eventDate(LocalDate.of(2026, 9, 2))
                    .organizer("OOB")
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getRanking()).isNull();
        }

        @Test
        @DisplayName("should persist updated ranking after event update")
        void shouldPersistUpdatedRanking() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Ranking Update Event")
                    .eventDate(LocalDate.of(2026, 9, 3))
                    .location("Forest")
                    .organizer("OOB")
                    .ranking(EventRanking.of(1, "OP", "Oblastní přebor"))
                    .build());
            Event saved = eventRepository.save(event);

            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();
            reloaded.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(reloaded))
                    .ranking(EventRanking.of(2, "MP", "Mistrovství prahy"))
                    .build());
            eventRepository.save(reloaded);

            Event updated = eventRepository.findById(saved.getId()).orElseThrow();
            assertThat(updated.getRanking().levelId()).isEqualTo(2);
            assertThat(updated.getRanking().shortName()).isEqualTo("MP");
        }
    }

    @Nested
    @DisplayName("BaseEntryFee persistence — round-trip")
    class BaseEntryFeePersistence {

        @Test
        @DisplayName("should persist and reload base entry fee with amount and currency")
        void shouldPersistAndReloadBaseEntryFee() {
            Money fee = Money.of(new BigDecimal("350.00"), Currency.getInstance("CZK"));
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Entry Fee Event")
                    .eventDate(LocalDate.of(2026, 10, 1))
                    .location("Forest")
                    .organizer("OOB")
                    .baseEntryFee(fee)
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getBaseEntryFee()).isNotNull();
            assertThat(reloaded.getBaseEntryFee().amount()).isEqualByComparingTo(new BigDecimal("350"));
            assertThat(reloaded.getBaseEntryFee().currency()).isEqualTo(Currency.getInstance("CZK"));
        }

        @Test
        @DisplayName("should persist and reload event with null base entry fee")
        void shouldPersistAndReloadNullBaseEntryFee() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("No Fee Event")
                    .eventDate(LocalDate.of(2026, 10, 2))
                    .organizer("OOB")
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getBaseEntryFee()).isNull();
        }

        @Test
        @DisplayName("should persist and reload base entry fee with decimal precision")
        void shouldPersistAndReloadBaseEntryFeeWithDecimalPrecision() {
            Money fee = Money.of(new BigDecimal("199.50"), Currency.getInstance("CZK"));
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Decimal Fee Event")
                    .eventDate(LocalDate.of(2026, 10, 3))
                    .location("Forest")
                    .organizer("OOB")
                    .baseEntryFee(fee)
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getBaseEntryFee().amount()).isEqualByComparingTo(new BigDecimal("199.50"));
        }
    }

    @Nested
    @DisplayName("SI policy persistence — round-trip")
    class SiPolicyPersistence {

        @Test
        @DisplayName("should persist and reload an explicit SI policy")
        void shouldPersistAndReloadPolicy() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("SI Event")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .siPolicy(SiPolicy.of(SiUsage.OPTIONAL, true))
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getSiPolicy()).isEqualTo(SiPolicy.of(SiUsage.OPTIONAL, true));
        }

        @Test
        @DisplayName("should reload the default policy of an event created without one")
        void shouldReloadDefaultPolicy() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Plain Event")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getSiPolicy()).isEqualTo(SiPolicy.defaultPolicy());
        }

        @Test
        @DisplayName("should persist a changed policy")
        void shouldPersistChangedPolicy() {
            Event saved = eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Changing Event")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .build()));
            saved.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(saved))
                    .siPolicy(SiPolicy.of(SiUsage.NOT_USED, false))
                    .build());
            eventRepository.save(saved);

            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getSiPolicy()).isEqualTo(SiPolicy.of(SiUsage.NOT_USED, false));
        }
    }

    @Nested
    @DisplayName("Shared-service offer flags persistence — round-trip")
    class SharedServiceFlagsPersistence {

        @Test
        @DisplayName("should persist and reload both event offer flags when enabled")
        void shouldPersistAndReloadEnabledFlags() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Shared Services Event")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS))
                    .sharedAccommodationEnabled(true)
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getTransportOffer()).isEqualTo(TransportOffer.of(TransportMode.CLUB_BUS));
            assertThat(reloaded.isSharedAccommodationEnabled()).isTrue();
        }

        @Test
        @DisplayName("should default both event offer flags to false when not set")
        void shouldDefaultFlagsToFalse() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Plain Event")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getTransportOffer()).isEqualTo(TransportOffer.none());
            assertThat(reloaded.isSharedAccommodationEnabled()).isFalse();
        }

        @Test
        @DisplayName("should persist and reload a registration's shared-service choices")
        void shouldPersistAndReloadRegistrationChoices() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event With Choosy Member")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .sharedAccommodationEnabled(true)
                    .build());
            event.publish();
            MemberId memberId = new MemberId(TEST_MEMBER_1_ID);
            event.registerMember(memberId, EventRegisterCommandBuilder.builder().siCardNumber("123456").wantsSharedAccommodation(true).build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            EventRegistration registration = reloaded.findRegistration(memberId).orElseThrow();
            assertThat(registration.transportRequest()).isEmpty();
            assertThat(registration.wantsSharedAccommodation()).isTrue();
        }

        @Test
        @DisplayName("should persist and reload the time a member asked for transport")
        void shouldPersistAndReloadTransportRequestTime() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event With Bus")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS))
                    .build());
            event.publish();
            MemberId memberId = new MemberId(TEST_MEMBER_1_ID);
            event.registerMember(memberId, EventRegisterCommandBuilder.builder().siCardNumber("123456").transport(new com.klabis.events.domain.TransportChoice.WantsTransport()).build());
            Instant requestedAt = event.findRegistration(memberId).orElseThrow().transportRequest().orElseThrow().requestedAt();

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            TransportRequest reloadedRequest = reloaded.findRegistration(memberId).orElseThrow().transportRequest().orElseThrow();
            assertThat(reloadedRequest.requestedAt().truncatedTo(ChronoUnit.MILLIS))
                    .isEqualTo(requestedAt.truncatedTo(ChronoUnit.MILLIS));
        }

        @Test
        @DisplayName("should persist and reload accommodation capacity and substitutes, kept while the offer is off")
        void shouldPersistAndReloadAccommodationCapacity() {
            Capacity capacity = Capacity.limited(20, Substitutes.limited(3));
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event With Limited Beds")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .sharedAccommodationEnabled(false)
                    .accommodationCapacity(capacity)
                    .build());

            Event reloaded = eventRepository.findById(eventRepository.save(event).getId()).orElseThrow();

            assertThat(reloaded.accommodationOffer()).isEqualTo(new AccommodationOffer(false, capacity));
        }

        @Test
        @DisplayName("should reload absent accommodation capacity as unlimited and absent substitutes as unlimited")
        void shouldReloadAbsentAccommodationValues() {
            Event unlimited = Event.create(EventCreateEventBuilder.builder()
                    .name("No Limit").eventDate(LocalDate.now().plusDays(60)).organizer("OOB")
                    .sharedAccommodationEnabled(true).build());
            Event unlimitedSubstitutes = Event.create(EventCreateEventBuilder.builder()
                    .name("Beds Only").eventDate(LocalDate.now().plusDays(60)).organizer("OOB")
                    .sharedAccommodationEnabled(true)
                    .accommodationCapacity(Capacity.limited(5, Substitutes.unlimited())).build());

            Event reloadedUnlimited = eventRepository.findById(eventRepository.save(unlimited).getId()).orElseThrow();
            Event reloadedSubstitutes = eventRepository.findById(eventRepository.save(unlimitedSubstitutes).getId())
                    .orElseThrow();

            assertThat(reloadedUnlimited.accommodationOffer().capacity()).isEqualTo(Capacity.unlimited());
            assertThat(reloadedSubstitutes.accommodationOffer().capacity())
                    .isEqualTo(Capacity.limited(5, Substitutes.unlimited()));
        }

        @Test
        @DisplayName("should persist and reload the time a member asked for accommodation")
        void shouldPersistAndReloadAccommodationRequestTime() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event With Beds")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .sharedAccommodationEnabled(true)
                    .build());
            event.publish();
            MemberId asking = new MemberId(TEST_MEMBER_1_ID);
            MemberId notAsking = new MemberId(TEST_MEMBER_2_ID);
            event.registerMember(asking, EventRegisterCommandBuilder.builder().siCardNumber("123456").wantsSharedAccommodation(true).build());
            event.registerMember(notAsking, EventRegisterCommandBuilder.builder().siCardNumber("654321").build());
            Instant requestedAt = event.findRegistration(asking).orElseThrow().accommodationRequest().orElseThrow().requestedAt();

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.findRegistration(asking).orElseThrow().accommodationRequest().orElseThrow().requestedAt()
                    .truncatedTo(ChronoUnit.MILLIS)).isEqualTo(requestedAt.truncatedTo(ChronoUnit.MILLIS));
            assertThat(reloaded.findRegistration(notAsking).orElseThrow().accommodationRequest()).isEmpty();
        }

        @Test
        @DisplayName("should persist and reload cars with their driver, seats and note, and the changes of a car")
        void shouldRoundTripCars() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event With Cars")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .transportOffer(TransportOffer.of(TransportMode.CARPOOL))
                    .build());
            event.publish();
            com.klabis.common.users.UserId first = new com.klabis.common.users.UserId(TEST_MEMBER_1_ID);
            com.klabis.common.users.UserId second = new com.klabis.common.users.UserId(TEST_MEMBER_2_ID);
            com.klabis.events.domain.Car car = event.offerCar(first, new com.klabis.events.domain.CarSeats(3), "odjezd 7:00");
            event.offerCar(second, new com.klabis.events.domain.CarSeats(2), null);
            Event saved = eventRepository.save(event);

            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getCars()).containsExactlyInAnyOrderElementsOf(event.getCars());
            reloaded.changeCar(car.id(), new com.klabis.events.domain.CarSeats(4), null);
            reloaded.cancelCar(reloaded.getCars().stream().filter(c -> c.isDrivenBy(second)).findFirst().orElseThrow().id());
            Event changed = eventRepository.findById(eventRepository.save(reloaded).getId()).orElseThrow();
            assertThat(changed.getCars()).hasSize(1);
            assertThat(changed.getCars().get(0).seats().value()).isEqualTo(4);
            assertThat(changed.getCars().get(0).note()).isNull();
        }

        @Test
        @DisplayName("should persist the car of a seated passenger and survive saving after the car is cancelled")
        void shouldRoundTripSeatedPassenger() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Event With Passenger")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .transportOffer(TransportOffer.of(TransportMode.CARPOOL))
                    .build());
            event.publish();
            MemberId passenger = new MemberId(TEST_MEMBER_2_ID);
            event.registerMember(passenger, EventRegisterCommandBuilder.builder().siCardNumber("123456")
                    .transport(new com.klabis.events.domain.TransportChoice.WantsTransport()).build());
            com.klabis.events.domain.Car car = event.offerCar(new com.klabis.common.users.UserId(TEST_MEMBER_1_ID),
                    new com.klabis.events.domain.CarSeats(2), null);
            event.seatPassenger(car.id(), passenger);
            Event saved = eventRepository.save(event);

            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.findRegistration(passenger).orElseThrow().transportRequest().orElseThrow().carId())
                    .isEqualTo(car.id());
            reloaded.cancelCar(car.id());
            Event afterCancel = eventRepository.findById(eventRepository.save(reloaded).getId()).orElseThrow();
            assertThat(afterCancel.getCars()).isEmpty();
            assertThat(afterCancel.findRegistration(passenger).orElseThrow().transportRequest().orElseThrow().carId())
                    .isNull();
        }

        @Test
        @DisplayName("should reload the changed transport mode of an existing event")
        void shouldReloadChangedTransportMode() {
            Event saved = eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Event Changing Mode")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .build()));
            saved.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(saved))
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS)).build());
            eventRepository.save(saved);

            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getTransportOffer().mode()).isEqualTo(TransportMode.CLUB_BUS);
        }

        @Test
        @DisplayName("should reload the CARPOOL and COMBINED transport modes")
        void shouldReloadCarpoolAndCombinedModes() {
            for (TransportMode mode : new TransportMode[]{TransportMode.CARPOOL, TransportMode.COMBINED}) {
                Event saved = eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                        .name("Event " + mode)
                        .eventDate(LocalDate.now().plusDays(60))
                        .organizer("OOB")
                        .transportOffer(TransportOffer.of(mode, Capacity.limited(15, Substitutes.none())))
                        .build()));

                Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

                assertThat(reloaded.getTransportOffer())
                        .isEqualTo(TransportOffer.of(mode, Capacity.limited(15, Substitutes.none())));
            }
        }

        static Stream<Capacity> busCapacities() {
            return Stream.of(
                    Capacity.limited(15, Substitutes.limited(3)),
                    Capacity.limited(15, Substitutes.none()),
                    Capacity.limited(15, Substitutes.unlimited()),
                    Capacity.unlimited());
        }

        @ParameterizedTest
        @MethodSource("busCapacities")
        @DisplayName("should reload the bus capacity with its substitutes")
        void shouldReloadBusCapacity(Capacity capacity) {
            assertBusCapacityRoundTrip(capacity);
        }

        @Test
        @DisplayName("should reload a cleared bus capacity as unlimited")
        void shouldReloadClearedCapacity() {
            Event saved = eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Event Clearing Capacity")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS, Capacity.limited(15, Substitutes.none())))
                    .build()));
            saved.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(saved))
                    .transportOffer(saved.getTransportOffer().withBusCapacity(Capacity.unlimited())).build());
            eventRepository.save(saved);

            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getTransportOffer().busCapacity()).isEqualTo(Capacity.unlimited());
        }

        @Test
        @DisplayName("should reload the bus capacity kept while the mode has no bus")
        void shouldReloadCapacityKeptWithoutBus() {
            Capacity capacity = Capacity.limited(15, Substitutes.limited(3));
            Event saved = eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Event Without Bus")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .transportOffer(TransportOffer.of(TransportMode.NONE, capacity))
                    .build()));

            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getTransportOffer()).isEqualTo(TransportOffer.of(TransportMode.NONE, capacity));
        }

        private void assertBusCapacityRoundTrip(Capacity capacity) {
            Event saved = eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Event With Bus Capacity")
                    .eventDate(LocalDate.now().plusDays(60))
                    .organizer("OOB")
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS, capacity))
                    .build()));

            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getTransportOffer())
                    .isEqualTo(TransportOffer.of(TransportMode.CLUB_BUS, capacity));
        }
    }

    @Nested
    @DisplayName("Filter by eventTypeIds — multi-value type filter")
    class FilterByEventTypeIds {

        @Test
        @DisplayName("should return only events whose eventTypeId is in the requested list")
        void shouldReturnOnlyEventsMatchingEventTypeIds() {
            EventType typeA = eventTypeRepository.save(
                    EventType.create(new EventType.CreateEventType("Trénink", "#ff0000", 1, null), 1));
            EventType typeB = eventTypeRepository.save(
                    EventType.create(new EventType.CreateEventType("Závod", "#00ff00", 2, null), 2));

            Event eventWithTypeA = Event.create(EventCreateEventBuilder.builder()
                    .name("Event Type A")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .organizer("OOB")
                    .eventTypeId(typeA.getId())
                    .build());
            eventRepository.save(eventWithTypeA);

            Event eventWithTypeB = Event.create(EventCreateEventBuilder.builder()
                    .name("Event Type B")
                    .eventDate(LocalDate.of(2026, 8, 2))
                    .organizer("OOB")
                    .eventTypeId(typeB.getId())
                    .build());
            eventRepository.save(eventWithTypeB);

            Event eventWithNoType = Event.create(EventCreateEventBuilder.builder()
                    .name("Event No Type")
                    .eventDate(LocalDate.of(2026, 8, 3))
                    .organizer("OOB")
                    .build());
            eventRepository.save(eventWithNoType);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withEventTypeIds(List.of(typeA.getId())),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getName()).isEqualTo("Event Type A");
        }

        @Test
        @DisplayName("should return events matching any of multiple requested type IDs (OR semantics)")
        void shouldReturnEventsMatchingAnyOfMultipleTypeIds() {
            EventType typeA = eventTypeRepository.save(
                    EventType.create(new EventType.CreateEventType("Trénink", "#ff0000", 1, null), 1));
            EventType typeB = eventTypeRepository.save(
                    EventType.create(new EventType.CreateEventType("Závod", "#00ff00", 2, null), 2));

            Event eventWithTypeA = Event.create(EventCreateEventBuilder.builder()
                    .name("Event Type A")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .organizer("OOB")
                    .eventTypeId(typeA.getId())
                    .build());
            eventRepository.save(eventWithTypeA);

            Event eventWithTypeB = Event.create(EventCreateEventBuilder.builder()
                    .name("Event Type B")
                    .eventDate(LocalDate.of(2026, 8, 2))
                    .organizer("OOB")
                    .eventTypeId(typeB.getId())
                    .build());
            eventRepository.save(eventWithTypeB);

            Event eventWithNoType = Event.create(EventCreateEventBuilder.builder()
                    .name("Event No Type")
                    .eventDate(LocalDate.of(2026, 8, 3))
                    .organizer("OOB")
                    .build());
            eventRepository.save(eventWithNoType);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withEventTypeIds(List.of(typeA.getId(), typeB.getId())),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent()).hasSize(2);
            assertThat(result.getContent())
                    .extracting(Event::getName)
                    .containsExactlyInAnyOrder("Event Type A", "Event Type B");
        }

        @Test
        @DisplayName("should return all events when eventTypeIds list is empty")
        void shouldReturnAllEventsWhenTypeIdListIsEmpty() {
            EventType typeA = eventTypeRepository.save(
                    EventType.create(new EventType.CreateEventType("Trénink", "#ff0000", 1, null), 1));

            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Event With Type").eventDate(LocalDate.of(2026, 8, 1)).organizer("OOB")
                    .eventTypeId(typeA.getId()).build()));
            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Event Without Type").eventDate(LocalDate.of(2026, 8, 2)).organizer("OOB").build()));

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withEventTypeIds(List.of()),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent()).hasSize(2);
        }

        @Test
        @DisplayName("should return empty when no events match the requested type ID")
        void shouldReturnEmptyWhenNoEventMatchesTypeId() {
            EventType typeA = eventTypeRepository.save(
                    EventType.create(new EventType.CreateEventType("Trénink", "#ff0000", 1, null), 1));

            eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Event No Type").eventDate(LocalDate.of(2026, 8, 1)).organizer("OOB").build()));

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withEventTypeIds(List.of(typeA.getId())),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Coordinators persistence — join table round-trip")
    class CoordinatorsPersistence {

        @Test
        @DisplayName("should persist and reload single coordinator via join table")
        void shouldPersistAndReloadSingleCoordinator() {
            MemberId coordinator = new MemberId(TEST_MEMBER_1_ID);

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Single Coordinator Event")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .organizer("OOB")
                    .coordinators(new LinkedHashSet<>(List.of(coordinator)))
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getCoordinators()).containsExactly(coordinator);
        }

        @Test
        @DisplayName("should persist and reload multiple coordinators preserving insertion order")
        void shouldPersistAndReloadMultipleCoordinatorsInInsertionOrder() {
            MemberId first = new MemberId(TEST_MEMBER_1_ID);
            MemberId second = new MemberId(TEST_MEMBER_2_ID);
            MemberId third = new MemberId(TEST_MEMBER_3_ID);

            LinkedHashSet<MemberId> coordinators = new LinkedHashSet<>();
            coordinators.add(first);
            coordinators.add(second);
            coordinators.add(third);

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Multi Coordinator Event")
                    .eventDate(LocalDate.of(2026, 8, 2))
                    .organizer("OOB")
                    .coordinators(coordinators)
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            // LinkedHashSet preserves insertion order — first, second, third
            assertThat(reloaded.getCoordinators())
                    .containsExactly(first, second, third);
        }

        @Test
        @DisplayName("should persist and reload event with no coordinators")
        void shouldPersistAndReloadEventWithNoCoordinators() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("No Coordinator Event")
                    .eventDate(LocalDate.of(2026, 8, 3))
                    .organizer("OOB")
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getCoordinators()).isEmpty();
        }

        @Test
        @DisplayName("should update coordinators collection on re-save")
        void shouldUpdateCoordinatorsOnReSave() {
            MemberId first = new MemberId(TEST_MEMBER_1_ID);
            MemberId second = new MemberId(TEST_MEMBER_2_ID);

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Coordinator Update Event")
                    .eventDate(LocalDate.of(2026, 8, 4))
                    .organizer("OOB")
                    .coordinators(new LinkedHashSet<>(List.of(first)))
                    .build());

            Event saved = eventRepository.save(event);

            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();
            LinkedHashSet<MemberId> updatedCoordinators = new LinkedHashSet<>();
            updatedCoordinators.add(second);
            updatedCoordinators.add(first);
            reloaded.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(reloaded))
                    .coordinators(updatedCoordinators)
                    .build());
            eventRepository.save(reloaded);

            Event updated = eventRepository.findById(saved.getId()).orElseThrow();
            assertThat(updated.getCoordinators()).containsExactly(second, first);
        }

        @Test
        @DisplayName("coordinator filter matches event when member is not in first coordinator position")
        void shouldMatchEventWhenCoordinatorIsNotInFirstPosition() {
            MemberId coordA = new MemberId(TEST_MEMBER_1_ID);
            MemberId coordB = new MemberId(TEST_MEMBER_2_ID);

            LinkedHashSet<MemberId> coordinators = new LinkedHashSet<>();
            coordinators.add(coordA);
            coordinators.add(coordB);

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Two Coordinator Event")
                    .eventDate(LocalDate.of(2026, 9, 1))
                    .organizer("OOB")
                    .coordinators(coordinators)
                    .build());

            Event saved = eventRepository.save(event);

            Page<Event> result = eventRepository.findAll(
                    EventFilter.all().withCoordinator(coordB),
                    PageRequest.of(0, 10)
            );

            assertThat(result.getContent())
                    .extracting(Event::getId)
                    .containsExactly(saved.getId());
        }
    }

    @Nested
    @DisplayName("Coordinated event ids")
    class CoordinatedEventIds {

        @Test
        @DisplayName("returns ids of all events the member coordinates and no others")
        void shouldReturnOnlyCoordinatedEventIds() {
            MemberId coordA = new MemberId(TEST_MEMBER_1_ID);
            MemberId coordB = new MemberId(TEST_MEMBER_2_ID);

            Event coordinatedByBoth = eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Both").eventDate(LocalDate.of(2026, 9, 1)).organizer("OOB")
                    .coordinators(new LinkedHashSet<>(List.of(coordA, coordB))).build()));
            Event coordinatedByB = eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("B only").eventDate(LocalDate.of(2026, 9, 2)).organizer("OOB")
                    .coordinators(new LinkedHashSet<>(List.of(coordB))).build()));

            assertThat(eventRepository.findIdsCoordinatedBy(coordA)).containsExactly(coordinatedByBoth.getId());
            assertThat(eventRepository.findIdsCoordinatedBy(coordB))
                    .containsExactlyInAnyOrder(coordinatedByBoth.getId(), coordinatedByB.getId());
            assertThat(eventRepository.findIdsCoordinatedBy(new MemberId(TEST_MEMBER_3_ID))).isEmpty();
        }
    }

    @Nested
    @DisplayName("Active event ids")
    class ActiveEventIds {

        @Test
        @DisplayName("returns only the ids of ACTIVE events among the given ones")
        void shouldReturnOnlyActiveIds() {
            Event draft = eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name("Draft").eventDate(LocalDate.of(2026, 9, 1)).organizer("OOB").build()));
            Event active = Event.create(EventCreateEventBuilder.builder()
                    .name("Active").eventDate(LocalDate.of(2026, 9, 2)).organizer("OOB").build());
            active.publish();
            active = eventRepository.save(active);

            assertThat(eventRepository.findActiveIds(List.of(draft.getId(), active.getId(), EventId.generate())))
                    .containsExactly(active.getId());
            assertThat(eventRepository.findActiveIds(List.of())).isEmpty();
        }
    }

    @Nested
    @DisplayName("Categories persistence — round-trip including orisId and fee")
    class CategoriesPersistence {

        @Test
        @DisplayName("should persist and reload categories with orisId and fee")
        void shouldPersistAndReloadCategoriesWithOrisIdAndFee() {
            EventCategory withFeeAndOrisId = new EventCategory(
                    EventCategoryId.generate(), "42", "M21", Money.ofCzk(BigDecimal.valueOf(200)));
            EventCategory nameOnly = EventCategory.create("W21");

            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Category Event")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .organizer("OOB")
                    .categories(List.of(withFeeAndOrisId, nameOnly))
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getCategories()).hasSize(2);
            EventCategory reloadedWithFee = reloaded.getCategories().stream()
                    .filter(c -> c.name().equals("M21")).findFirst().orElseThrow();
            assertThat(reloadedWithFee.id()).isEqualTo(withFeeAndOrisId.id());
            assertThat(reloadedWithFee.orisId()).isEqualTo("42");
            assertThat(reloadedWithFee.fee()).contains(Money.ofCzk(BigDecimal.valueOf(200)));

            EventCategory reloadedNameOnly = reloaded.getCategories().stream()
                    .filter(c -> c.name().equals("W21")).findFirst().orElseThrow();
            assertThat(reloadedNameOnly.id()).isEqualTo(nameOnly.id());
            assertThat(reloadedNameOnly.orisId()).isNull();
            assertThat(reloadedNameOnly.fee()).isEmpty();
        }

        @Test
        @DisplayName("should persist event with no categories as empty list")
        void shouldPersistEventWithNoCategories() {
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("No Category Event")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .organizer("OOB")
                    .build());

            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            assertThat(reloaded.getCategories()).isEmpty();
        }

        @Test
        @DisplayName("should replace categories on update, keeping id stable when unchanged")
        void shouldReplaceCategoriesOnUpdate() {
            EventCategory original = EventCategory.create("M21");
            Event event = Event.create(EventCreateEventBuilder.builder()
                    .name("Category Update Event")
                    .eventDate(LocalDate.of(2026, 8, 1))
                    .organizer("OOB")
                    .categories(List.of(original))
                    .build());
            Event saved = eventRepository.save(event);
            Event reloaded = eventRepository.findById(saved.getId()).orElseThrow();

            EventCategoryUpdate renamed = new EventCategoryUpdate(original.id(), "M21-renamed", null);
            reloaded.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(reloaded))
                    .categoryChanges(List.of(renamed))
                    .build());
            eventRepository.save(reloaded);

            Event afterUpdate = eventRepository.findById(saved.getId()).orElseThrow();
            assertThat(afterUpdate.getCategories()).hasSize(1);
            assertThat(afterUpdate.getCategories().get(0).id()).isEqualTo(original.id());
            assertThat(afterUpdate.getCategories().get(0).name()).isEqualTo("M21-renamed");
        }
    }

    @Nested
    @DisplayName("Filter by event ids")
    class FilterByEventIds {

        private Event save(String name, String organizer) {
            return eventRepository.save(Event.create(EventCreateEventBuilder.builder()
                    .name(name).eventDate(LocalDate.of(2026, 6, 10))
                    .location("Location").organizer(organizer).build()));
        }

        @Test
        @DisplayName("should return only events whose id is in the set")
        void shouldReturnOnlyListedEvents() {
            Event tagged = save("Tagged", "OOB");
            save("Untagged", "OOB");

            Page<Event> page = eventRepository.findAll(
                    EventFilter.all().withEventIds(Set.of(tagged.getId())), PageRequest.of(0, 10));

            assertThat(page.getContent()).extracting(Event::getName).containsExactly("Tagged");
            assertThat(page.getTotalElements()).isEqualTo(1);
        }

        @Test
        @DisplayName("should combine with another filter")
        void shouldCombineWithOtherFilter() {
            Event oob = save("Tagged OOB", "OOB");
            Event prg = save("Tagged PRG", "PRG");
            save("Untagged OOB", "OOB");

            Page<Event> page = eventRepository.findAll(
                    EventFilter.byOrganizer("OOB").withEventIds(Set.of(oob.getId(), prg.getId())),
                    PageRequest.of(0, 10));

            assertThat(page.getContent()).extracting(Event::getName).containsExactly("Tagged OOB");
        }

        @Test
        @DisplayName("should return an empty page for an empty set")
        void shouldReturnEmptyPageForEmptySet() {
            save("Some event", "OOB");

            Page<Event> page = eventRepository.findAll(EventFilter.all().withEventIds(Set.of()), PageRequest.of(0, 10));

            assertThat(page).isEmpty();
            assertThat(page.getTotalElements()).isZero();
        }

        @Test
        @DisplayName("should not restrict when the set is null")
        void shouldNotRestrictForNull() {
            save("A", "OOB");
            save("B", "OOB");

            Page<Event> page = eventRepository.findAll(EventFilter.all().withEventIds(null), PageRequest.of(0, 10));

            assertThat(page.getContent()).hasSize(2);
        }
    }
}
