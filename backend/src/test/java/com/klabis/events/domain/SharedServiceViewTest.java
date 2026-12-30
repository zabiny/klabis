package com.klabis.events.domain;

import com.klabis.common.users.UserId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Shared service views")
class SharedServiceViewTest {

    private static final Instant BASE = Instant.parse("2026-01-01T10:00:00Z");
    private static final Excuse EXCUSE = new Excuse(ExcuseReason.of("Nemoc"), BASE);

    private static MemberId aMember() {
        return new MemberId(UUID.randomUUID());
    }

    private static EventTestDataBuilder anEvent() {
        return EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(30));
    }

    @Nested
    @DisplayName("transport totals")
    class TransportTotals {

        private List<EventRegistration> wanting(int count) {
            List<EventRegistration> registrations = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                registrations.add(EventTestDataBuilder.aRegistrationRequestingTransport(aMember(), BASE.plusSeconds(i)));
            }
            return registrations;
        }

        private static Car aCar(int seats) {
            return new Car(CarId.newId(), UserId.newId(), new CarSeats(seats), null);
        }

        private ServiceTotals totals(TransportOffer offer, List<EventRegistration> registrations) {
            return anEvent().withTransportOffer(offer).addRegistrations(registrations).buildPublished()
                    .transportSeating().totals();
        }

        private ServiceTotals totals(TransportOffer offer, List<Car> cars, int seated, int notSeated) {
            List<EventRegistration> registrations = new ArrayList<>();
            for (int i = 0; i < seated; i++) {
                registrations.add(EventTestDataBuilder.aRegistrationSeatedInCar(aMember(), BASE.plusSeconds(i),
                        cars.get(i % cars.size()).id()));
            }
            for (int i = 0; i < notSeated; i++) {
                registrations.add(EventTestDataBuilder.aRegistrationRequestingTransport(aMember(),
                        BASE.plusSeconds(100 + i)));
            }
            return anEvent().withTransportOffer(offer).withCars(cars).addRegistrations(registrations).buildPublished()
                    .transportSeating().totals();
        }

        private static TransportOffer bus(Capacity capacity) {
            return TransportOffer.of(TransportMode.CLUB_BUS, capacity);
        }

        @Test
        @DisplayName("a limited bus with free seats counts taken and free seats")
        void busWithFreeSeats() {
            assertThat(totals(bus(Capacity.limited(15, Substitutes.limited(3))), wanting(12)))
                    .isEqualTo(new ServiceTotals(12, 15, 0, 12, 3, 0));
        }

        @Test
        @DisplayName("a full bus reports the substitutes waiting and the missing seats")
        void fullBus() {
            assertThat(totals(bus(Capacity.limited(15, Substitutes.limited(3))), wanting(19)))
                    .isEqualTo(new ServiceTotals(15, 15, 3, 19, 0, 4));
        }

        @Test
        @DisplayName("an unlimited bus has no capacity and no free seats, and misses none")
        void unlimitedBus() {
            assertThat(totals(bus(Capacity.unlimited()), wanting(4)))
                    .isEqualTo(new ServiceTotals(4, null, 0, 4, null, 0));
        }

        @Test
        @DisplayName("excused members are not counted")
        void excusedNotCounted() {
            List<EventRegistration> registrations = wanting(1);
            registrations.add(EventTestDataBuilder.aRegistrationRequestingTransport(aMember(), BASE, EXCUSE));

            assertThat(totals(bus(Capacity.limited(5, Substitutes.none())), registrations))
                    .isEqualTo(new ServiceTotals(1, 5, 0, 1, 4, 0));
        }

        @Test
        @DisplayName("cars alone count their seats and the seated passengers")
        void carSeats() {
            assertThat(totals(TransportOffer.of(TransportMode.CARPOOL), List.of(aCar(3), aCar(2)), 4, 2))
                    .isEqualTo(new ServiceTotals(4, 5, 0, 6, 1, 1));
        }

        @Test
        @DisplayName("a mode with cars but no car has zero seats and misses everybody")
        void noCarYet() {
            assertThat(totals(TransportOffer.of(TransportMode.CARPOOL), List.of(), 0, 3))
                    .isEqualTo(new ServiceTotals(0, 0, 0, 3, 0, 3));
        }

        @Test
        @DisplayName("car seats add to the bus capacity and the bus keeps its substitutes")
        void busAndCars() {
            TransportOffer offer = TransportOffer.of(TransportMode.COMBINED,
                    Capacity.limited(10, Substitutes.limited(5)));

            assertThat(totals(offer, List.of(aCar(3)), 3, 12)).isEqualTo(new ServiceTotals(13, 13, 2, 15, 0, 2));
        }

        @Test
        @DisplayName("cars next to an unlimited bus keep the service unlimited")
        void unlimitedBusAndCars() {
            assertThat(totals(TransportOffer.of(TransportMode.COMBINED), List.of(aCar(3)), 3, 5))
                    .isEqualTo(new ServiceTotals(8, null, 0, 8, null, 0));
        }

        @Test
        @DisplayName("an event without transport has empty totals")
        void offerOff() {
            assertThat(totals(TransportOffer.none(), wanting(2)))
                    .isEqualTo(new ServiceTotals(0, null, 0, 0, null, 0));
        }
    }

    @Nested
    @DisplayName("accommodation totals")
    class AccommodationTotals {

        private ServiceTotals totals(boolean offered, Capacity capacity, int requests, int excused) {
            List<EventRegistration> registrations = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                registrations.add(
                        EventTestDataBuilder.aRegistrationRequestingAccommodation(aMember(), BASE.plusSeconds(i)));
            }
            for (int i = 0; i < excused; i++) {
                registrations.add(
                        EventTestDataBuilder.aRegistrationRequestingAccommodation(aMember(), BASE, EXCUSE));
            }
            return anEvent().withSharedAccommodationEnabled(offered).withAccommodationCapacity(capacity)
                    .addRegistrations(registrations).buildPublished()
                    .accommodationAllocation().totals();
        }

        @Test
        @DisplayName("limited beds report beds taken, substitutes waiting and missing beds")
        void fullCapacity() {
            assertThat(totals(true, Capacity.limited(20, Substitutes.limited(3)), 24, 0))
                    .isEqualTo(new ServiceTotals(20, 20, 3, 24, 0, 4));
        }

        @Test
        @DisplayName("unlimited beds have no capacity and no free beds, and miss none")
        void unlimited() {
            assertThat(totals(true, Capacity.unlimited(), 4, 0))
                    .isEqualTo(new ServiceTotals(4, null, 0, 4, null, 0));
        }

        @Test
        @DisplayName("excused members are not counted")
        void excusedNotCounted() {
            assertThat(totals(true, Capacity.limited(5, Substitutes.none()), 2, 1))
                    .isEqualTo(new ServiceTotals(2, 5, 0, 2, 3, 0));
        }

        @Test
        @DisplayName("an offer nobody asked for has all beds free")
        void nobodyAsked() {
            assertThat(totals(true, Capacity.limited(5, Substitutes.limited(1)), 0, 0))
                    .isEqualTo(new ServiceTotals(0, 5, 0, 0, 5, 0));
        }

        @Test
        @DisplayName("a turned off offer has empty totals")
        void offerOff() {
            assertThat(totals(false, Capacity.limited(5, Substitutes.none()), 2, 0))
                    .isEqualTo(new ServiceTotals(0, null, 0, 0, null, 0));
        }
    }

    @Nested
    @DisplayName("requesters")
    class Requesters {

        private final Capacity oneWithOneSubstitute = Capacity.limited(1, Substitutes.limited(1));

        private EventRegistration wantingBoth(int minutesAfterStart, Excuse excuse, CarId carId) {
            Instant requestedAt = BASE.plusSeconds(60L * minutesAfterStart);
            return EventRegistration.reconstruct(UUID.randomUUID(), requestedAt,
                    EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(aMember())
                            .siCardNumber(SiCardNumber.of("123456"))
                            .wantsSharedAccommodation(true)
                            .build(),
                    carId == null ? new TransportRequest(requestedAt) : new TransportRequest(requestedAt).inCar(carId),
                    false, excuse, false);
        }

        private EventRegistration wantingBoth(int minutesAfterStart) {
            return wantingBoth(minutesAfterStart, null, null);
        }

        private EventRegistration wantingNothing() {
            return EventTestDataBuilder.aRegistration(aMember(), SiCardNumber.of("123456"), null, BASE);
        }

        private SharedServiceView<?> view(boolean transport, EventRegistration... registrations) {
            Event event = anEvent()
                    .withTransportOffer(TransportOffer.of(TransportMode.CLUB_BUS, oneWithOneSubstitute))
                    .withSharedAccommodationEnabled(true)
                    .withAccommodationCapacity(oneWithOneSubstitute)
                    .addRegistrations(List.of(registrations))
                    .buildPublished();
            return transport ? event.transportSeating() : event.accommodationAllocation();
        }

        @ParameterizedTest(name = "transport: {0}")
        @ValueSource(booleans = {true, false})
        @DisplayName("are listed in the order of requests, each with its status")
        void inOrderOfRequestsWithStatus(boolean transport) {
            EventRegistration first = wantingBoth(0), second = wantingBoth(1), third = wantingBoth(2);

            assertThat(view(transport, third, first, second).requesters()).containsExactly(
                    new SharedServiceView.Requester(first, AllocationStatus.PLACE),
                    new SharedServiceView.Requester(second, AllocationStatus.SUBSTITUTE),
                    new SharedServiceView.Requester(third, AllocationStatus.NONE));
        }

        @ParameterizedTest(name = "transport: {0}")
        @ValueSource(booleans = {true, false})
        @DisplayName("leave out excused members and members who did not ask")
        void withoutExcusedAndNotAsking(boolean transport) {
            EventRegistration asking = wantingBoth(1);

            assertThat(view(transport, wantingBoth(0, EXCUSE, null), wantingNothing(), asking).requesters())
                    .extracting(SharedServiceView.Requester::registration)
                    .containsExactly(asking);
        }

        @Test
        @DisplayName("seated in a car have a place and are its passengers, in the order of requests")
        void carPassengers() {
            Car car = new Car(CarId.newId(), UserId.newId(), new CarSeats(3), null);
            EventRegistration later = wantingBoth(2, null, car.id());
            EventRegistration earlier = wantingBoth(1, null, car.id());
            EventRegistration waiting = wantingBoth(0);

            TransportSeating seating = anEvent().withTransportOffer(TransportOffer.of(TransportMode.CARPOOL))
                    .withCars(List.of(car)).addRegistrations(List.of(later, earlier, waiting)).buildPublished()
                    .transportSeating();

            assertThat(seating.passengersOf(car.id())).containsExactly(earlier, later);
            assertThat(seating.requesters()).containsExactly(
                    new SharedServiceView.Requester(waiting, AllocationStatus.NONE),
                    new SharedServiceView.Requester(earlier, AllocationStatus.PLACE),
                    new SharedServiceView.Requester(later, AllocationStatus.PLACE));
        }
    }

    private static final Capacity TWO_WITH_ONE_SUBSTITUTE = Capacity.limited(2, Substitutes.limited(1));

    private static EventRegistration asking(int minutesAfterStart, Excuse excuse) {
        Instant requestedAt = BASE.plusSeconds(60L * minutesAfterStart);
        return EventRegistration.reconstruct(UUID.randomUUID(), requestedAt,
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(aMember())
                        .siCardNumber(SiCardNumber.of("123456"))
                        .wantsSharedAccommodation(true)
                        .build(),
                new TransportRequest(requestedAt), false, excuse, false);
    }

    private static EventRegistration asking(int minutesAfterStart) {
        return asking(minutesAfterStart, null);
    }

    private static EventRegistration notAsking(Excuse excuse) {
        return EventRegistration.reconstruct(UUID.randomUUID(), BASE,
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(aMember())
                        .siCardNumber(SiCardNumber.of("123456"))
                        .build(),
                null, false, excuse, false);
    }

    private static SharedServices services(TransportOffer transport, boolean accommodation, Capacity beds,
                                           List<EventRegistration> registrations) {
        return anEvent().withTransportOffer(transport)
                .withSharedAccommodationEnabled(accommodation)
                .withAccommodationCapacity(beds)
                .addRegistrations(registrations)
                .buildPublished()
                .sharedServices();
    }

    /**
     * Both services with the same capacity: a club bus and beds.
     */
    private static SharedServiceView<?> view(boolean transport, Capacity capacity,
                                             EventRegistration... registrations) {
        SharedServices services = services(TransportOffer.of(TransportMode.CLUB_BUS, capacity), true, capacity,
                List.of(registrations));
        return transport ? services.transport() : services.accommodation();
    }

    @Nested
    @DisplayName("shown status")
    class ShownStatus {

        @ParameterizedTest(name = "transport: {0}")
        @ValueSource(booleans = {true, false})
        @DisplayName("is the status against a limited capacity")
        void shownForLimitedCapacity(boolean transport) {
            EventRegistration first = asking(0), second = asking(1), third = asking(2), fourth = asking(3);

            SharedServiceView<?> view = view(transport, TWO_WITH_ONE_SUBSTITUTE, first, second, third, fourth);

            assertThat(view.shownStatusOf(second)).contains(AllocationStatus.PLACE);
            assertThat(view.shownStatusOf(third)).contains(AllocationStatus.SUBSTITUTE);
            assertThat(view.shownStatusOf(fourth)).contains(AllocationStatus.NONE);
        }

        @ParameterizedTest(name = "transport: {0}")
        @ValueSource(booleans = {true, false})
        @DisplayName("is absent with an unlimited capacity")
        void absentForUnlimitedCapacity(boolean transport) {
            EventRegistration registration = asking(0);

            assertThat(view(transport, Capacity.unlimited(), registration).shownStatusOf(registration)).isEmpty();
        }

        @ParameterizedTest(name = "transport: {0}")
        @ValueSource(booleans = {true, false})
        @DisplayName("is absent for an excused member and for one who did not ask")
        void absentWhenExcusedOrNotAsking(boolean transport) {
            EventRegistration excused = asking(0, EXCUSE);
            EventRegistration notAsking = notAsking(null);

            SharedServiceView<?> view = view(transport, TWO_WITH_ONE_SUBSTITUTE, excused, notAsking);

            assertThat(view.shownStatusOf(excused)).isEmpty();
            assertThat(view.shownStatusOf(notAsking)).isEmpty();
        }

        @ParameterizedTest
        @EnumSource(value = TransportMode.class, names = {"CARPOOL", "COMBINED"})
        @DisplayName("is present in a mode with cars even without a limited bus capacity")
        void shownInModesWithCars(TransportMode mode) {
            EventRegistration registration = asking(0);

            TransportSeating seating = services(TransportOffer.of(mode), false, Capacity.unlimited(),
                    List.of(registration)).transport();

            assertThat(seating.shownStatusOf(registration)).isPresent();
        }
    }

    @Nested
    @DisplayName("accommodation hint")
    class AccommodationHint {

        private AccommodationAllocation beds(Capacity capacity, EventRegistration... registrations) {
            return services(TransportOffer.none(), true, capacity, List.of(registrations)).accommodation();
        }

        @Test
        @DisplayName("tells the free beds to a new registration and to one that did not ask")
        void forNewAndNotAsking() {
            EventRegistration notAsking = notAsking(null);
            AccommodationAllocation beds = beds(TWO_WITH_ONE_SUBSTITUTE, asking(0), notAsking);

            assertThat(beds.hintFor(null)).contains(new ServiceHint(1, AllocationStatus.PLACE));
            assertThat(beds.hintFor(notAsking)).contains(new ServiceHint(1, AllocationStatus.PLACE));
        }

        @Test
        @DisplayName("announces a substitute position and then no bed at all")
        void whenBedsAreUsedUp() {
            assertThat(beds(TWO_WITH_ONE_SUBSTITUTE, asking(0), asking(1)).hintFor(null))
                    .contains(new ServiceHint(0, AllocationStatus.SUBSTITUTE));
            assertThat(beds(TWO_WITH_ONE_SUBSTITUTE, asking(0), asking(1), asking(2)).hintFor(null))
                    .contains(new ServiceHint(0, AllocationStatus.NONE));
        }

        @Test
        @DisplayName("is not given to a registration that asked already or is excused")
        void notWhenAskedOrExcused() {
            AccommodationAllocation beds = beds(TWO_WITH_ONE_SUBSTITUTE);

            assertThat(beds.hintFor(asking(0))).isEmpty();
            assertThat(beds.hintFor(notAsking(EXCUSE))).isEmpty();
        }

        @Test
        @DisplayName("is absent with an unlimited capacity")
        void absentForUnlimited() {
            assertThat(beds(Capacity.unlimited()).hintFor(null)).isEmpty();
        }
    }

    @Nested
    @DisplayName("transport hint")
    class TransportHints {

        private TransportSeating seating(TransportOffer offer, List<Car> cars, EventRegistration... registrations) {
            return anEvent().withTransportOffer(offer).withCars(cars).addRegistrations(List.of(registrations))
                    .buildPublished().transportSeating();
        }

        private TransportSeating bus(Capacity capacity, EventRegistration... registrations) {
            return seating(TransportOffer.of(TransportMode.CLUB_BUS, capacity), List.of(), registrations);
        }

        private Car aCar(int seats) {
            return new Car(CarId.newId(), UserId.newId(), new CarSeats(seats), null);
        }

        private TransportHint busOnly(int freePlaces, AllocationStatus status) {
            return new TransportHint(new ServiceHint(freePlaces, status), null);
        }

        @Test
        @DisplayName("tells the free bus places to a new registration and to one that did not ask")
        void forNewAndNotAsking() {
            EventRegistration notAsking = notAsking(null);
            TransportSeating seating = bus(TWO_WITH_ONE_SUBSTITUTE, asking(0), notAsking);

            assertThat(seating.hintFor(null)).contains(busOnly(1, AllocationStatus.PLACE));
            assertThat(seating.hintFor(notAsking)).contains(busOnly(1, AllocationStatus.PLACE));
        }

        @Test
        @DisplayName("announces a substitute position and then no seat at all")
        void whenSeatsAreUsedUp() {
            assertThat(bus(TWO_WITH_ONE_SUBSTITUTE, asking(0), asking(1)).hintFor(null))
                    .contains(busOnly(0, AllocationStatus.SUBSTITUTE));
            assertThat(bus(TWO_WITH_ONE_SUBSTITUTE, asking(0), asking(1), asking(2)).hintFor(null))
                    .contains(busOnly(0, AllocationStatus.NONE));
        }

        @Test
        @DisplayName("is not given to a registration that asked already or is excused")
        void notWhenAskedOrExcused() {
            TransportSeating seating = bus(TWO_WITH_ONE_SUBSTITUTE);

            assertThat(seating.hintFor(asking(0))).isEmpty();
            assertThat(seating.hintFor(notAsking(EXCUSE))).isEmpty();
        }

        @Test
        @DisplayName("is absent with an unlimited bus")
        void absentForUnlimitedBus() {
            assertThat(bus(Capacity.unlimited()).hintFor(null)).isEmpty();
        }

        @Test
        @DisplayName("tells only the free car seats without a bus, also when there is none")
        void carsOnly() {
            TransportOffer carpool = TransportOffer.of(TransportMode.CARPOOL);

            assertThat(seating(carpool, List.of(aCar(3))).hintFor(null)).contains(new TransportHint(null, 3));
            assertThat(seating(carpool, List.of()).hintFor(null)).contains(new TransportHint(null, 0));
        }

        @Test
        @DisplayName("tells bus places and car seats together in the combined mode")
        void busAndCars() {
            TransportOffer combined = TransportOffer.of(TransportMode.COMBINED, TWO_WITH_ONE_SUBSTITUTE);

            assertThat(seating(combined, List.of(aCar(3))).hintFor(null))
                    .contains(new TransportHint(new ServiceHint(2, AllocationStatus.PLACE), 3));
        }

        @Test
        @DisplayName("keeps telling the free car seats to a registration that asked already, but not to an excused one")
        void carSeatsAfterAsking() {
            TransportOffer combined = TransportOffer.of(TransportMode.COMBINED, TWO_WITH_ONE_SUBSTITUTE);
            EventRegistration asked = asking(0);
            TransportSeating seating = seating(combined, List.of(aCar(3)), asked);

            assertThat(seating.hintFor(asked)).contains(new TransportHint(null, 3));
            assertThat(seating.hintFor(notAsking(EXCUSE))).isEmpty();
        }
    }

    @Nested
    @DisplayName("a service that is not offered")
    class NotOffered {

        @Test
        @DisplayName("has no requesters, shown status or hint")
        void nothingToShow() {
            EventRegistration registration = asking(0);
            SharedServices services = services(TransportOffer.none(), false, TWO_WITH_ONE_SUBSTITUTE,
                    List.of(registration));

            for (SharedServiceView<?> view : List.of(services.transport(), services.accommodation())) {
                assertThat(view.offered()).isFalse();
                assertThat(view.requesters()).isEmpty();
                assertThat(view.shownStatusOf(registration)).isEmpty();
                assertThat(view.hintFor(null)).isEmpty();
            }
        }

        @Test
        @DisplayName("differs from an offered one")
        void offeredWhenTheEventOffersIt() {
            SharedServices services = services(TransportOffer.of(TransportMode.CARPOOL), true, Capacity.unlimited(),
                    List.of());

            assertThat(services.transport().offered()).isTrue();
            assertThat(services.accommodation().offered()).isTrue();
        }
    }

    @Nested
    @DisplayName("transport seating of an offer")
    class SeatingOfAnOffer {

        private final EventRegistration first = asking(0);
        private final EventRegistration second = asking(1);

        private TransportSeating seating(TransportOffer offer, List<Car> cars) {
            return TransportSeating.of(offer, cars, List.of(second, first));
        }

        private Capacity oneWithOneSubstitute() {
            return Capacity.limited(1, Substitutes.limited(1));
        }

        private List<SharedServiceView.Requester> requesters(AllocationStatus firstStatus,
                                                             AllocationStatus secondStatus) {
            return List.of(new SharedServiceView.Requester(first, firstStatus),
                    new SharedServiceView.Requester(second, secondStatus));
        }

        @Test
        @DisplayName("a shared mode allows cars although no car is offered yet")
        void carsAllowedWithoutACar() {
            TransportSeating seating = seating(TransportOffer.of(TransportMode.CARPOOL), List.of());

            assertThat(seating.allowsCars()).isTrue();
            assertThat(seating.shownStatusOf(first)).contains(AllocationStatus.NONE);
            assertThat(seating.hintFor(null)).contains(new TransportHint(null, 0));
        }

        @ParameterizedTest
        @EnumSource(value = TransportMode.class, names = {"CLUB_BUS", "COMBINED"})
        @DisplayName("a mode with a bus hands out the bus places while there are no cars")
        void busPlaces(TransportMode mode) {
            TransportSeating seating = seating(TransportOffer.of(mode, oneWithOneSubstitute()), List.of());

            assertThat(seating.requesters())
                    .isEqualTo(requesters(AllocationStatus.PLACE, AllocationStatus.SUBSTITUTE));
        }

        @Test
        @DisplayName("a mode without a bus ignores the bus capacity and leaves everybody not seated")
        void withoutBus() {
            TransportSeating seating =
                    seating(TransportOffer.of(TransportMode.CARPOOL, oneWithOneSubstitute()), List.of());

            assertThat(seating.requesters()).isEqualTo(requesters(AllocationStatus.NONE, AllocationStatus.NONE));
            assertThat(seating.totals()).isEqualTo(new ServiceTotals(0, 0, 0, 2, 0, 2));
        }

        @Test
        @DisplayName("an unlimited bus gives everybody a place")
        void unlimitedBus() {
            TransportSeating seating = seating(TransportOffer.of(TransportMode.CLUB_BUS), List.of());

            assertThat(seating.requesters()).isEqualTo(requesters(AllocationStatus.PLACE, AllocationStatus.PLACE));
        }

        @Test
        @DisplayName("names the driver of a passenger and counts the free car seats")
        void namesDriverAndCountsFreeSeats() {
            Car car = new Car(CarId.newId(), UserId.newId(), new CarSeats(3), null);
            EventRegistration passenger = first.withTransportRequest(
                    new TransportRequest(first.transportRequest().orElseThrow().requestedAt(), car.id()));

            TransportSeating seating = TransportSeating.of(TransportOffer.of(TransportMode.CARPOOL), List.of(car),
                    List.of(passenger, second));

            assertThat(seating.shownStatusOf(passenger)).contains(AllocationStatus.PLACE);
            assertThat(seating.shownStatusOf(second)).contains(AllocationStatus.NONE);
            assertThat(seating.driverOf(passenger.id())).contains(car.driver());
            assertThat(seating.driverOf(second.id())).isEmpty();
            assertThat(seating.carFreeSeats()).isEqualTo(2);
        }

        @Test
        @DisplayName("a mode without cars and without a bus capacity shows no status")
        void noStatusWithoutCars() {
            TransportSeating seating = seating(TransportOffer.of(TransportMode.CLUB_BUS), List.of());

            assertThat(seating.shownStatusOf(first)).isEmpty();
        }

        @Test
        @DisplayName("a mode without cars hides the cars of the event")
        void hiddenCars() {
            Car car = new Car(CarId.newId(), UserId.newId(), new CarSeats(3), null);

            TransportSeating seating = seating(TransportOffer.of(TransportMode.CLUB_BUS), List.of(car));

            assertThat(seating.cars()).isEmpty();
            assertThat(seating.allowsCars()).isFalse();
        }

        @Test
        @DisplayName("without transport there are no cars and nobody is listed")
        void notOffered() {
            Car car = new Car(CarId.newId(), UserId.newId(), new CarSeats(3), null);

            TransportSeating seating = seating(TransportOffer.none(), List.of(car));

            assertThat(seating.offered()).isFalse();
            assertThat(seating.cars()).isEmpty();
            assertThat(seating.requesters()).isEmpty();
        }
    }

    @Nested
    @DisplayName("transport choice of a registration")
    class ChoiceOfARegistration {

        private final EventRegistration asking = asking(0);
        private final EventRegistration notAsking = asking.withTransportRequest(null);

        private Optional<TransportChoice> choiceOf(TransportMode mode, List<Car> cars,
                                                   EventRegistration registration) {
            return TransportSeating.of(TransportOffer.of(mode), cars, List.of(registration)).choiceOf(registration);
        }

        private Car carOf(EventRegistration registration) {
            return new Car(CarId.newId(), registration.memberId().toUserId(), new CarSeats(3), null);
        }

        @Test
        @DisplayName("is absent while the event offers no transport")
        void absentWithoutTransport() {
            assertThat(choiceOf(TransportMode.NONE, List.of(carOf(asking)), asking)).isEmpty();
        }

        @ParameterizedTest
        @EnumSource(value = TransportMode.class, names = {"CLUB_BUS", "CARPOOL", "COMBINED"})
        @DisplayName("tells whether the member asked for transport")
        void askedOrNot(TransportMode mode) {
            assertThat(choiceOf(mode, List.of(), asking)).contains(new TransportChoice.WantsTransport());
            assertThat(choiceOf(mode, List.of(), notAsking)).contains(new TransportChoice.NoTransport());
        }

        @ParameterizedTest
        @EnumSource(value = TransportMode.class, names = {"CARPOOL", "COMBINED"})
        @DisplayName("is the car offer of a member who drives, with its seats")
        void offersCar(TransportMode mode) {
            assertThat(choiceOf(mode, List.of(carOf(notAsking)), notAsking))
                    .contains(new TransportChoice.OffersCar(new CarSeats(3)));
        }

        @Test
        @DisplayName("ignores a car hidden by the mode")
        void hiddenCarIgnored() {
            assertThat(choiceOf(TransportMode.CLUB_BUS, List.of(carOf(notAsking)), notAsking))
                    .contains(new TransportChoice.NoTransport());
        }
    }
}
