package com.klabis.events.domain;

import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.users.UserId;
import com.klabis.events.EventCapacityReached;
import com.klabis.events.EventCapacityReached.Kind;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Event capacity reached")
@FixedApplicationClock(EventCapacityReachedTest.NOW)
class EventCapacityReachedTest {

    static final String NOW = "2026-06-01T10:00:00Z";
    private static final LocalDate EVENT_DATE = LocalDate.of(2026, 7, 1);
    private static final LocalDate DEADLINE = LocalDate.of(2026, 6, 5);

    private final MemberId coordinator = new MemberId(UUID.randomUUID());
    private int minute;

    private Event.CreateEvent create(TransportOffer transport, AccommodationOffer accommodation,
                                     Set<MemberId> coordinators) {
        return EventCreateEventBuilder.builder().name("Race").eventDate(EVENT_DATE).organizer("OOB")
                .registrationDeadlines(RegistrationDeadlines.single(DEADLINE))
                .coordinators(new LinkedHashSet<>(coordinators))
                .transportOffer(transport)
                .sharedAccommodationEnabled(accommodation.enabled())
                .accommodationCapacity(accommodation.capacity())
                .build();
    }

    private Event loadedActive(TransportOffer transport, AccommodationOffer accommodation) {
        return loadedActive(transport, accommodation, Set.of(coordinator));
    }

    private Event loadedActive(TransportOffer transport, AccommodationOffer accommodation, Set<MemberId> coordinators) {
        Event event = Event.create(create(transport, accommodation, coordinators));
        event.publish();
        event.clearDomainEvents();
        return event;
    }

    private Event loadedWithBeds(int beds) {
        return loadedActive(TransportOffer.none(),
                new AccommodationOffer(true, Capacity.limited(beds, Substitutes.none())));
    }

    private MemberId register(Event event, boolean transport, boolean accommodation) {
        return registerMember(event, new MemberId(UUID.randomUUID()), transport, accommodation);
    }

    private MemberId registerMember(Event event, MemberId member, boolean transport, boolean accommodation) {
        ApplicationClock.useSource(Clock.fixed(Instant.parse(NOW).plusSeconds(60L * ++minute), ZoneOffset.UTC));
        event.registerMember(member, EventRegisterCommandBuilder.builder().siCardNumber("123456")
                .transport(transport
                        ? new com.klabis.events.domain.TransportChoice.WantsTransport()
                        : new com.klabis.events.domain.TransportChoice.NoTransport()).wantsSharedAccommodation(accommodation).build());
        return member;
    }

    private void fill(Event event, int count, boolean transport, boolean accommodation) {
        for (int i = 0; i < count; i++) {
            register(event, transport, accommodation);
        }
    }

    private static List<EventCapacityReached> reached(Event event) {
        return event.getDomainEvents().stream().filter(EventCapacityReached.class::isInstance)
                .map(EventCapacityReached.class::cast).toList();
    }

    private static Capacity bus(int seats) {
        return Capacity.limited(seats, Substitutes.none());
    }

    @Nested
    @DisplayName("accommodation")
    class Accommodation {

        @Test
        @DisplayName("is reported once, with the coordinators, when the last bed is taken")
        void lastBed() {
            Event event = loadedWithBeds(2);
            fill(event, 1, false, true);
            assertThat(reached(event)).isEmpty();

            fill(event, 1, false, true);

            assertThat(event.capacityState()).isEqualTo(new CapacityState(false, true));
            assertThat(reached(event)).singleElement().satisfies(e -> {
                assertThat(e.kind()).isEqualTo(Kind.ACCOMMODATION);
                assertThat(e.eventId()).isEqualTo(event.getId());
                assertThat(e.coordinators()).containsExactly(coordinator);
                assertThat(e.occurredAt()).isNotNull();
                assertThat(e.occurrenceId()).isNotNull();
            });
        }

        @Test
        @DisplayName("is not reported again while it stays reached and after the events were published")
        void notRepeated() {
            Event event = loadedWithBeds(1);
            fill(event, 1, false, true);
            event.clearDomainEvents();

            fill(event, 1, false, true);

            assertThat(reached(event)).isEmpty();
        }

        @Test
        @DisplayName("is reported again after a bed was freed and taken again")
        void reportedAgain() {
            Event event = loadedWithBeds(1);
            MemberId first = register(event, false, true);
            event.clearDomainEvents();
            event.unregisterMember(new Event.UnregisterMember(first));
            event.clearDomainEvents();

            register(event, false, true);

            assertThat(reached(event)).hasSize(1);
        }

        @Test
        @DisplayName("is not reported when freed and taken again within one save")
        void collapsedInOneSave() {
            Event event = loadedWithBeds(1);
            MemberId first = register(event, false, true);
            event.clearDomainEvents();
            event.unregisterMember(new Event.UnregisterMember(first));
            register(event, false, true);

            assertThat(reached(event)).isEmpty();
        }

        @Test
        @DisplayName("is not reported while the loaded event was already reached")
        void alreadyReachedWhenLoaded() {
            Event event = loadedWithBeds(1);
            fill(event, 1, false, true);
            Event reloaded = Event.reconstruct(event.getId(), "Race", EVENT_DATE, null, "OOB", null,
                    new LinkedHashSet<>(Set.of(coordinator)), null, RegistrationDeadlines.single(DEADLINE),
                    EventStatus.ACTIVE, null, List.of(), null, null, TransportOffer.none(),
                    event.accommodationOffer(), SiPolicy.defaultPolicy(), null, event.getRegistrations(), List.of(),
                    null);

            assertThat(reloaded.capacityState().accommodationReached()).isTrue();
            fill(reloaded, 1, false, true);
            assertThat(reached(reloaded)).isEmpty();
        }

        @Test
        @DisplayName("is reported when the capacity is lowered to the beds taken")
        void loweredCapacity() {
            Event event = loadedWithBeds(20);
            fill(event, 2, false, true);

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .accommodationCapacity(Capacity.limited(2, Substitutes.none())).build());

            assertThat(reached(event)).singleElement().extracting(EventCapacityReached::kind)
                    .isEqualTo(Kind.ACCOMMODATION);
        }

        @Test
        @DisplayName("is reported when the offer is turned back on while full and never while it is off")
        void offerTurnedBackOn() {
            Event event = loadedWithBeds(1);
            fill(event, 1, false, true);
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .sharedAccommodationEnabled(false).build());
            event.clearDomainEvents();
            assertThat(event.capacityState().accommodationReached()).isFalse();

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .sharedAccommodationEnabled(true).build());

            assertThat(reached(event)).singleElement().extracting(EventCapacityReached::kind)
                    .isEqualTo(Kind.ACCOMMODATION);
        }

        @Test
        @DisplayName("is never reached without a capacity")
        void unlimited() {
            Event event = loadedActive(TransportOffer.none(), new AccommodationOffer(true, Capacity.unlimited()));

            fill(event, 3, false, true);

            assertThat(event.capacityState()).isEqualTo(CapacityState.none());
            assertThat(reached(event)).isEmpty();
        }

        @Test
        @DisplayName("is never reached by substitutes alone nor by excused members")
        void substitutesAndExcusedDoNotCount() {
            Event event = loadedActive(TransportOffer.none(),
                    new AccommodationOffer(true, Capacity.limited(2, Substitutes.limited(2))));
            MemberId excused = register(event, false, true);
            fill(event, 1, false, true);
            ApplicationClock.useSource(Clock.fixed(Instant.parse("2026-06-10T10:00:00Z"), ZoneOffset.UTC));
            event.excuseRegistration(excused, ExcuseReason.of("Nemoc"), LocalDate.of(2026, 6, 10));

            assertThat(event.capacityState().accommodationReached()).isFalse();
        }

        @Test
        @DisplayName("is not reported for a DRAFT event")
        void draftEvent() {
            Event draft = Event.create(create(TransportOffer.none(),
                    new AccommodationOffer(true, Capacity.limited(1, Substitutes.none())), Set.of(coordinator)));

            assertThat(draft.capacityState()).isEqualTo(CapacityState.none());
            assertThat(reached(draft)).isEmpty();
        }

        @Test
        @DisplayName("is reported to nobody explicitly when the event has no coordinators")
        void noCoordinators() {
            Event event = loadedActive(TransportOffer.none(),
                    new AccommodationOffer(true, Capacity.limited(1, Substitutes.none())), Set.of());

            fill(event, 1, false, true);

            assertThat(reached(event)).singleElement().satisfies(e -> assertThat(e.coordinators()).isEmpty());
        }

        @Test
        @DisplayName("is not reported for a finished event")
        void finishedEvent() {
            Event event = loadedWithBeds(1);
            fill(event, 1, false, true);
            event.finish();

            assertThat(event.capacityState()).isEqualTo(CapacityState.none());
        }
    }

    @Nested
    @DisplayName("transport")
    class Transport {

        @Test
        @DisplayName("club bus: is reported when the last seat is taken")
        void lastBusSeat() {
            Event event = loadedActive(TransportOffer.of(TransportMode.CLUB_BUS, bus(2)), AccommodationOffer.none());
            fill(event, 1, true, false);
            assertThat(reached(event)).isEmpty();

            fill(event, 1, true, false);

            assertThat(reached(event)).singleElement().extracting(EventCapacityReached::kind)
                    .isEqualTo(Kind.TRANSPORT);
            assertThat(event.capacityState()).isEqualTo(new CapacityState(true, false));
        }

        @Test
        @DisplayName("club bus with unlimited capacity is never reached")
        void unlimitedBus() {
            Event event = loadedActive(TransportOffer.of(TransportMode.CLUB_BUS), AccommodationOffer.none());

            fill(event, 3, true, false);

            assertThat(event.capacityState().transportReached()).isFalse();
        }

        @Test
        @DisplayName("without transport nothing is reached")
        void noTransport() {
            Event event = loadedActive(TransportOffer.none(), AccommodationOffer.none());

            fill(event, 2, true, false);

            assertThat(event.capacityState()).isEqualTo(CapacityState.none());
        }

        @Test
        @DisplayName("carpool without cars is not reached however many members ask")
        void carpoolWithoutCars() {
            Event event = loadedActive(TransportOffer.of(TransportMode.CARPOOL), AccommodationOffer.none());

            fill(event, 3, true, false);

            assertThat(event.capacityState().transportReached()).isFalse();
        }

        @Test
        @DisplayName("combined: is reached only when more members want transport than all seats")
        void combinedBusAndCar() {
            Event event = loadedActive(TransportOffer.of(TransportMode.COMBINED, bus(2)), AccommodationOffer.none());
            UserId driver = UserId.newId();
            registerMember(event, new MemberId(driver.uuid()), false, false);
            event.offerCar(driver, new CarSeats(1), null);
            event.clearDomainEvents();

            fill(event, 3, true, false);
            assertThat(reached(event)).isEmpty();

            fill(event, 1, true, false);

            assertThat(reached(event)).singleElement().extracting(EventCapacityReached::kind)
                    .isEqualTo(Kind.TRANSPORT);
        }

        @Test
        @DisplayName("combined: offering a car after the limit was reached makes it not reached silently")
        void carOfferedAfterwards() {
            Event event = loadedActive(TransportOffer.of(TransportMode.COMBINED, bus(1)), AccommodationOffer.none());
            UserId driver = UserId.newId();
            registerMember(event, new MemberId(driver.uuid()), false, false);
            event.offerCar(driver, new CarSeats(1), null);
            fill(event, 3, true, false);
            event.clearDomainEvents();
            assertThat(event.capacityState().transportReached()).isTrue();

            event.offerCar(registerOther(event), new CarSeats(2), null);

            assertThat(event.capacityState().transportReached()).isFalse();
            assertThat(reached(event)).isEmpty();
        }

        private UserId registerOther(Event event) {
            return new UserId(register(event, false, false).uuid());
        }

        @Test
        @DisplayName("is reported when the mode is switched back while the bus is full")
        void modeSwitchedBack() {
            Event event = loadedActive(TransportOffer.of(TransportMode.CLUB_BUS, bus(1)), AccommodationOffer.none());
            fill(event, 1, true, false);
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(TransportOffer.of(TransportMode.NONE, bus(1))).build());
            event.clearDomainEvents();
            assertThat(event.capacityState().transportReached()).isFalse();

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS, bus(1))).build());

            assertThat(reached(event)).singleElement().extracting(EventCapacityReached::kind)
                    .isEqualTo(Kind.TRANSPORT);
        }
    }

    @Test
    @DisplayName("both limits flipped in one change give one event per kind")
    void oneEventPerKind() {
        Event event = loadedActive(TransportOffer.of(TransportMode.CLUB_BUS, bus(1)),
                new AccommodationOffer(true, Capacity.limited(1, Substitutes.none())));

        fill(event, 1, true, true);

        assertThat(reached(event)).extracting(EventCapacityReached::kind)
                .containsExactlyInAnyOrder(Kind.TRANSPORT, Kind.ACCOMMODATION);
    }

    @Test
    @DisplayName("keeps the events registered by commands next to the capacity ones")
    void keepsRegisteredEvents() {
        Event event = loadedWithBeds(1);

        fill(event, 1, false, true);

        assertThat(event.getDomainEvents()).hasSize(2);
    }
}
