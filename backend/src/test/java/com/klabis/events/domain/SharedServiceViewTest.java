package com.klabis.events.domain;

import com.klabis.common.users.UserId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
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
            assertThat(totals(TransportOffer.none(), wanting(2))).isEqualTo(new ServiceTotals(0, 0, 0, 0, 0, 0));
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

        private SharedServiceView view(boolean transport, EventRegistration... registrations) {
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
}
