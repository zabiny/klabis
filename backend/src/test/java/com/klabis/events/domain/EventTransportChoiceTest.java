package com.klabis.events.domain;

import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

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
import static org.assertj.core.api.Assertions.tuple;

@DisplayName("Transport choice of a member")
@FixedApplicationClock(EventTransportChoiceTest.TODAY)
class EventTransportChoiceTest {

    static final String TODAY = "2026-06-03T10:00:00Z";
    private static final LocalDate EVENT_DATE = LocalDate.of(2026, 7, 1);
    private static final Instant REGISTERED_AT = Instant.parse("2026-06-01T10:00:00Z");

    private static final TransportChoice NO_TRANSPORT = new TransportChoice.NoTransport();
    private static final TransportChoice WANTS_TRANSPORT = new TransportChoice.WantsTransport();

    private final MemberId member = new MemberId(UUID.randomUUID());
    private final MemberId passenger = new MemberId(UUID.randomUUID());
    private final UserId memberUser = member.toUserId();
    private final UserId someoneElse = UserId.newId();

    private final List<EventRegistration> registrations = new ArrayList<>();

    private static TransportChoice offersCar(int seats) {
        return new TransportChoice.OffersCar(new CarSeats(seats));
    }

    private static EventTransport transport(TransportMode mode, Car... cars) {
        EventTransport transport = new EventTransport(EventId.generate(), TransportOffer.of(mode));
        transport.restoreCars(List.of(cars));
        return transport;
    }

    private static Car carOf(UserId driver, int seats) {
        return new Car(CarId.newId(), driver, new CarSeats(seats), "7:00");
    }

    private static EventRegistration registration(MemberId memberId, TransportRequest request, Excuse excuse) {
        return EventRegistration.reconstruct(UUID.randomUUID(), REGISTERED_AT,
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(memberId).siCardNumber(SiCardNumber.of("123456")).build(),
                request, false, excuse, false);
    }

    private EventRegistration newRegistration() {
        return registration(member, null, null);
    }

    private EventRegistration registered(boolean wantsTransport) {
        EventRegistration registration = registration(member,
                wantsTransport ? new TransportRequest(REGISTERED_AT) : null, null);
        registrations.add(registration);
        return registration;
    }

    private EventRegistration seatedPassenger(MemberId memberId, Car car) {
        EventRegistration registration =
                registration(memberId, new TransportRequest(REGISTERED_AT, car.id()), null);
        registrations.add(registration);
        return registration;
    }

    private EventRegistration passengerNow() {
        return registrations.stream().filter(r -> r.memberId().equals(passenger)).findFirst().orElseThrow();
    }

    private static String errorType(Throwable e) {
        return ((CarpoolNotAllowedException) e).errorType();
    }

    @Nested
    @DisplayName("car offer")
    class CarOfferChangeable {

        @ParameterizedTest
        @EnumSource(value = TransportMode.class, names = {"CARPOOL", "COMBINED"})
        @DisplayName("is changeable by the member themself in a mode with cars")
        void changeableByMember(TransportMode mode) {
            assertThat(transport(mode).isCarOfferChangeable(memberUser, memberUser)).isTrue();
        }

        @Test
        @DisplayName("is not changeable by anybody else or by an unknown actor")
        void notChangeableByOthers() {
            EventTransport transport = transport(TransportMode.CARPOOL);

            assertThat(transport.isCarOfferChangeable(memberUser, someoneElse)).isFalse();
            assertThat(transport.isCarOfferChangeable(memberUser, null)).isFalse();
        }

        @ParameterizedTest
        @EnumSource(value = TransportMode.class, names = {"NONE", "CLUB_BUS"})
        @DisplayName("is not changeable in a mode without cars")
        void notChangeableWithoutCars(TransportMode mode) {
            assertThat(transport(mode).isCarOfferChangeable(memberUser, memberUser)).isFalse();
        }
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("in a new registration")
    class NewRegistration {

        @ParameterizedTest
        @EnumSource(value = TransportMode.class, names = {"CLUB_BUS", "CARPOOL", "COMBINED"})
        @DisplayName("wanting transport records a request made at the registration time")
        void wantsTransport(TransportMode mode) {
            EventRegistration chosen = transport(mode)
                    .choose(newRegistration(), WANTS_TRANSPORT, memberUser, registrations);

            assertThat(chosen.transportRequest()).contains(new TransportRequest(REGISTERED_AT));
        }

        @Test
        @DisplayName("no transport records no request")
        void noTransport() {
            EventRegistration chosen = transport(TransportMode.CLUB_BUS)
                    .choose(newRegistration(), NO_TRANSPORT, memberUser, registrations);

            assertThat(chosen.transportRequest()).isEmpty();
        }

        @Test
        @DisplayName("wanting transport records nothing while the event offers none")
        void noneModeRecordsNothing() {
            EventRegistration chosen = transport(TransportMode.NONE)
                    .choose(newRegistration(), WANTS_TRANSPORT, memberUser, registrations);

            assertThat(chosen.transportRequest()).isEmpty();
        }

        @Test
        @DisplayName("offering a car creates it and records no request")
        void offersNewCar() {
            EventTransport transport = transport(TransportMode.COMBINED);

            EventRegistration chosen = transport.choose(newRegistration(), offersCar(3), memberUser, registrations);

            assertThat(chosen.transportRequest()).isEmpty();
            assertThat(transport.cars()).singleElement().satisfies(car -> {
                assertThat(car.driver()).isEqualTo(memberUser);
                assertThat(car.seats()).isEqualTo(new CarSeats(3));
            });
        }

        @Test
        @DisplayName("offering a car changes the seats of the car the member already offered")
        void changesExistingCar() {
            Car existing = carOf(memberUser, 2);
            EventTransport transport = transport(TransportMode.CARPOOL, existing);

            transport.choose(newRegistration(), offersCar(4), memberUser, registrations);

            assertThat(transport.cars()).containsExactly(existing.with(new CarSeats(4), "7:00"));
        }

        @Test
        @DisplayName("without a car offer keeps the car offered before and records no request")
        void keepsCarOfferedBefore() {
            Car existing = carOf(memberUser, 2);
            EventTransport transport = transport(TransportMode.CARPOOL, existing);

            EventRegistration chosen = transport.choose(newRegistration(), WANTS_TRANSPORT, memberUser, registrations);
            EventRegistration declined = transport.choose(newRegistration(), NO_TRANSPORT, memberUser, registrations);

            assertThat(chosen.transportRequest()).isEmpty();
            assertThat(declined.transportRequest()).isEmpty();
            assertThat(transport.cars()).containsExactly(existing);
        }

        @Test
        @DisplayName("by another user cannot offer a car, not even one the member already offers")
        void anotherUserCannotOffer() {
            EventTransport withoutCar = transport(TransportMode.CARPOOL);
            EventTransport withCar = transport(TransportMode.CARPOOL, carOf(memberUser, 2));

            for (EventTransport transport : List.of(withoutCar, withCar)) {
                assertThatThrownBy(() -> transport.choose(newRegistration(), offersCar(3), someoneElse, registrations))
                        .isInstanceOf(CarpoolNotAllowedException.class)
                        .extracting(EventTransportChoiceTest::errorType)
                        .isEqualTo("carpool-car-only-own-registration");
            }
            assertThat(withoutCar.cars()).isEmpty();
            assertThat(withCar.cars()).extracting(Car::seats).containsExactly(new CarSeats(2));
        }

        @Test
        @DisplayName("without a known actor cannot offer a car")
        void withoutActorCannotOffer() {
            assertThatThrownBy(() -> transport(TransportMode.CARPOOL)
                    .choose(newRegistration(), offersCar(3), null, registrations))
                    .isInstanceOf(CarpoolNotAllowedException.class);
        }

        @ParameterizedTest
        @EnumSource(value = TransportMode.class, names = {"NONE", "CLUB_BUS"})
        @DisplayName("cannot offer a car in a mode without cars, not even one hidden by the mode")
        void noOfferInModeWithoutCars(TransportMode mode) {
            for (EventTransport transport : List.of(transport(mode), transport(mode, carOf(memberUser, 2)))) {
                assertThatThrownBy(() -> transport.choose(newRegistration(), offersCar(3), memberUser, registrations))
                        .isInstanceOf(CarpoolNotAllowedException.class)
                        .extracting(EventTransportChoiceTest::errorType)
                        .isEqualTo("carpool-mode-without-cars");
            }
        }
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("when an existing registration is edited")
    class ExistingRegistration {

        @Test
        @DisplayName("wanting transport records a new request made now")
        void wantsTransport() {
            EventRegistration chosen = transport(TransportMode.CARPOOL)
                    .choose(registered(false), WANTS_TRANSPORT, memberUser, registrations);

            assertThat(chosen.transportRequest()).contains(new TransportRequest(Instant.parse(TODAY)));
        }

        @Test
        @DisplayName("wanting transport again keeps the request with its time")
        void keepsRequestTime() {
            EventRegistration chosen = transport(TransportMode.CLUB_BUS)
                    .choose(registered(true), WANTS_TRANSPORT, someoneElse, registrations);

            assertThat(chosen.transportRequest()).contains(new TransportRequest(REGISTERED_AT));
        }

        @Test
        @DisplayName("no transport drops the request")
        void noTransport() {
            EventRegistration chosen = transport(TransportMode.CLUB_BUS)
                    .choose(registered(true), NO_TRANSPORT, memberUser, registrations);

            assertThat(chosen.transportRequest()).isEmpty();
        }

        @Test
        @DisplayName("keeps the current choice while the event offers no transport")
        void noneModeKeepsChoice() {
            EventTransport transport = transport(TransportMode.NONE);

            assertThat(transport.choose(registered(true), NO_TRANSPORT, memberUser, registrations).wantsSharedTransport())
                    .isTrue();
            registrations.clear();
            assertThat(transport.choose(registered(false), WANTS_TRANSPORT, memberUser, registrations)
                    .wantsSharedTransport()).isFalse();
        }

        @Test
        @DisplayName("by the member offering a car creates it and drops their request")
        void createsCar() {
            EventTransport transport = transport(TransportMode.CARPOOL);

            EventRegistration chosen = transport.choose(registered(true), offersCar(3), memberUser, registrations);

            assertThat(chosen.transportRequest()).isEmpty();
            assertThat(transport.cars()).extracting(Car::driver, Car::seats)
                    .containsExactly(tuple(memberUser, new CarSeats(3)));
        }

        @Test
        @DisplayName("by the member offering a car changes the seats of their car and keeps it and its note")
        void changesSeats() {
            Car car = carOf(memberUser, 3);
            EventTransport transport = transport(TransportMode.CARPOOL, car);

            transport.choose(registered(false), offersCar(4), memberUser, registrations);

            assertThat(transport.cars()).containsExactly(car.with(new CarSeats(4), "7:00"));
        }

        @Test
        @DisplayName("by the member re-offering the same seats keeps the car and its seated passengers")
        void reofferingSameSeatsKeepsPassengers() {
            Car car = carOf(memberUser, 2);
            EventTransport transport = transport(TransportMode.CARPOOL, car);
            EventRegistration driver = registered(false);
            seatedPassenger(passenger, car);
            seatedPassenger(new MemberId(UUID.randomUUID()), car);
            List<EventRegistration> before = List.copyOf(registrations);

            transport.choose(driver, offersCar(2), memberUser, registrations);

            assertThat(transport.cars()).containsExactly(car);
            assertThat(registrations).containsExactlyElementsOf(before);
            assertThat(registrations).filteredOn(r -> !r.memberId().equals(member))
                    .allSatisfy(r -> assertThat(r.transportRequest().orElseThrow().carId()).isEqualTo(car.id()));
        }

        @Test
        @DisplayName("cannot lower the seats below the seated passengers and changes nothing")
        void refusesSeatsBelowPassengers() {
            Car car = carOf(memberUser, 3);
            EventTransport transport = transport(TransportMode.CARPOOL, car);
            EventRegistration driver = registered(false);
            seatedPassenger(passenger, car);
            seatedPassenger(new MemberId(UUID.randomUUID()), car);
            List<EventRegistration> before = List.copyOf(registrations);

            assertThatThrownBy(() -> transport.choose(driver, offersCar(1), memberUser, registrations))
                    .isInstanceOf(CarSeatsBelowPassengersException.class);
            assertThat(transport.cars()).containsExactly(car);
            assertThat(registrations).containsExactlyElementsOf(before);
        }

        @Test
        @DisplayName("by the member switching to wanting transport cancels their car and unseats its passengers")
        void switchingToTransportCancelsCar() {
            Car car = carOf(memberUser, 3);
            EventTransport transport = transport(TransportMode.CARPOOL, car);
            EventRegistration driver = registered(false);
            seatedPassenger(passenger, car);

            EventRegistration chosen = transport.choose(driver, WANTS_TRANSPORT, memberUser, registrations);

            assertThat(transport.cars()).isEmpty();
            assertThat(chosen.wantsSharedTransport()).isTrue();
            assertThat(passengerNow().transportRequest()).contains(new TransportRequest(REGISTERED_AT));
        }

        @Test
        @DisplayName("by the member switching to no transport cancels their car")
        void switchingToNoTransportCancelsCar() {
            EventTransport transport = transport(TransportMode.COMBINED, carOf(memberUser, 3));

            EventRegistration chosen = transport.choose(registered(false), NO_TRANSPORT, memberUser, registrations);

            assertThat(transport.cars()).isEmpty();
            assertThat(chosen.transportRequest()).isEmpty();
        }

        @ParameterizedTest
        @EnumSource(value = TransportMode.class, names = {"NONE", "CLUB_BUS"})
        @DisplayName("keeps a car hidden by the mode and the current choice, whatever is requested")
        void hiddenCarIsKept(TransportMode mode) {
            Car car = carOf(memberUser, 3);
            EventTransport transport = transport(mode, car);
            EventRegistration driver = registered(false);

            for (TransportChoice requested : List.of(NO_TRANSPORT, WANTS_TRANSPORT, offersCar(5))) {
                assertThat(transport.choose(driver, requested, memberUser, registrations)).isSameAs(driver);
            }
            assertThat(transport.cars()).containsExactly(car);
        }

        @Test
        @DisplayName("by another user keeps the member's car and choice")
        void anotherUserKeepsCar() {
            Car car = carOf(memberUser, 3);
            EventTransport transport = transport(TransportMode.CARPOOL, car);
            EventRegistration driver = registered(false);
            EventRegistration seated = seatedPassenger(passenger, car);

            for (TransportChoice requested : List.of(NO_TRANSPORT, WANTS_TRANSPORT, offersCar(5))) {
                assertThat(transport.choose(driver, requested, someoneElse, registrations)).isSameAs(driver);
            }
            assertThat(transport.cars()).containsExactly(car);
            assertThat(passengerNow()).isSameAs(seated);
        }

        @Test
        @DisplayName("by another user cannot make the member offer a car")
        void anotherUserCannotOffer() {
            EventTransport transport = transport(TransportMode.CARPOOL);
            EventRegistration current = registered(false);

            assertThatThrownBy(() -> transport.choose(current, offersCar(2), someoneElse, registrations))
                    .isInstanceOf(CarpoolNotAllowedException.class)
                    .extracting(EventTransportChoiceTest::errorType)
                    .isEqualTo("carpool-car-only-own-registration");
            assertThat(transport.cars()).isEmpty();
        }

        @ParameterizedTest
        @EnumSource(value = TransportMode.class, names = {"NONE", "CLUB_BUS"})
        @DisplayName("cannot offer a car in a mode without cars")
        void noOfferInModeWithoutCars(TransportMode mode) {
            EventTransport transport = transport(mode);
            EventRegistration current = registered(false);

            assertThatThrownBy(() -> transport.choose(current, offersCar(3), memberUser, registrations))
                    .isInstanceOf(CarpoolNotAllowedException.class)
                    .extracting(EventTransportChoiceTest::errorType)
                    .isEqualTo("carpool-mode-without-cars");
            assertThat(transport.cars()).isEmpty();
        }

        @Test
        @DisplayName("of an excused member cannot offer a car")
        void excusedCannotOffer() {
            EventTransport transport = transport(TransportMode.CARPOOL);
            EventRegistration excused = registration(member, null, new Excuse(ExcuseReason.of("Nemoc"), REGISTERED_AT));
            registrations.add(excused);

            assertThatThrownBy(() -> transport.choose(excused, offersCar(2), memberUser, registrations))
                    .isInstanceOf(CarpoolNotAllowedException.class)
                    .extracting(EventTransportChoiceTest::errorType)
                    .isEqualTo("carpool-driver-excused");
            assertThat(transport.cars()).isEmpty();
        }
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("release")
    class Release {

        @ParameterizedTest
        @EnumSource(TransportMode.class)
        @DisplayName("drops the member's car, also while hidden, and unseats its passengers")
        void dropsCar(TransportMode mode) {
            Car car = carOf(memberUser, 3);
            EventTransport transport = transport(mode, car);
            seatedPassenger(passenger, car);

            transport.release(member, registrations);

            assertThat(transport.cars()).isEmpty();
            assertThat(passengerNow().transportRequest()).contains(new TransportRequest(REGISTERED_AT));
        }

        @Test
        @DisplayName("leaves other cars alone")
        void leavesOtherCars() {
            Car car = carOf(someoneElse, 3);
            EventTransport transport = transport(TransportMode.CARPOOL, car);

            transport.release(member, registrations);

            assertThat(transport.cars()).containsExactly(car);
        }
    }

    @Nested
    @FixedApplicationClock(TODAY)
    @DisplayName("through the event")
    class ThroughTheEvent {

        private final UserId driver = UserId.newId();
        private final MemberId driverMember = new MemberId(driver.uuid());
        private final MemberId other = new MemberId(UUID.randomUUID());

        private EventRegistration seated(MemberId memberId, Car car) {
            return registration(memberId,
                    car != null ? new TransportRequest(REGISTERED_AT, car.id())
                            : new TransportRequest(REGISTERED_AT), null);
        }

        private EventRegistration driving() {
            return registration(driverMember, null, null);
        }

        private Event eventWith(TransportMode mode, List<Car> cars, EventRegistration... registrations) {
            return eventWith(LocalDate.of(2026, 6, 20), mode, cars, registrations);
        }

        private Event closedEventWith(TransportMode mode, List<Car> cars, EventRegistration... registrations) {
            return eventWith(LocalDate.of(2026, 6, 2), mode, cars, registrations);
        }

        private Event eventWith(LocalDate deadline, TransportMode mode, List<Car> cars,
                                EventRegistration... registrations) {
            return Event.reconstruct(EventId.generate(), "Race", EVENT_DATE, "Forest", "Club", null,
                    new LinkedHashSet<>(), null, RegistrationDeadlines.single(deadline),
                    EventStatus.ACTIVE, null, List.of(), null, null, TransportOffer.of(mode),
                    AccommodationOffer.none(), SiPolicy.defaultPolicy(), null,
                    new ArrayList<>(List.of(registrations)), cars, null);
        }

        private void switchMode(Event event, TransportMode mode) {
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(TransportOffer.of(mode)).build());
        }

        private Event.RegisterCommand register(TransportChoice choice) {
            return EventRegisterCommandBuilder.builder().siCardNumber("123456").transport(choice).build();
        }

        private Event.EditRegistrationCommand edit(TransportChoice choice) {
            return EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("654321")).transport(choice)
                    .orisNote(RegistrationNote.ofNullable(null)).internalNote(RegistrationNote.ofNullable(null))
                    .build();
        }

        @Test
        @DisplayName("registering applies the choice of the member")
        void registeringAppliesChoice() {
            Event event = eventWith(TransportMode.CARPOOL, List.of());

            event.registerMember(driverMember, register(offersCar(3)), AllowedRegistrationWindow.REGULAR, driver);

            assertThat(event.getCars()).extracting(Car::driver).containsExactly(driver);
            assertThat(event.findRegistration(driverMember).orElseThrow().wantsSharedTransport()).isFalse();
        }

        @Test
        @DisplayName("registering with a refused choice registers nobody")
        void registeringRefused() {
            Event event = eventWith(TransportMode.CARPOOL, List.of());

            assertThatThrownBy(() -> event.registerMember(driverMember, register(offersCar(3)),
                    AllowedRegistrationWindow.REGULAR, someoneElse))
                    .isInstanceOf(CarpoolNotAllowedException.class);
            assertThat(event.findRegistration(driverMember)).isEmpty();
            assertThat(event.getCars()).isEmpty();
        }

        @Test
        @DisplayName("editing applies the choice of the member together with the other values")
        void editingAppliesChoice() {
            Car car = carOf(driver, 3);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car), driving(), seated(member, car));

            event.editRegistration(driverMember, edit(WANTS_TRANSPORT), AllowedRegistrationWindow.REGULAR, driver);

            EventRegistration edited = event.findRegistration(driverMember).orElseThrow();
            assertThat(edited.wantsSharedTransport()).isTrue();
            assertThat(edited.siCardNumber()).isEqualTo(SiCardNumber.of("654321"));
            assertThat(event.getCars()).isEmpty();
            assertThat(event.getRegistrations()).hasSize(2);
        }

        @Test
        @DisplayName("editing the own registration which still wants transport keeps the seat in the car")
        void editingKeepsSeat() {
            Car car = carOf(driver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car), seated(member, car));

            event.editRegistration(member, edit(WANTS_TRANSPORT), AllowedRegistrationWindow.REGULAR,
                    member.toUserId());

            EventRegistration edited = event.findRegistration(member).orElseThrow();
            assertThat(edited.siCardNumber()).isEqualTo(SiCardNumber.of("654321"));
            assertThat(edited.transportRequest().orElseThrow().carId()).isEqualTo(car.id());
        }

        @Test
        @DisplayName("editing by another user changes the other values and keeps the car")
        void editingByAnotherUser() {
            Car car = carOf(driver, 3);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car), driving());

            event.editRegistration(driverMember, edit(WANTS_TRANSPORT), AllowedRegistrationWindow.REGULAR,
                    someoneElse);

            assertThat(event.findRegistration(driverMember).orElseThrow().siCardNumber())
                    .isEqualTo(SiCardNumber.of("654321"));
            assertThat(event.getCars()).containsExactly(car);
        }

        @Test
        @DisplayName("editing with a refused choice keeps the registration")
        void editingRefused() {
            EventRegistration current = driving();
            Event event = eventWith(TransportMode.CLUB_BUS, List.of(), current);

            assertThatThrownBy(() -> event.editRegistration(driverMember, edit(offersCar(2)),
                    AllowedRegistrationWindow.REGULAR, driver))
                    .isInstanceOf(CarpoolNotAllowedException.class);
            assertThat(event.getRegistrations()).containsExactly(current);
        }

        @Test
        @DisplayName("unregistering a driver releases their car and unseats the passengers")
        void unregisteringDriver() {
            Car car = carOf(driver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car), driving(), seated(member, car),
                    seated(other, car));

            event.unregisterMember(new Event.UnregisterMember(driverMember));

            TransportSeating seating = event.transportSeating();
            assertThat(seating.cars()).isEmpty();
            for (MemberId unseated : List.of(member, other)) {
                EventRegistration registration = event.findRegistration(unseated).orElseThrow();
                assertThat(seating.carOf(registration.id())).isEmpty();
                assertThat(registration.wantsSharedTransport()).isTrue();
            }
        }

        @Test
        @DisplayName("unregistering a passenger frees their seat")
        void unregisteringPassenger() {
            Car car = carOf(driver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car), seated(member, car), seated(other, car));

            event.unregisterMember(new Event.UnregisterMember(member));

            assertThat(event.findRegistration(member)).isEmpty();
            assertThat(event.transportSeating().freeSeatsOf(car.id())).isEqualTo(1);
        }

        @Test
        @DisplayName("a passenger who stops wanting transport leaves the car")
        void passengerStopsWantingTransport() {
            Car car = carOf(driver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car), seated(member, car));

            event.editRegistration(member, edit(NO_TRANSPORT));

            assertThat(event.findRegistration(member).orElseThrow().wantsSharedTransport()).isFalse();
            assertThat(event.transportSeating().freeSeatsOf(car.id())).isEqualTo(2);
        }

        @Test
        @DisplayName("an excused passenger leaves the car, withdrawing the excuse does not seat them again")
        void passengerExcusedAndWithdrawn() {
            Car car = carOf(driver, 2);
            Event event = closedEventWith(TransportMode.CARPOOL, List.of(car), seated(member, car));

            event.excuseRegistration(member, ExcuseReason.of("Nemoc"), LocalDate.of(2026, 6, 3));

            assertThat(event.findRegistration(member).orElseThrow().transportRequest().orElseThrow().carId())
                    .isNull();
            assertThat(event.transportSeating().freeSeatsOf(car.id())).isEqualTo(2);

            event.withdrawExcuse(member, LocalDate.of(2026, 6, 3));

            EventRegistration back = event.findRegistration(member).orElseThrow();
            assertThat(back.wantsSharedTransport()).isTrue();
            assertThat(event.transportSeating().carOf(back.id())).isEmpty();
            assertThat(event.transportSeating().freeSeatsOf(car.id())).isEqualTo(2);
        }

        @Test
        @DisplayName("an excused driver loses the car, withdrawing the excuse does not restore it")
        void driverExcusedAndWithdrawn() {
            Car car = carOf(driver, 2);
            Event event = closedEventWith(TransportMode.CARPOOL, List.of(car), driving(), seated(member, car));

            event.excuseRegistration(driverMember, ExcuseReason.of("Nemoc"), LocalDate.of(2026, 6, 3));

            assertThat(event.getCars()).isEmpty();
            assertThat(event.transportSeating().carOf(event.findRegistration(member).orElseThrow().id())).isEmpty();

            event.withdrawExcuse(driverMember, LocalDate.of(2026, 6, 3));

            assertThat(event.getCars()).isEmpty();
            assertThat(event.findRegistration(driverMember).orElseThrow().wantsSharedTransport()).isFalse();
        }

        @Test
        @DisplayName("excusing on the event date still releases the seat and the car")
        void excusedOnEventDate() {
            Car car = carOf(driver, 2);
            Event passengerEvent = closedEventWith(TransportMode.CARPOOL, List.of(car), seated(member, car));
            Event driverEvent = closedEventWith(TransportMode.CARPOOL, List.of(car), driving(), seated(member, car));
            ApplicationClock.useSource(
                    Clock.fixed(EVENT_DATE.atTime(10, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC));

            passengerEvent.excuseRegistration(member, ExcuseReason.of("Nemoc"), EVENT_DATE);
            driverEvent.excuseRegistration(driverMember, ExcuseReason.of("Nemoc"), EVENT_DATE);

            assertThat(passengerEvent.transportSeating().freeSeatsOf(car.id())).isEqualTo(2);
            assertThat(driverEvent.getCars()).isEmpty();
        }

        @Test
        @DisplayName("a driver who unregisters while the cars are hidden does not get the car back with the mode")
        void unregisteringWhileCarsHidden() {
            Car car = carOf(driver, 2);
            Event event = eventWith(TransportMode.CARPOOL, List.of(car), driving(), seated(member, car));
            switchMode(event, TransportMode.NONE);

            event.unregisterMember(new Event.UnregisterMember(driverMember));
            switchMode(event, TransportMode.CARPOOL);

            assertThat(event.transportSeating().cars()).isEmpty();
            assertThat(event.transportSeating().carOf(event.findRegistration(member).orElseThrow().id())).isEmpty();
        }

        @Test
        @DisplayName("a driver who is excused while the cars are hidden does not get the car back with the mode")
        void excusedWhileCarsHidden() {
            Car car = carOf(driver, 2);
            Event event = closedEventWith(TransportMode.CARPOOL, List.of(car), driving(), seated(member, car));
            switchMode(event, TransportMode.NONE);

            event.excuseRegistration(driverMember, ExcuseReason.of("Nemoc"), LocalDate.of(2026, 6, 3));
            switchMode(event, TransportMode.CARPOOL);

            assertThat(event.getCars()).isEmpty();
        }
    }
}
