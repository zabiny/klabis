package com.klabis.events.domain;

import com.klabis.common.FixedApplicationClock;
import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Offering a car through the registration")
@FixedApplicationClock(EventRegistrationCarOfferTest.TODAY)
class EventRegistrationCarOfferTest {

    static final String TODAY = "2026-06-01T10:00:00Z";
    private static final Instant REQUESTED = Instant.parse("2026-05-30T10:00:00Z");
    private static final LocalDate EVENT_DATE = LocalDate.of(2026, 7, 1);

    private final MemberId driver = new MemberId(UUID.randomUUID());
    private final MemberId passenger = new MemberId(UUID.randomUUID());
    private final UserId driverUser = new UserId(driver.uuid());
    private final UserId someoneElse = UserId.newId();

    private static EventRegistration registration(MemberId memberId, CarId carId, boolean wantsTransport) {
        return EventRegistration.reconstruct(UUID.randomUUID(), REQUESTED,
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(memberId).siCardNumber(SiCardNumber.of("123456")).build(),
                wantsTransport ? new TransportRequest(REQUESTED, carId) : null, false, null, false);
    }

    private static Event event(TransportMode mode, List<Car> cars, EventRegistration... registrations) {
        return Event.reconstruct(EventId.generate(), "Race", EVENT_DATE, "Forest", "Club", null,
                new LinkedHashSet<>(), null, RegistrationDeadlines.single(LocalDate.of(2026, 6, 20)),
                EventStatus.ACTIVE, null, List.of(), null, null, TransportOffer.of(mode), AccommodationOffer.none(),
                SiPolicy.defaultPolicy(), null, new ArrayList<>(List.of(registrations)), cars, null);
    }

    private static Event.RegisterCommand register(boolean wantsTransport, CarSeats seats) {
        return EventRegisterCommandBuilder.builder().siCardNumber("123456")
                .wantsSharedTransport(wantsTransport).offeredCarSeats(seats).build();
    }

    private static Event.EditRegistrationCommand edit(boolean wantsTransport, CarSeats seats) {
        return EventEditRegistrationCommandBuilder.builder().siCardNumber(SiCardNumber.of("123456"))
                .wantsSharedTransport(wantsTransport).offeredCarSeats(seats).build();
    }

    private Car carOf(Event event) {
        return event.getCars().stream().filter(car -> car.isDrivenBy(driverUser)).findFirst().orElseThrow();
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("registering")
    class Registering {

        @Test
        @DisplayName("creates the member's car and registers them without transport request")
        void createsCar() {
            Event event = event(TransportMode.CARPOOL, List.of());

            event.registerMember(driver, register(false, new CarSeats(3)), AllowedRegistrationWindow.REGULAR,
                    driverUser);

            assertThat(event.getCars()).singleElement().satisfies(car -> {
                assertThat(car.driver()).isEqualTo(driverUser);
                assertThat(car.seats()).isEqualTo(new CarSeats(3));
            });
            assertThat(event.findRegistration(driver).orElseThrow().wantsSharedTransport()).isFalse();
        }

        @Test
        @DisplayName("drops a transport request ticked together with the car offer")
        void dropsTransportRequest() {
            Event event = event(TransportMode.COMBINED, List.of());

            event.registerMember(driver, register(true, new CarSeats(2)), AllowedRegistrationWindow.REGULAR,
                    driverUser);

            assertThat(event.findRegistration(driver).orElseThrow().wantsSharedTransport()).isFalse();
            assertThat(event.getCars()).hasSize(1);
        }

        @Test
        @DisplayName("of a member who already offered a car keeps the car and gives them no transport request")
        void keepsExistingCarWithoutOffer() {
            Car existing = new Car(CarId.newId(), driverUser, new CarSeats(2), "7:00");
            Event event = event(TransportMode.CARPOOL, List.of(existing));

            event.registerMember(driver, register(true, null), AllowedRegistrationWindow.REGULAR, driverUser);

            assertThat(event.getCars()).containsExactly(existing);
            assertThat(event.findRegistration(driver).orElseThrow().wantsSharedTransport()).isFalse();
        }

        @Test
        @DisplayName("with a car offer updates the member's existing car instead of failing")
        void updatesExistingCar() {
            Car existing = new Car(CarId.newId(), driverUser, new CarSeats(2), "7:00");
            Event event = event(TransportMode.CARPOOL, List.of(existing));

            event.registerMember(driver, register(false, new CarSeats(4)), AllowedRegistrationWindow.REGULAR,
                    driverUser);

            assertThat(event.getCars()).singleElement().satisfies(car -> {
                assertThat(car.id()).isEqualTo(existing.id());
                assertThat(car.seats()).isEqualTo(new CarSeats(4));
                assertThat(car.note()).isEqualTo("7:00");
            });
            assertThat(event.findRegistration(driver).orElseThrow().wantsSharedTransport()).isFalse();
        }

        @Test
        @DisplayName("is refused for somebody else's registration")
        void refusedForSomeoneElse() {
            Event event = event(TransportMode.CARPOOL, List.of());

            assertThatThrownBy(() -> event.registerMember(driver, register(false, new CarSeats(3)),
                    AllowedRegistrationWindow.REGULAR, someoneElse))
                    .isInstanceOf(CarpoolNotAllowedException.class)
                    .extracting(e -> ((CarpoolNotAllowedException) e).errorType())
                    .isEqualTo("carpool-car-only-own-registration");
            assertThat(event.findRegistration(driver)).isEmpty();
            assertThat(event.getCars()).isEmpty();
        }

        @Test
        @DisplayName("is refused without a known actor")
        void refusedWithoutActor() {
            Event event = event(TransportMode.CARPOOL, List.of());

            assertThatThrownBy(() -> event.registerMember(driver, register(false, new CarSeats(3))))
                    .isInstanceOf(CarpoolNotAllowedException.class);
        }

        @Test
        @DisplayName("is refused when the mode has no cars")
        void refusedInModeWithoutCars() {
            Event event = event(TransportMode.CLUB_BUS, List.of());

            assertThatThrownBy(() -> event.registerMember(driver, register(false, new CarSeats(3)),
                    AllowedRegistrationWindow.REGULAR, driverUser))
                    .isInstanceOf(CarpoolNotAllowedException.class)
                    .extracting(e -> ((CarpoolNotAllowedException) e).errorType())
                    .isEqualTo("carpool-mode-without-cars");
            assertThat(event.findRegistration(driver)).isEmpty();
        }
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("editing")
    class Editing {

        @Test
        @DisplayName("by the member creates a car and removes their transport request")
        void createsCarForRegisteredMember() {
            Event event = event(TransportMode.CARPOOL, List.of(), registration(driver, null, true));

            event.editRegistration(driver, edit(false, new CarSeats(3)), AllowedRegistrationWindow.REGULAR,
                    driverUser);

            assertThat(carOf(event).seats()).isEqualTo(new CarSeats(3));
            assertThat(event.findRegistration(driver).orElseThrow().wantsSharedTransport()).isFalse();
        }

        @Test
        @DisplayName("by the member changes the seats of their car")
        void changesSeats() {
            Car car = new Car(CarId.newId(), driverUser, new CarSeats(3), "note");
            Event event = event(TransportMode.CARPOOL, List.of(car), registration(driver, null, false));

            event.editRegistration(driver, edit(false, new CarSeats(4)), AllowedRegistrationWindow.REGULAR,
                    driverUser);

            assertThat(carOf(event).seats()).isEqualTo(new CarSeats(4));
            assertThat(carOf(event).id()).isEqualTo(car.id());
            assertThat(carOf(event).note()).isEqualTo("note");
        }

        @Test
        @DisplayName("by the member cannot lower the seats below the passengers")
        void refusesSeatsBelowPassengers() {
            Car car = new Car(CarId.newId(), driverUser, new CarSeats(3), null);
            Event event = event(TransportMode.CARPOOL, List.of(car), registration(driver, null, false),
                    registration(passenger, car.id(), true),
                    registration(new MemberId(UUID.randomUUID()), car.id(), true));

            assertThatThrownBy(() -> event.editRegistration(driver, edit(false, new CarSeats(1)),
                    AllowedRegistrationWindow.REGULAR, driverUser))
                    .isInstanceOf(CarSeatsBelowPassengersException.class);
            assertThat(carOf(event).seats()).isEqualTo(new CarSeats(3));
        }

        @Test
        @DisplayName("by the driver switching to wanting transport cancels the car and unseats its passengers")
        void switchingAwayCancelsCar() {
            Car car = new Car(CarId.newId(), driverUser, new CarSeats(3), null);
            Event event = event(TransportMode.CARPOOL, List.of(car), registration(driver, null, false),
                    registration(passenger, car.id(), true));

            event.editRegistration(driver, edit(true, null), AllowedRegistrationWindow.REGULAR, driverUser);

            assertThat(event.getCars()).isEmpty();
            assertThat(event.findRegistration(driver).orElseThrow().wantsSharedTransport()).isTrue();
            EventRegistration unseated = event.findRegistration(passenger).orElseThrow();
            assertThat(unseated.transportRequest().orElseThrow().carId()).isNull();
            assertThat(unseated.wantsSharedTransport()).isTrue();
        }

        @Test
        @DisplayName("by the driver switching to no transport cancels the car")
        void switchingToNoTransportCancelsCar() {
            Car car = new Car(CarId.newId(), driverUser, new CarSeats(3), null);
            Event event = event(TransportMode.COMBINED, List.of(car), registration(driver, null, false));

            event.editRegistration(driver, edit(false, null), AllowedRegistrationWindow.REGULAR, driverUser);

            assertThat(event.getCars()).isEmpty();
        }

        @Test
        @DisplayName("by someone else keeps the driver's car and choice")
        void someoneElseKeepsCar() {
            Car car = new Car(CarId.newId(), driverUser, new CarSeats(3), null);
            Event event = event(TransportMode.CARPOOL, List.of(car), registration(driver, null, false),
                    registration(passenger, car.id(), true));

            event.editRegistration(driver, edit(true, null), AllowedRegistrationWindow.REGULAR, someoneElse);

            assertThat(carOf(event).seats()).isEqualTo(new CarSeats(3));
            assertThat(event.findRegistration(driver).orElseThrow().wantsSharedTransport()).isFalse();
            assertThat(event.transportSeating().passengersOf(car.id())).hasSize(1);
        }

        @Test
        @DisplayName("by someone else cannot make the member offer a car")
        void someoneElseCannotOfferCar() {
            Event event = event(TransportMode.CARPOOL, List.of(), registration(driver, null, false));

            assertThatThrownBy(() -> event.editRegistration(driver, edit(false, new CarSeats(2)),
                    AllowedRegistrationWindow.REGULAR, someoneElse))
                    .isInstanceOf(CarpoolNotAllowedException.class)
                    .extracting(e -> ((CarpoolNotAllowedException) e).errorType())
                    .isEqualTo("carpool-car-only-own-registration");
            assertThat(event.getCars()).isEmpty();
        }

        @Test
        @DisplayName("by someone else still changes the other values of a driver's registration")
        void someoneElseChangesOtherValues() {
            Car car = new Car(CarId.newId(), driverUser, new CarSeats(3), null);
            Event event = event(TransportMode.CARPOOL, List.of(car), registration(driver, null, false));

            event.editRegistration(driver, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("654321")).orisNote(RegistrationNote.ofNullable("hi")).build(),
                    AllowedRegistrationWindow.REGULAR, someoneElse);

            assertThat(event.findRegistration(driver).orElseThrow().siCardNumber())
                    .isEqualTo(SiCardNumber.of("654321"));
            assertThat(event.getCars()).hasSize(1);
        }

        @Test
        @DisplayName("choosing transport in the mode CARPOOL is recorded")
        void transportChoiceInCarpool() {
            Event event = event(TransportMode.CARPOOL, List.of(), registration(passenger, null, false));

            event.editRegistration(passenger, edit(true, null), AllowedRegistrationWindow.REGULAR,
                    new UserId(passenger.uuid()));

            assertThat(event.findRegistration(passenger).orElseThrow().wantsSharedTransport()).isTrue();
        }
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("seating derived for the registrations")
    class Seating {

        @Test
        @DisplayName("reports statuses without a bus capacity in a mode with cars, names the driver and counts free seats")
        void reportsCarStatuses() {
            Car car = new Car(CarId.newId(), driverUser, new CarSeats(3), null);
            MemberId waiting = new MemberId(UUID.randomUUID());
            Event event = event(TransportMode.CARPOOL, List.of(car), registration(driver, null, false),
                    registration(passenger, car.id(), true), registration(waiting, null, true));

            TransportSeating seating = event.transportSeating();
            EventRegistration passengerRegistration = event.findRegistration(passenger).orElseThrow();
            EventRegistration waitingRegistration = event.findRegistration(waiting).orElseThrow();
            UUID passengerId = passengerRegistration.id();
            UUID waitingId = waitingRegistration.id();

            assertThat(seating.shownStatusOf(passengerRegistration)).contains(AllocationStatus.PLACE);
            assertThat(seating.shownStatusOf(waitingRegistration)).contains(AllocationStatus.NONE);
            assertThat(seating.driverOf(passengerId)).contains(driverUser);
            assertThat(seating.driverOf(waitingId)).isEmpty();
            assertThat(seating.carFreeSeats()).isEqualTo(2);
            assertThat(seating.allowsCars()).isTrue();
        }

        @Test
        @DisplayName("reports no status without a bus capacity in a mode without cars")
        void noStatusWithoutCars() {
            Event event = event(TransportMode.CLUB_BUS, List.of(), registration(passenger, null, true));

            assertThat(event.transportSeating().shownStatusOf(event.findRegistration(passenger).orElseThrow()))
                    .isEmpty();
            assertThat(event.transportSeating().allowsCars()).isFalse();
        }
    }
}
