package com.klabis.events.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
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
    private AuthorizationEvaluator authorizationEvaluator;

    private final UserId viewer = UserId.newId();

    private EventTransportPort service;

    private final MemberId first = new MemberId(UUID.randomUUID());
    private final MemberId second = new MemberId(UUID.randomUUID());
    private final MemberId excused = new MemberId(UUID.randomUUID());
    private final MemberId notWanting = new MemberId(UUID.randomUUID());

    @BeforeEach
    void setUp() {
        service = new EventTransportService(eventManagement, eventRepository, authorizationEvaluator);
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

        assertThat(overview.members()).extracting(EventRegistration::memberId).containsExactly(first, second);
    }

    @Test
    @DisplayName("derives the seating of the event")
    void derivesSeating() {
        Event event = eventIn(TransportMode.COMBINED, Capacity.limited(1, Substitutes.none()));

        TransportOverview overview = service.getTransportOverview(event.getId(), viewer);

        assertThat(overview.seating().totals().seats()).isEqualTo(1);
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
        @DisplayName("somebody who is neither the driver nor a manager is denied")
        void strangerDenied() {
            Event event = carpoolEvent();
            Car car = event.offerCar(UserId.newId(), new CarSeats(2), null);

            assertThatThrownBy(() -> service.changeCar(event.getId(), car.id(), new CarSeats(3), null, viewer))
                    .isInstanceOf(AccessDeniedException.class);
            assertThatThrownBy(() -> service.cancelCar(event.getId(), car.id(), viewer))
                    .isInstanceOf(AccessDeniedException.class);
            assertThat(event.getCars()).hasSize(1);
        }

        @Test
        @DisplayName("the registrations manager and the event coordinator manage any car")
        void managersManageAnyCar() {
            Event event = carpoolEvent();
            Car first = event.offerCar(UserId.newId(), new CarSeats(2), null);
            Car second = event.offerCar(UserId.newId(), new CarSeats(2), null);

            when(authorizationEvaluator.has(Authority.EVENTS_REGISTER_MEMBER)).thenReturn(true);
            service.cancelCar(event.getId(), first.id(), viewer);

            when(authorizationEvaluator.has(Authority.EVENTS_REGISTER_MEMBER)).thenReturn(false);
            when(authorizationEvaluator.isAllowed(List.of(Authority.EVENTS_MANAGE_REGISTRATIONS),
                    TargetRef.event(event.getId().value()))).thenReturn(true);
            service.cancelCar(event.getId(), second.id(), viewer);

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
}
