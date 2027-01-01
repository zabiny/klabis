package com.klabis.events.application;

import com.klabis.common.SecurityContextAuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.domain.Car;
import com.klabis.events.domain.CarSeats;
import com.klabis.events.domain.EventRepository;
import org.springframework.security.access.AccessDeniedException;
import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.Excuse;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.events.domain.Substitutes;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportOffer;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistrationRequestingTransport;
import static com.klabis.events.EventTestDataBuilder.aRegistrationWithSharedServices;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("EventTransportService Unit Tests")
class EventTransportServiceTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    @Mock
    private EventManagementPort eventManagement;
    @Mock
    private EventRepository eventRepository;
    @Mock
    private com.klabis.members.Members members;

    private final UserId viewer = UserId.newId();

    private final EventActingCapacity actingCapacity =
            new EventActingCapacity(SecurityContextAuthorizationEvaluator.create());

    private EventTransportPort service;

    private final MemberId first = new MemberId(UUID.randomUUID());
    private final MemberId second = new MemberId(UUID.randomUUID());
    private final MemberId excused = new MemberId(UUID.randomUUID());
    private final MemberId notWanting = new MemberId(UUID.randomUUID());

    @BeforeEach
    void setUp() {
        service = new EventTransportService(eventManagement, eventRepository, actingCapacity, members);
    }

    private void actingAs(Set<Authority> overAll, Map<Authority, Set<TargetRef>> overTargets) {
        TestSnapshots.authenticate(new MemberId(viewer.uuid()), overAll, overTargets);
    }

    private void actingAsRegistrationsManager() {
        actingAs(Set.of(Authority.EVENTS_REGISTER_MEMBER), Map.of());
    }

    private void actingFor(MemberId member) {
        actingAs(Set.of(), Map.of(Authority.EVENTS_REGISTER_MEMBER, Set.of(TargetRef.member(member.uuid()))));
    }

    private Event eventIn(TransportMode mode, Capacity capacity) {
        Event event = EventTestDataBuilder.anEvent()
                .withTransportOffer(TransportOffer.of(mode, capacity))
                .addRegistrations(List.of(
                        aRegistrationRequestingTransport(second, T0.plusSeconds(60)),
                        aRegistrationRequestingTransport(first, T0),
                        aRegistrationRequestingTransport(excused, T0.plusSeconds(30),
                                new Excuse(ExcuseReason.of("Nemoc"), T0)),
                        aRegistrationWithSharedServices(notWanting, SiCardNumber.of("4444"), false, false)))
                .buildPublished();
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
        return event;
    }

    @Test
    @DisplayName("lists members who want transport in the order of requests, not excused ones and not those who do not want it")
    void listsWantingMembers() {
        Event event = eventIn(TransportMode.CARPOOL, Capacity.unlimited());

        TransportOverview overview = service.getTransportOverview(event.getId(), viewer);

        assertThat(overview.seating().requesters())
                .extracting(requester -> requester.registration().memberId()).containsExactly(first, second);
    }

    @Test
    @DisplayName("derives the seating of the event")
    void derivesSeating() {
        Event event = eventIn(TransportMode.COMBINED, Capacity.limited(1, Substitutes.none()));

        TransportOverview overview = service.getTransportOverview(event.getId(), viewer);

        assertThat(overview.seating().totals().capacity()).isEqualTo(1);
        assertThat(overview.event()).isSameAs(event);
    }

    @Test
    @DisplayName("is not found for an event without transport")
    void notFoundWithoutTransport() {
        Event event = eventIn(TransportMode.NONE, Capacity.unlimited());

        assertThatThrownBy(() -> service.getTransportOverview(event.getId(), viewer))
                .isInstanceOf(EventNotFoundException.class);
    }

    private Event carpoolEvent() {
        Event event = EventTestDataBuilder.anEvent()
                .withDate(java.time.LocalDate.now().plusDays(30))
                .withTransportMode(TransportMode.CARPOOL)
                .buildPublished();
        when(eventRepository.findById(event.getId())).thenReturn(java.util.Optional.of(event));
        return event;
    }

    @org.junit.jupiter.api.Nested
    @DisplayName("cars")
    class Cars {

        @Test
        @DisplayName("any user offers a car of their own and the event is saved")
        void offersCar() {
            Event event = carpoolEvent();

            service.offerCar(event.getId(), viewer, new CarSeats(3), "odjezd 7:00");

            assertThat(event.getCars()).singleElement().satisfies(car -> assertThat(car.isDrivenBy(viewer)).isTrue());
            org.mockito.Mockito.verify(eventRepository).save(event);
        }

        @Test
        @DisplayName("the driver changes and cancels their own car")
        void driverManagesCar() {
            Event event = carpoolEvent();
            Car car = event.offerCar(viewer, new CarSeats(2), null);

            service.changeCar(event.getId(), car.id(), new CarSeats(3), "x", viewer);
            assertThat(event.findCar(car.id()).orElseThrow().seats()).isEqualTo(new CarSeats(3));

            service.cancelCar(event.getId(), car.id(), viewer);
            assertThat(event.getCars()).isEmpty();
        }

        @Test
        @DisplayName("somebody who is neither the driver nor acting for everyone is denied, also with a grant over a member")
        void strangerDenied() {
            Event event = carpoolEvent();
            Car car = event.offerCar(UserId.newId(), new CarSeats(2), null);
            actingFor(new MemberId(UUID.randomUUID()));

            assertThatThrownBy(() -> service.changeCar(event.getId(), car.id(), new CarSeats(3), null, viewer))
                    .isInstanceOf(AccessDeniedException.class);
            assertThatThrownBy(() -> service.cancelCar(event.getId(), car.id(), viewer))
                    .isInstanceOf(AccessDeniedException.class);
            assertThat(event.getCars()).hasSize(1);
        }

        @Test
        @DisplayName("somebody acting for everyone at the event manages any car")
        void actingForEveryoneManagesAnyCar() {
            Event event = carpoolEvent();
            Car car = event.offerCar(UserId.newId(), new CarSeats(2), null);
            actingAsRegistrationsManager();

            service.cancelCar(event.getId(), car.id(), viewer);

            assertThat(event.getCars()).isEmpty();
        }

        @Test
        @DisplayName("the overview tells the viewer what they may do with cars")
        void overviewPermissions() {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(java.time.LocalDate.now().plusDays(30))
                    .withTransportMode(TransportMode.CARPOOL)
                    .buildPublished();
            Car mine = event.offerCar(viewer, new CarSeats(2), null);
            event.offerCar(UserId.newId(), new CarSeats(2), null);
            when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);

            TransportOverview overview = service.getTransportOverview(event.getId(), viewer);

            assertThat(overview.canOfferCar()).isFalse();
            assertThat(overview.manageableCars()).containsExactly(mine.id());
            assertThat(service.getTransportOverview(event.getId(), UserId.newId()).canOfferCar()).isTrue();
        }
    }

    @org.junit.jupiter.api.Nested
    @DisplayName("seating")
    class Seating {

        private final MemberId passenger = new MemberId(UUID.randomUUID());

        private Event eventWithCar(UserId driver) {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(java.time.LocalDate.now().plusDays(30))
                    .withTransportMode(TransportMode.CARPOOL)
                    .addRegistrations(List.of(aRegistrationRequestingTransport(passenger, T0)))
                    .buildPublished();
            event.offerCar(driver, new CarSeats(2), null);
            org.mockito.Mockito.lenient().when(eventRepository.findById(event.getId())).thenReturn(java.util.Optional.of(event));
            org.mockito.Mockito.lenient().when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
            return event;
        }

        @Test
        @DisplayName("somebody with authority over the member seats and unseats them")
        void memberManagerSeats() {
            Event event = eventWithCar(UserId.newId());
            Car car = event.getCars().get(0);
            actingFor(passenger);

            service.seatPassenger(event.getId(), car.id(), passenger, viewer);
            assertThat(event.transportSeating().passengersOf(car.id())).hasSize(1);

            service.unseatPassenger(event.getId(), car.id(), passenger, viewer);
            assertThat(event.transportSeating().passengersOf(car.id())).isEmpty();
        }

        @Test
        @DisplayName("the driver seats and unseats in their own car")
        void driverSeats() {
            Event event = eventWithCar(viewer);
            Car car = event.getCars().get(0);

            service.seatPassenger(event.getId(), car.id(), passenger, viewer);
            assertThat(event.transportSeating().passengersOf(car.id())).hasSize(1);

            service.unseatPassenger(event.getId(), car.id(), passenger, viewer);
            assertThat(event.transportSeating().passengersOf(car.id())).isEmpty();
        }

        @Test
        @DisplayName("a driver of another car and a member without relation are denied")
        void strangersDenied() {
            Event event = eventWithCar(UserId.newId());
            Car car = event.getCars().get(0);

            assertThatThrownBy(() -> service.seatPassenger(event.getId(), car.id(), passenger, viewer))
                    .isInstanceOf(AccessDeniedException.class);
            assertThatThrownBy(() -> service.unseatPassenger(event.getId(), car.id(), passenger, viewer))
                    .isInstanceOf(AccessDeniedException.class);
        }

        @Test
        @DisplayName("a driver cannot move a passenger of another car, somebody acting for the member can")
        void driverCannotTakePassengerOfAnotherCar() {
            Event event = eventWithCar(viewer);
            Car mine = event.getCars().get(0);
            Car other = event.offerCar(UserId.newId(), new CarSeats(2), null);
            event.seatPassenger(other.id(), passenger);

            assertThatThrownBy(() -> service.seatPassenger(event.getId(), mine.id(), passenger, viewer))
                    .isInstanceOf(AccessDeniedException.class);
            assertThat(service.getTransportOverview(event.getId(), viewer).seatOptions()).isEmpty();

            actingFor(passenger);
            service.seatPassenger(event.getId(), mine.id(), passenger, viewer);
            assertThat(event.transportSeating().passengersOf(mine.id())).hasSize(1);
        }

        @Test
        @DisplayName("the overview offers seat options with names and unseat only where allowed")
        void overviewOptions() {
            Event event = eventWithCar(viewer);
            Car car = event.getCars().get(0);
            when(members.findByIds(java.util.Set.of(passenger))).thenReturn(java.util.Map.of(passenger,
                    com.klabis.members.MemberDtoBuilder.builder().memberId(passenger.uuid())
                            .firstName("Jan").lastName("Novák").build()));

            TransportOverview overview = service.getTransportOverview(event.getId(), viewer);

            assertThat(overview.seatOptions().get(car.id()))
                    .containsExactly(new TransportOverview.SeatOption(passenger.uuid(), "Jan Novák"));
            assertThat(overview.unseatablePassengers()).isEmpty();

            service.seatPassenger(event.getId(), car.id(), passenger, viewer);
            TransportOverview seated = service.getTransportOverview(event.getId(), viewer);
            assertThat(seated.seatOptions()).isEmpty();
            assertThat(seated.unseatablePassengers()).containsExactly(passenger.uuid());
        }

        @Test
        @DisplayName("the overview offers no seat in a full car")
        void overviewOffersNoSeatInFullCar() {
            MemberId waiting = new MemberId(UUID.randomUUID());
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(java.time.LocalDate.now().plusDays(30))
                    .withTransportMode(TransportMode.CARPOOL)
                    .addRegistrations(List.of(aRegistrationRequestingTransport(passenger, T0),
                            aRegistrationRequestingTransport(waiting, T0.plusSeconds(60))))
                    .buildPublished();
            Car car = event.offerCar(viewer, new CarSeats(1), null);
            event.seatPassenger(car.id(), passenger);
            when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
            org.mockito.Mockito.lenient().when(members.findByIds(org.mockito.ArgumentMatchers.anyCollection()))
                    .thenReturn(java.util.Map.of(waiting, com.klabis.members.MemberDtoBuilder.builder()
                            .memberId(waiting.uuid()).firstName("Petr").lastName("Svoboda").build()));

            TransportOverview overview = service.getTransportOverview(event.getId(), viewer);

            assertThat(overview.seatOptions()).isEmpty();
        }

        @Test
        @DisplayName("a stranger gets neither options nor unseat")
        void overviewForStranger() {
            Event event = eventWithCar(UserId.newId());

            TransportOverview overview = service.getTransportOverview(event.getId(), viewer);

            assertThat(overview.seatOptions()).isEmpty();
            assertThat(overview.unseatablePassengers()).isEmpty();
        }
    }
}
