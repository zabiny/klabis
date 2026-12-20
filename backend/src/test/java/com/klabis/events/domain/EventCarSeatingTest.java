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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Event car seating")
@FixedApplicationClock(EventCarSeatingTest.TODAY)
class EventCarSeatingTest {

    static final String TODAY = "2026-06-10T10:00:00Z";
    private static final Instant REQUESTED = Instant.parse("2026-06-01T10:00:00Z");
    private static final LocalDate EVENT_DATE = LocalDate.of(2026, 7, 1);

    private final UserId driver = UserId.newId();
    private final UserId otherDriver = UserId.newId();
    private final MemberId member = new MemberId(UUID.randomUUID());
    private final MemberId other = new MemberId(UUID.randomUUID());

    private static EventRegistration registration(MemberId memberId, boolean wantsTransport, CarId car,
                                                  Instant requestedAt, Excuse excuse) {
        return EventRegistration.reconstruct(UUID.randomUUID(), requestedAt,
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(memberId).siCardNumber(SiCardNumber.of("123456")).build(),
                wantsTransport ? new TransportRequest(requestedAt, car) : null, false, excuse, false);
    }

    private static Event eventWith(TransportOffer offer, EventStatus status, List<Car> cars,
                                   EventRegistration... registrations) {
        return Event.reconstruct(EventId.generate(), "Race", EVENT_DATE, "Forest", "Club", null,
                new LinkedHashSet<>(), null, RegistrationDeadlines.single(LocalDate.of(2026, 6, 5)),
                status, null, List.of(), null, null, offer, AccommodationOffer.none(),
                SiPolicy.defaultPolicy(), null, new ArrayList<>(List.of(registrations)), cars, null);
    }

    private static Event eventWith(TransportMode mode, List<Car> cars, EventRegistration... registrations) {
        return eventWith(TransportOffer.of(mode), EventStatus.ACTIVE, cars, registrations);
    }

    private static Car aCar(UserId driver, int seats) {
        return new Car(CarId.newId(), driver, new CarSeats(seats), null);
    }

    private static void setToday(LocalDate date) {
        ApplicationClock.useSource(Clock.fixed(date.atTime(10, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
    }

    private static void switchMode(Event event, TransportOffer offer) {
        event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event)).transportOffer(offer).build());
    }

    private static String seatingErrorOf(Runnable action) {
        try {
            action.run();
        } catch (CarSeatingNotAllowedException e) {
            return e.errorType();
        }
        throw new AssertionError("Expected CarSeatingNotAllowedException");
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("seating a passenger")
    class Seating {

        @Test
        @DisplayName("puts a member who wants transport into the car and takes one free seat")
        void seatsMember() {
            Car car = aCar(driver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car),
                    registration(member, true, null, REQUESTED, null));

            event.seatPassenger(car.id(), member);

            TransportSeating seating = event.transportSeating();
            EventRegistration registration = event.findRegistration(member).orElseThrow();
            assertThat(seating.carOf(registration.id())).contains(car.id());
            assertThat(seating.statusOf(registration.id())).contains(AllocationStatus.PLACE);
            assertThat(seating.freeSeatsOf(car.id())).isEqualTo(1);
        }

        @Test
        @DisplayName("works after the registration deadline up to the day before the event")
        void worksAfterDeadline() {
            Car car = aCar(driver, 1);
            Event event = eventWith(TransportMode.COMBINED, List.of(car),
                    registration(member, true, null, REQUESTED, null));
            setToday(EVENT_DATE.minusDays(1));

            event.seatPassenger(car.id(), member);

            assertThat(event.transportSeating().passengersOf(car.id())).hasSize(1);
        }

        @Test
        @DisplayName("moves a member from one car to another")
        void movesBetweenCars() {
            Car first = aCar(driver, 2);
            Car second = aCar(otherDriver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(first, second),
                    registration(member, true, first.id(), REQUESTED, null));

            event.seatPassenger(second.id(), member);

            TransportSeating seating = event.transportSeating();
            assertThat(seating.freeSeatsOf(first.id())).isEqualTo(2);
            assertThat(seating.freeSeatsOf(second.id())).isEqualTo(1);
        }

        @Test
        @DisplayName("seating a passenger into the car they already sit in changes nothing, even in a full car")
        void seatingIntoOwnCarIsNoop() {
            Car car = aCar(driver, 1);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car),
                    registration(member, true, car.id(), REQUESTED, null));

            event.seatPassenger(car.id(), member);

            assertThat(event.transportSeating().passengersOf(car.id())).hasSize(1);
        }

        @Test
        @DisplayName("keeps the time of the original transport request")
        void keepsRequestTime() {
            Car car = aCar(driver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car),
                    registration(member, true, null, REQUESTED, null));

            event.seatPassenger(car.id(), member);

            assertThat(event.findRegistration(member).orElseThrow().transportRequest().orElseThrow().requestedAt())
                    .isEqualTo(REQUESTED);
        }

        @Test
        @DisplayName("is refused for a full car")
        void refusedForFullCar() {
            Car car = aCar(driver, 1);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car),
                    registration(other, true, car.id(), REQUESTED, null),
                    registration(member, true, null, REQUESTED, null));

            assertThat(seatingErrorOf(() -> event.seatPassenger(car.id(), member)))
                    .isEqualTo("car-seating-car-full");
            assertThat(event.transportSeating().carOf(event.findRegistration(member).orElseThrow().id())).isEmpty();
        }

        @Test
        @DisplayName("is refused for a member who is not registered")
        void refusedForUnregistered() {
            Car car = aCar(driver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car));

            assertThat(seatingErrorOf(() -> event.seatPassenger(car.id(), member)))
                    .isEqualTo("car-seating-member-not-registered");
        }

        @Test
        @DisplayName("is refused for an excused member")
        void refusedForExcused() {
            Car car = aCar(driver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car),
                    registration(member, true, null, REQUESTED, new Excuse(ExcuseReason.of("Nemoc"), REQUESTED)));

            assertThat(seatingErrorOf(() -> event.seatPassenger(car.id(), member)))
                    .isEqualTo("car-seating-member-excused");
        }

        @Test
        @DisplayName("is refused for a member who does not want transport")
        void refusedWithoutTransportRequest() {
            Car car = aCar(driver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car),
                    registration(member, false, null, REQUESTED, null));

            assertThat(seatingErrorOf(() -> event.seatPassenger(car.id(), member)))
                    .isEqualTo("car-seating-member-without-transport");
        }

        @Test
        @DisplayName("is refused for a driver, also into another car")
        void refusedForDriver() {
            Car own = aCar(driver, 2);
            Car another = aCar(otherDriver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(own, another),
                    registration(new MemberId(driver.uuid()), true, null, REQUESTED, null));

            assertThat(seatingErrorOf(() -> event.seatPassenger(another.id(), new MemberId(driver.uuid()))))
                    .isEqualTo("car-seating-member-is-driver");
            assertThat(seatingErrorOf(() -> event.seatPassenger(own.id(), new MemberId(driver.uuid()))))
                    .isEqualTo("car-seating-member-is-driver");
        }

        @Test
        @DisplayName("is refused for an unknown car")
        void refusedForUnknownCar() {
            Event event = eventWith(TransportMode.CARPOOL, List.of(),
                    registration(member, true, null, REQUESTED, null));

            assertThatThrownBy(() -> event.seatPassenger(CarId.newId(), member))
                    .isInstanceOf(CarNotFoundException.class);
        }

        @Test
        @DisplayName("is refused while the mode has no cars")
        void refusedWithoutCars() {
            Car car = aCar(driver, 2);
            Event event = eventWith(TransportMode.CLUB_BUS, List.of(car),
                    registration(member, true, null, REQUESTED, null));

            assertThatThrownBy(() -> event.seatPassenger(car.id(), member))
                    .isInstanceOf(CarpoolNotAllowedException.class)
                    .extracting(e -> ((CarpoolNotAllowedException) e).errorType())
                    .isEqualTo("carpool-mode-without-cars");
        }

        @Test
        @DisplayName("is refused from the event date on and for events that are not ACTIVE")
        void refusedOutsideWindow() {
            Car car = aCar(driver, 2);
            EventRegistration registration = registration(member, true, null, REQUESTED, null);
            Event started = eventWith(TransportMode.CARPOOL, List.of(car), registration);
            Event cancelled = eventWith(TransportOffer.of(TransportMode.CARPOOL), EventStatus.CANCELLED,
                    List.of(car), registration);
            setToday(EVENT_DATE);

            assertThatThrownBy(() -> started.seatPassenger(car.id(), member))
                    .isInstanceOfSatisfying(CarpoolNotAllowedException.class,
                            e -> assertThat(e.errorType()).isEqualTo("carpool-closed-event-started"));
            setToday(EVENT_DATE.minusDays(1));
            assertThatThrownBy(() -> cancelled.seatPassenger(car.id(), member))
                    .isInstanceOfSatisfying(CarpoolNotAllowedException.class,
                            e -> assertThat(e.errorType()).isEqualTo("carpool-event-not-active"));
        }

        @Test
        @DisplayName("seating errors are business rule violations")
        void errorsAreBusinessRules() {
            assertThat(CarSeatingNotAllowedException.carFull()).isInstanceOf(BusinessRuleViolationException.class);
        }
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("unseating a passenger")
    class Unseating {

        @Test
        @DisplayName("takes the member out of the car; the member keeps wanting transport")
        void unseatsMember() {
            Car car = aCar(driver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car),
                    registration(member, true, car.id(), REQUESTED, null));

            event.unseatPassenger(car.id(), member);

            EventRegistration registration = event.findRegistration(member).orElseThrow();
            assertThat(registration.wantsSharedTransport()).isTrue();
            assertThat(event.transportSeating().carOf(registration.id())).isEmpty();
            assertThat(event.transportSeating().statusOf(registration.id())).contains(AllocationStatus.NONE);
            assertThat(event.transportSeating().freeSeatsOf(car.id())).isEqualTo(2);
        }

        @Test
        @DisplayName("is refused for a member who does not sit in that car")
        void refusedForOtherCar() {
            Car car = aCar(driver, 2);
            Car another = aCar(otherDriver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car, another),
                    registration(member, true, another.id(), REQUESTED, null));

            assertThat(seatingErrorOf(() -> event.unseatPassenger(car.id(), member)))
                    .isEqualTo("car-seating-passenger-not-in-car");
        }

        @Test
        @DisplayName("is refused from the event date on")
        void refusedFromEventDate() {
            Car car = aCar(driver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car),
                    registration(member, true, car.id(), REQUESTED, null));
            setToday(EVENT_DATE);

            assertThatThrownBy(() -> event.unseatPassenger(car.id(), member))
                    .isInstanceOf(CarpoolNotAllowedException.class);
        }

        @Test
        @DisplayName("is refused for an unknown car")
        void refusedForUnknownCar() {
            Event event = eventWith(TransportMode.CARPOOL, List.of(),
                    registration(member, true, null, REQUESTED, null));

            assertThatThrownBy(() -> event.unseatPassenger(CarId.newId(), member))
                    .isInstanceOf(CarNotFoundException.class);
        }
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("bus and cars in the COMBINED mode")
    class Combined {

        private final TransportOffer busOfOne =
                TransportOffer.of(TransportMode.COMBINED, Capacity.limited(1, Substitutes.limited(1)));

        @Test
        @DisplayName("seating the member with the bus seat in a car frees it for the substitute")
        void seatingFreesBusSeat() {
            Car car = aCar(driver, 1);
            EventRegistration a = registration(member, true, null, REQUESTED, null);
            EventRegistration b = registration(other, true, null, REQUESTED.plusSeconds(1), null);
            Event event = eventWith(busOfOne, EventStatus.ACTIVE, List.of(car), a, b);
            assertThat(event.transportSeating().statusOf(b.id())).contains(AllocationStatus.SUBSTITUTE);

            event.seatPassenger(car.id(), member);

            TransportSeating seating = event.transportSeating();
            assertThat(seating.carOf(a.id())).contains(car.id());
            assertThat(seating.statusOf(b.id())).contains(AllocationStatus.PLACE);
        }

        @Test
        @DisplayName("leaving the car returns the member to the original place in the bus order")
        void leavingReturnsToBusOrder() {
            Car car = aCar(driver, 1);
            EventRegistration a = registration(member, true, car.id(), REQUESTED, null);
            EventRegistration b = registration(other, true, null, REQUESTED.plusSeconds(1), null);
            Event event = eventWith(busOfOne, EventStatus.ACTIVE, List.of(car), a, b);
            assertThat(event.transportSeating().statusOf(b.id())).contains(AllocationStatus.PLACE);

            event.unseatPassenger(car.id(), member);

            TransportSeating seating = event.transportSeating();
            assertThat(seating.statusOf(a.id())).contains(AllocationStatus.PLACE);
            assertThat(seating.statusOf(b.id())).contains(AllocationStatus.SUBSTITUTE);
        }
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("cars across transport mode changes")
    class ModeChanges {

        @Test
        @DisplayName("cars and seating return after switching the mode away and back")
        void carsReturn() {
            Car car = aCar(driver, 2);
            EventRegistration passenger = registration(member, true, car.id(), REQUESTED, null);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car), passenger);

            switchMode(event, TransportOffer.of(TransportMode.NONE));
            assertThat(event.transportSeating().cars()).isEmpty();
            switchMode(event, TransportOffer.of(TransportMode.CARPOOL));

            TransportSeating seating = event.transportSeating();
            assertThat(seating.cars()).containsExactly(car);
            assertThat(seating.carOf(passenger.id())).contains(car.id());
        }

        @Test
        @DisplayName("passengers of hidden cars go through the bus order by their original request time")
        void hiddenPassengersInBusOrder() {
            Car car = aCar(driver, 2);
            EventRegistration a = registration(member, true, car.id(), REQUESTED, null);
            EventRegistration b = registration(other, true, null, REQUESTED.plusSeconds(1), null);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car), a, b);

            switchMode(event, 
                    TransportOffer.of(TransportMode.CLUB_BUS, Capacity.limited(1, Substitutes.limited(1))));

            TransportSeating seating = event.transportSeating();
            assertThat(seating.statusOf(a.id())).contains(AllocationStatus.PLACE);
            assertThat(seating.statusOf(b.id())).contains(AllocationStatus.SUBSTITUTE);
        }

        @Test
        @DisplayName("a registered driver has no transport request while the cars are hidden")
        void driverHasNoRequestWhileHidden() {
            Event event = eventWith(TransportMode.CARPOOL, List.of(),
                    registration(new MemberId(driver.uuid()), true, null, REQUESTED, null));
            event.offerCar(driver, new CarSeats(2), null);

            switchMode(event, TransportOffer.of(TransportMode.CLUB_BUS));

            assertThat(event.findRegistration(new MemberId(driver.uuid())).orElseThrow().wantsSharedTransport())
                    .isFalse();
            assertThat(event.transportSeating().registrationIds()).isEmpty();
        }
    }
}
