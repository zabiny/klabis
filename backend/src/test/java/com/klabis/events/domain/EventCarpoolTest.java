package com.klabis.events.domain;

import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Event carpool")
@FixedApplicationClock(EventCarpoolTest.TODAY)
class EventCarpoolTest {

    static final String TODAY = "2026-06-10T10:00:00Z";
    private static final Instant REQUESTED = Instant.parse("2026-06-01T10:00:00Z");
    private static final LocalDate EVENT_DATE = LocalDate.of(2026, 7, 1);
    private static final LocalDate DEADLINE_PASSED = LocalDate.of(2026, 6, 5);

    private final UserId driver = UserId.newId();
    private final UserId otherDriver = UserId.newId();

    private static Event.CreateEvent createCommand(TransportOffer offer) {
        return EventCreateEventBuilder.builder()
                .name("Race").eventDate(EVENT_DATE).location("Forest").organizer("Club")
                .registrationDeadlines(RegistrationDeadlines.single(DEADLINE_PASSED))
                .transportOffer(offer)
                .build();
    }

    private static Event activeEvent(TransportMode mode) {
        Event event = Event.create(createCommand(TransportOffer.of(mode)));
        event.publish();
        return event;
    }

    private static MemberId memberOf(UserId user) {
        return new MemberId(user.uuid());
    }

    private static EventRegistration registration(MemberId memberId, boolean wantsTransport, CarId car,
                                                  Instant requestedAt, Excuse excuse) {
        return EventRegistration.reconstruct(UUID.randomUUID(), requestedAt,
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(memberId).siCardNumber(SiCardNumber.of("123456")).build(),
                wantsTransport ? new TransportRequest(requestedAt, car) : null, false, excuse, false);
    }

    private static Event eventWith(TransportMode mode, List<Car> cars, EventRegistration... registrations) {
        return Event.reconstruct(EventId.generate(), "Race", EVENT_DATE, "Forest", "Club", null,
                new java.util.LinkedHashSet<>(), null, RegistrationDeadlines.single(DEADLINE_PASSED),
                EventStatus.ACTIVE, null, List.of(), null, null, TransportOffer.of(mode), AccommodationOffer.none(),
                SiPolicy.defaultPolicy(), null, new ArrayList<>(List.of(registrations)), cars, null);
    }

    private static Car aCar(UserId driver, int seats) {
        return new Car(CarId.newId(), driver, new CarSeats(seats), null);
    }

    private static void setToday(LocalDate date) {
        ApplicationClock.useSource(Clock.fixed(date.atTime(10, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
    }

    private static String errorTypeOf(Runnable action) {
        try {
            action.run();
        } catch (CarpoolNotAllowedException e) {
            return e.errorType();
        }
        throw new AssertionError("Expected CarpoolNotAllowedException");
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("offering a car")
    class Offering {

        @Test
        @DisplayName("creates a car of the driver with seats and a note in the CARPOOL mode")
        void offersInCarpool() {
            Event event = activeEvent(TransportMode.CARPOOL);

            Car car = event.offerCar(driver, new CarSeats(3), "odjezd 7:00 Hlinky");

            assertThat(event.getCars()).containsExactly(car);
            assertThat(car.isDrivenBy(driver)).isTrue();
            assertThat(car.isDrivenBy(otherDriver)).isFalse();
            assertThat(car.seats()).isEqualTo(new CarSeats(3));
            assertThat(car.note()).isEqualTo("odjezd 7:00 Hlinky");
            assertThat(event.transportSeating().freeSeatsOf(car.id())).isEqualTo(3);
        }

        @Test
        @DisplayName("works in the COMBINED mode and keeps a blank note as no note")
        void offersInCombined() {
            Event event = activeEvent(TransportMode.COMBINED);

            Car car = event.offerCar(driver, new CarSeats(1), "  ");

            assertThat(car.note()).isNull();
        }

        @Test
        @DisplayName("is possible for a driver who is not registered, after the registration deadline")
        void offersWithoutRegistrationAfterDeadline() {
            Event event = activeEvent(TransportMode.CARPOOL);

            event.offerCar(driver, new CarSeats(3), null);

            assertThat(event.getCars()).hasSize(1);
            assertThat(event.getRegistrations()).isEmpty();
        }

        @Test
        @DisplayName("is refused in modes without cars")
        void refusedWithoutCars() {
            for (TransportMode mode : List.of(TransportMode.NONE, TransportMode.CLUB_BUS)) {
                Event event = activeEvent(mode);

                assertThat(errorTypeOf(() -> event.offerCar(driver, new CarSeats(2), null)))
                        .isEqualTo("carpool-mode-without-cars");
                assertThat(event.getCars()).isEmpty();
            }
        }

        @Test
        @DisplayName("is refused for a second car of the same driver")
        void refusedForSecondCar() {
            Event event = activeEvent(TransportMode.CARPOOL);
            event.offerCar(driver, new CarSeats(2), null);

            assertThat(errorTypeOf(() -> event.offerCar(driver, new CarSeats(2), null)))
                    .isEqualTo("carpool-already-driver");
            assertThat(event.canOfferCar(driver)).isFalse();
            assertThat(event.canOfferCar(otherDriver)).isTrue();
        }

        @Test
        @DisplayName("is refused for an excused member")
        void refusedForExcusedMember() {
            Event event = eventWith(TransportMode.CARPOOL, List.of(),
                    registration(memberOf(driver), true, null, REQUESTED,
                            new Excuse(ExcuseReason.of("Nemoc"), REQUESTED)));

            assertThat(errorTypeOf(() -> event.offerCar(driver, new CarSeats(2), null)))
                    .isEqualTo("carpool-driver-excused");
            assertThat(event.canOfferCar(driver)).isFalse();
        }

        @Test
        @DisplayName("is refused outside of an ACTIVE event")
        void refusedOutsideActiveEvent() {
            Event draft = Event.create(createCommand(TransportOffer.of(TransportMode.CARPOOL)));

            assertThat(errorTypeOf(() -> draft.offerCar(driver, new CarSeats(2), null)))
                    .isEqualTo("carpool-event-not-active");
        }

        @Test
        @DisplayName("is possible up to the day before the event and refused from the event date")
        void timeWindow() {
            Event event = activeEvent(TransportMode.CARPOOL);

            setToday(EVENT_DATE.minusDays(1));
            event.offerCar(driver, new CarSeats(2), null);

            setToday(EVENT_DATE);
            assertThat(errorTypeOf(() -> event.offerCar(otherDriver, new CarSeats(2), null)))
                    .isEqualTo("carpool-closed-event-started");
            assertThat(event.canOfferCar(otherDriver)).isFalse();
            assertThat(event.isCarpoolOpen()).isFalse();
        }

        @Test
        @DisplayName("stops a registered driver from wanting transport, also after the registration deadline")
        void removesTransportRequestOfDriver() {
            Event event = eventWith(TransportMode.CARPOOL, List.of(),
                    registration(memberOf(driver), true, null, REQUESTED, null));

            event.offerCar(driver, new CarSeats(2), null);

            EventRegistration registration = event.findRegistration(memberOf(driver)).orElseThrow();
            assertThat(registration.wantsSharedTransport()).isFalse();
            assertThat(event.transportSeating().requesters()).isEmpty();
        }

        @Test
        @DisplayName("makes a passenger of another car leave it")
        void passengerLeavesOtherCar() {
            Car other = aCar(otherDriver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(other),
                    registration(memberOf(driver), true, other.id(), REQUESTED, null));
            assertThat(event.transportSeating().freeSeatsOf(other.id())).isEqualTo(1);

            event.offerCar(driver, new CarSeats(2), null);

            assertThat(event.transportSeating().freeSeatsOf(other.id())).isEqualTo(2);
        }

        @Test
        @DisplayName("rejects fewer than one seat")
        void rejectsZeroSeats() {
            assertThatThrownBy(() -> new CarSeats(0)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("changing a car")
    class Changing {

        @Test
        @DisplayName("changes seats and note")
        void changesSeatsAndNote() {
            Event event = activeEvent(TransportMode.CARPOOL);
            Car car = event.offerCar(driver, new CarSeats(2), null);

            event.changeCar(car.id(), new CarSeats(3), "odjezd 7:00");

            Car changed = event.findCar(car.id()).orElseThrow();
            assertThat(changed.seats()).isEqualTo(new CarSeats(3));
            assertThat(changed.note()).isEqualTo("odjezd 7:00");
            assertThat(changed.isDrivenBy(driver)).isTrue();
        }

        @Test
        @DisplayName("cannot go below the seated passengers but may equal them")
        void seatsBelowPassengers() {
            Car car = aCar(driver, 3);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car),
                    registration(new MemberId(UUID.randomUUID()), true, car.id(), REQUESTED, null),
                    registration(new MemberId(UUID.randomUUID()), true, car.id(), REQUESTED, null),
                    registration(new MemberId(UUID.randomUUID()), true, car.id(), REQUESTED, null));

            assertThatThrownBy(() -> event.changeCar(car.id(), new CarSeats(2), null))
                    .isInstanceOfSatisfying(CarSeatsBelowPassengersException.class, e -> {
                        assertThat(e.messageParameters()).containsEntry("passengers", 3);
                        assertThat(e.field()).isEqualTo("seats");
                    });
            event.changeCar(car.id(), new CarSeats(3), null);
        }

        @Test
        @DisplayName("is refused for an unknown car")
        void unknownCar() {
            Event event = activeEvent(TransportMode.CARPOOL);

            assertThatThrownBy(() -> event.changeCar(CarId.newId(), new CarSeats(2), null))
                    .isInstanceOf(CarNotFoundException.class);
        }

        @Test
        @DisplayName("is refused from the event date")
        void refusedFromEventDate() {
            Car car = aCar(driver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car));
            setToday(EVENT_DATE);

            assertThat(errorTypeOf(() -> event.changeCar(car.id(), new CarSeats(3), null)))
                    .isEqualTo("carpool-closed-event-started");
        }

        @Test
        @DisplayName("is refused while the mode has no cars")
        void refusedWithoutCars() {
            Car car = aCar(driver, 2);
            Event event = eventWith(TransportMode.CLUB_BUS, List.of(car));

            assertThat(errorTypeOf(() -> event.changeCar(car.id(), new CarSeats(3), null)))
                    .isEqualTo("carpool-mode-without-cars");
        }
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("cancelling a car")
    class Cancelling {

        @Test
        @DisplayName("removes the car and unseats its passengers who keep wanting transport")
        void unseatsPassengers() {
            Car car = aCar(driver, 2);
            MemberId first = new MemberId(UUID.randomUUID());
            MemberId second = new MemberId(UUID.randomUUID());
            Event event = eventWith(TransportMode.CARPOOL, List.of(car),
                    registration(first, true, car.id(), REQUESTED, null),
                    registration(second, true, car.id(), REQUESTED, null));

            event.cancelCar(car.id());

            assertThat(event.getCars()).isEmpty();
            for (MemberId member : List.of(first, second)) {
                EventRegistration registration = event.findRegistration(member).orElseThrow();
                assertThat(registration.wantsSharedTransport()).isTrue();
                assertThat(registration.transportRequest().orElseThrow().carId()).isNull();
                assertThat(event.transportSeating().statusOf(registration.id())).contains(AllocationStatus.NONE);
            }
        }

        @Test
        @DisplayName("is refused for an unknown car")
        void unknownCar() {
            Event event = activeEvent(TransportMode.CARPOOL);

            assertThatThrownBy(() -> event.cancelCar(CarId.newId())).isInstanceOf(CarNotFoundException.class);
        }

        @Test
        @DisplayName("is refused from the event date")
        void refusedFromEventDate() {
            Car car = aCar(driver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car));
            setToday(EVENT_DATE);

            assertThat(errorTypeOf(() -> event.cancelCar(car.id()))).isEqualTo("carpool-closed-event-started");
        }
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("seating with cars")
    class Seating {

        @Test
        @DisplayName("a car passenger has a place in the car and a free-seat count follows the passengers")
        void passengerHasPlace() {
            Car car = aCar(driver, 3);
            EventRegistration passenger = registration(new MemberId(UUID.randomUUID()), true, car.id(), REQUESTED, null);
            EventRegistration waiting = registration(new MemberId(UUID.randomUUID()), true, null, REQUESTED.plusSeconds(1), null);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car), passenger, waiting);

            TransportSeating seating = event.transportSeating();

            assertThat(seating.statusOf(passenger.id())).contains(AllocationStatus.PLACE);
            assertThat(seating.carOf(passenger.id())).contains(car.id());
            assertThat(seating.statusOf(waiting.id())).contains(AllocationStatus.NONE);
            assertThat(seating.carOf(waiting.id())).isEmpty();
            assertThat(seating.passengersOf(car.id())).containsExactly(passenger);
            assertThat(seating.freeSeatsOf(car.id())).isEqualTo(2);
            assertThat(seating.requesters()).extracting(SharedServiceView.Requester::registration)
                    .containsExactly(passenger, waiting);
        }

        @Test
        @DisplayName("in the COMBINED mode a car passenger leaves the bus order and the next member moves up")
        void carPassengerLeavesBusOrder() {
            Car car = aCar(driver, 3);
            EventRegistration inCar = registration(new MemberId(UUID.randomUUID()), true, car.id(), REQUESTED, null);
            EventRegistration second = registration(new MemberId(UUID.randomUUID()), true, null, REQUESTED.plusSeconds(1), null);
            EventRegistration third = registration(new MemberId(UUID.randomUUID()), true, null, REQUESTED.plusSeconds(2), null);
            Event event = Event.reconstruct(EventId.generate(), "Race", EVENT_DATE, "Forest", "Club", null,
                    new java.util.LinkedHashSet<>(), null, RegistrationDeadlines.single(DEADLINE_PASSED),
                    EventStatus.ACTIVE, null, List.of(), null, null,
                    TransportOffer.of(TransportMode.COMBINED, Capacity.limited(1, Substitutes.limited(1))), AccommodationOffer.none(),
                    SiPolicy.defaultPolicy(), null, new ArrayList<>(List.of(inCar, second, third)),
                    List.of(car), null);

            TransportSeating seating = event.transportSeating();

            assertThat(seating.statusOf(inCar.id())).contains(AllocationStatus.PLACE);
            assertThat(seating.statusOf(second.id())).contains(AllocationStatus.PLACE);
            assertThat(seating.statusOf(third.id())).contains(AllocationStatus.SUBSTITUTE);
        }

        @Test
        @DisplayName("totals include car seats, car passengers and the missing seats")
        void totalsIncludeCars() {
            Car first = aCar(driver, 3);
            Car second = aCar(otherDriver, 2);
            List<EventRegistration> registrations = new ArrayList<>();
            registrations.add(registration(new MemberId(UUID.randomUUID()), true, first.id(), REQUESTED, null));
            for (int i = 0; i < 6; i++) {
                registrations.add(registration(new MemberId(UUID.randomUUID()), true, null, REQUESTED.plusSeconds(i + 1), null));
            }
            Event event = eventWith(TransportMode.CARPOOL, List.of(first, second),
                    registrations.toArray(EventRegistration[]::new));

            ServiceTotals totals = event.transportSeating().totals();

            assertThat(totals.capacity()).isEqualTo(5);
            assertThat(totals.taken()).isEqualTo(1);
            assertThat(totals.free()).isEqualTo(4);
            assertThat(totals.missing()).isEqualTo(2);
            assertThat(totals.interested()).isEqualTo(7);
        }

        @Test
        @DisplayName("an unlimited bus leaves no seats missing")
        void unlimitedBusNoMissing() {
            Car car = aCar(driver, 1);
            Event event = eventWith(TransportMode.COMBINED, List.of(car),
                    registration(new MemberId(UUID.randomUUID()), true, null, REQUESTED, null));

            ServiceTotals totals = event.transportSeating().totals();

            assertThat(totals.capacity()).isNull();
            assertThat(totals.missing()).isZero();
        }

        @Test
        @DisplayName("hidden cars are ignored: passengers go through the bus order and drivers have no request")
        void hiddenCarsIgnored() {
            Car car = aCar(driver, 3);
            EventRegistration passenger = registration(new MemberId(UUID.randomUUID()), true, car.id(), REQUESTED, null);
            EventRegistration other = registration(new MemberId(UUID.randomUUID()), true, null, REQUESTED.plusSeconds(1), null);
            Event event = Event.reconstruct(EventId.generate(), "Race", EVENT_DATE, "Forest", "Club", null,
                    new java.util.LinkedHashSet<>(), null, RegistrationDeadlines.single(DEADLINE_PASSED),
                    EventStatus.ACTIVE, null, List.of(), null, null,
                    TransportOffer.of(TransportMode.CLUB_BUS, Capacity.limited(1, Substitutes.limited(1))), AccommodationOffer.none(),
                    SiPolicy.defaultPolicy(), null, new ArrayList<>(List.of(passenger, other)), List.of(car), null);

            TransportSeating seating = event.transportSeating();

            assertThat(seating.cars()).isEmpty();
            assertThat(seating.carOf(passenger.id())).isEmpty();
            assertThat(seating.statusOf(passenger.id())).contains(AllocationStatus.PLACE);
            assertThat(seating.statusOf(other.id())).contains(AllocationStatus.SUBSTITUTE);
            assertThat(event.getCars()).containsExactly(car);
        }
    }

    @Test
    @DisplayName("business rule violations of the carpool are business rule violations")
    void carpoolErrorsAreBusinessRules() {
        assertThat(CarpoolNotAllowedException.modeWithoutCars()).isInstanceOf(BusinessRuleViolationException.class);
    }
}
