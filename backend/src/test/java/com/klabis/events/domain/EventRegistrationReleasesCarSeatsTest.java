package com.klabis.events.domain;

import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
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

@DisplayName("Event registration changes release car seats")
@FixedApplicationClock(EventRegistrationReleasesCarSeatsTest.TODAY)
class EventRegistrationReleasesCarSeatsTest {

    static final String TODAY = "2026-06-03T10:00:00Z";
    private static final Instant REQUESTED = Instant.parse("2026-06-01T10:00:00Z");
    private static final LocalDate EVENT_DATE = LocalDate.of(2026, 7, 1);

    private final UserId driver = UserId.newId();
    private final MemberId driverMember = new MemberId(driver.uuid());
    private final MemberId member = new MemberId(UUID.randomUUID());
    private final MemberId other = new MemberId(UUID.randomUUID());

    private static EventRegistration registration(MemberId memberId, boolean wantsTransport, CarId car) {
        return EventRegistration.reconstruct(UUID.randomUUID(), REQUESTED,
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(memberId).siCardNumber(SiCardNumber.of("123456")).build(),
                wantsTransport ? new TransportRequest(REQUESTED, car) : null, false, null, false);
    }

    private static Event eventWith(TransportMode mode, List<Car> cars, EventRegistration... registrations) {
        return eventWith(LocalDate.of(2026, 6, 20), mode, cars, registrations);
    }

    private static Event closedEventWith(TransportMode mode, List<Car> cars, EventRegistration... registrations) {
        return eventWith(LocalDate.of(2026, 6, 2), mode, cars, registrations);
    }

    private static Event eventWith(LocalDate deadline, TransportMode mode, List<Car> cars,
                                   EventRegistration... registrations) {
        return Event.reconstruct(EventId.generate(), "Race", EVENT_DATE, "Forest", "Club", null,
                new LinkedHashSet<>(), null, RegistrationDeadlines.single(deadline),
                EventStatus.ACTIVE, null, List.of(), null, null, TransportOffer.of(mode), AccommodationOffer.none(),
                SiPolicy.defaultPolicy(), null, new ArrayList<>(List.of(registrations)), cars, null);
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

    private static Event.EditRegistrationCommand noTransport() {
        return EventEditRegistrationCommandBuilder.builder()
                .siCardNumber(SiCardNumber.of("123456")).wantsSharedTransport(false)
                .orisNote(RegistrationNote.ofNullable(null)).internalNote(RegistrationNote.ofNullable(null)).build();
    }

    @Test
    @DisplayName("a passenger who unregisters leaves the car and frees the seat")
    void passengerUnregisters() {
        Car car = aCar(driver, 2);
        Event event = eventWith(TransportMode.CARPOOL, List.of(car), registration(member, true, car.id()),
                registration(other, true, car.id()));

        event.unregisterMember(new Event.UnregisterMember(member));

        assertThat(event.findRegistration(member)).isEmpty();
        assertThat(event.transportSeating().freeSeatsOf(car.id())).isEqualTo(1);
    }

    @Test
    @DisplayName("a passenger who is excused leaves the car, the excuse's withdrawal does not seat them again")
    void passengerExcusedAndWithdrawn() {
        Car car = aCar(driver, 2);
        EventRegistration passenger = registration(member, true, car.id());
        Event event = closedEventWith(TransportMode.CARPOOL, List.of(car), passenger);

        event.excuseRegistration(member, ExcuseReason.of("Nemoc"), LocalDate.of(2026, 6, 3));

        assertThat(event.findRegistration(member).orElseThrow().transportRequest().orElseThrow().carId()).isNull();
        assertThat(event.transportSeating().freeSeatsOf(car.id())).isEqualTo(2);

        event.withdrawExcuse(member, LocalDate.of(2026, 6, 3));

        EventRegistration back = event.findRegistration(member).orElseThrow();
        assertThat(back.wantsSharedTransport()).isTrue();
        assertThat(event.transportSeating().carOf(back.id())).isEmpty();
        assertThat(event.transportSeating().freeSeatsOf(car.id())).isEqualTo(2);
    }

    @Test
    @DisplayName("a passenger excused on the event date leaves the car")
    void passengerExcusedOnEventDate() {
        Car car = aCar(driver, 2);
        Event event = closedEventWith(TransportMode.CARPOOL, List.of(car), registration(member, true, car.id()));
        setToday(EVENT_DATE);

        event.excuseRegistration(member, ExcuseReason.of("Nemoc"), EVENT_DATE);

        assertThat(event.transportSeating().freeSeatsOf(car.id())).isEqualTo(2);
    }

    @Test
    @DisplayName("a passenger who stops wanting transport leaves the car")
    void passengerStopsWantingTransport() {
        Car car = aCar(driver, 2);
        Event event = eventWith(TransportMode.CARPOOL, List.of(car), registration(member, true, car.id()));

        event.editRegistration(member, noTransport());

        assertThat(event.findRegistration(member).orElseThrow().wantsSharedTransport()).isFalse();
        assertThat(event.transportSeating().freeSeatsOf(car.id())).isEqualTo(2);
    }

    @Test
    @DisplayName("a registered driver who unregisters loses the car and the passengers are unseated")
    void driverUnregisters() {
        Car car = aCar(driver, 2);
        EventRegistration a = registration(member, true, car.id());
        EventRegistration b = registration(other, true, car.id());
        Event event = eventWith(TransportMode.CARPOOL, List.of(car), registration(driverMember, false, null), a, b);

        event.unregisterMember(new Event.UnregisterMember(driverMember));

        TransportSeating seating = event.transportSeating();
        assertThat(seating.cars()).isEmpty();
        assertThat(seating.carOf(a.id())).isEmpty();
        assertThat(seating.carOf(b.id())).isEmpty();
        assertThat(event.findRegistration(member).orElseThrow().wantsSharedTransport()).isTrue();
        assertThat(event.findRegistration(other).orElseThrow().wantsSharedTransport()).isTrue();
    }

    @Test
    @DisplayName("a registered driver who is excused loses the car, withdrawing the excuse does not restore it")
    void driverExcusedAndWithdrawn() {
        Car car = aCar(driver, 2);
        EventRegistration passenger = registration(member, true, car.id());
        Event event = closedEventWith(TransportMode.CARPOOL, List.of(car), registration(driverMember, false, null),
                passenger);

        event.excuseRegistration(driverMember, ExcuseReason.of("Nemoc"), LocalDate.of(2026, 6, 3));

        assertThat(event.getCars()).isEmpty();
        assertThat(event.transportSeating().carOf(event.findRegistration(member).orElseThrow().id())).isEmpty();

        event.withdrawExcuse(driverMember, LocalDate.of(2026, 6, 3));

        assertThat(event.getCars()).isEmpty();
        assertThat(event.findRegistration(driverMember).orElseThrow().wantsSharedTransport()).isFalse();
    }

    @Test
    @DisplayName("a registered driver excused on the event date loses the car")
    void driverExcusedOnEventDate() {
        Car car = aCar(driver, 2);
        Event event = closedEventWith(TransportMode.CARPOOL, List.of(car), registration(driverMember, false, null),
                registration(member, true, car.id()));
        setToday(EVENT_DATE);

        event.excuseRegistration(driverMember, ExcuseReason.of("Nemoc"), EVENT_DATE);

        assertThat(event.getCars()).isEmpty();
    }

    @Test
    @DisplayName("a driver who unregisters while the cars are hidden does not get the car back with the mode")
    void driverUnregistersWhileCarsHidden() {
        Car car = aCar(driver, 2);
        EventRegistration passenger = registration(member, true, car.id());
        Event event = eventWith(TransportMode.CARPOOL, List.of(car), registration(driverMember, false, null),
                passenger);
        switchMode(event, TransportOffer.of(TransportMode.NONE));

        event.unregisterMember(new Event.UnregisterMember(driverMember));
        switchMode(event, TransportOffer.of(TransportMode.CARPOOL));

        TransportSeating seating = event.transportSeating();
        assertThat(seating.cars()).isEmpty();
        assertThat(seating.carOf(event.findRegistration(member).orElseThrow().id())).isEmpty();
    }

    @Test
    @DisplayName("a driver who is excused while the cars are hidden does not get the car back with the mode")
    void driverExcusedWhileCarsHidden() {
        Car car = aCar(driver, 2);
        Event event = closedEventWith(TransportMode.CARPOOL, List.of(car), registration(driverMember, false, null),
                registration(member, true, car.id()));
        switchMode(event, TransportOffer.of(TransportMode.NONE));

        event.excuseRegistration(driverMember, ExcuseReason.of("Nemoc"), LocalDate.of(2026, 6, 3));
        switchMode(event, TransportOffer.of(TransportMode.CARPOOL));

        assertThat(event.getCars()).isEmpty();
    }
}
