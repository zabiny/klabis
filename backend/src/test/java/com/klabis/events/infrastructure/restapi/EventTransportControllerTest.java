package com.klabis.events.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.events.EventDetailStubs;
import com.klabis.events.EventId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.EventsWebMvcTest;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventNotFoundException;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.application.EventTransportPort;
import com.klabis.events.application.TransportOverview;
import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.Car;
import com.klabis.events.domain.CarId;
import com.klabis.events.domain.CarSeats;
import com.klabis.events.domain.CarNotFoundException;
import com.klabis.events.domain.CarSeatsBelowPassengersException;
import com.klabis.common.users.UserId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.Substitutes;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportOffer;
import com.klabis.members.MemberId;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.domain.SyncPairing;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistrationRequestingTransport;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Event transport API")
@EventsWebMvcTest
class EventTransportControllerTest {

    private static final String EVENT_ID = "00000000-0000-0000-0000-0000000000e1";
    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private EventManagementPort eventManagement;
    @Autowired
    private EventRegistrationPort registrationService;
    @Autowired
    private EventTransportPort transportPort;
    @Autowired
    private SyncPairingLookup pairingLookup;

    private final EventId eventId = new EventId(UUID.fromString(EVENT_ID));
    private final MemberId first = new MemberId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private final MemberId second = new MemberId(UUID.fromString("22222222-2222-2222-2222-222222222222"));

    @BeforeEach
    void setUp() {
        EventDetailStubs.delegateToGetEvent(eventManagement);
        when(pairingLookup.pairingOf(any())).thenReturn(SyncPairing.NONE);
        when(registrationService.listRegistrations(any())).thenReturn(List.of());
    }

    private Event stubEvent(TransportMode mode, Capacity capacity, boolean published) {
        EventTestDataBuilder builder = EventTestDataBuilder.anEventWithId(eventId)
                .withTransportOffer(TransportOffer.of(mode, capacity))
                .addRegistrations(List.of(
                        aRegistrationRequestingTransport(second, T0.plusSeconds(60)),
                        aRegistrationRequestingTransport(first, T0)));
        Event event = published ? builder.buildPublished() : builder.build();
        when(eventManagement.getEvent(eq(eventId), anyBoolean())).thenReturn(event);
        when(transportPort.getTransportOverview(eq(eventId), any())).thenAnswer(inv -> overviewOf(event, false, Set.of()));
        return event;
    }

    private static TransportOverview overviewOf(Event event, boolean canOffer, Set<CarId> manageable) {
        return new TransportOverview(event, event.transportSeating(), canOffer, manageable);
    }

    private ResultActions getTransport() throws Exception {
        return mockMvc.perform(get("/api/events/{eventId}/transport", EVENT_ID)
                .accept(MediaTypes.HAL_FORMS_JSON_VALUE));
    }

    @Nested
    @DisplayName("GET /api/events/{eventId}/transport")
    class TransportEndpoint {

        @Test
        @DisplayName("a reader of events gets the mode, members with status and member link, and the totals of a bus event")
        @WithKlabisMockUser(authorities = {com.klabis.common.users.Authority.EVENTS_READ})
        void readsBusEvent() throws Exception {
            stubEvent(TransportMode.COMBINED, Capacity.limited(1, Substitutes.limited(1)), true);

            getTransport()
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportMode").value("COMBINED"))
                    .andExpect(jsonPath("$.members.length()").value(2))
                    .andExpect(jsonPath("$.members[0].transportStatus").value("PLACE"))
                    .andExpect(jsonPath("$.members[0].carId").doesNotExist())
                    .andExpect(jsonPath("$.members[0].memberId").doesNotExist())
                    .andExpect(jsonPath("$.members[0]._links.member.href").value(endsWith("/api/users/" + first.uuid())))
                    .andExpect(jsonPath("$.members[1].transportStatus").value("SUBSTITUTE"))
                    .andExpect(jsonPath("$.members[1]._links.member.href").value(endsWith("/api/users/" + second.uuid())))
                    .andExpect(jsonPath("$.totals.count").value(1))
                    .andExpect(jsonPath("$.totals.capacity").value(1))
                    .andExpect(jsonPath("$.totals.free").value(0))
                    .andExpect(jsonPath("$.totals.missing").value(1))
                    .andExpect(jsonPath("$.totals.interested").value(2))
                    .andExpect(jsonPath("$.totals.substitutesWaiting").value(1))
                    .andExpect(jsonPath("$._links.self.href").exists())
                    .andExpect(jsonPath("$._links.event.href").exists());
        }

        @Test
        @DisplayName("members of a carpool event are not seated and there are no seats")
        @WithKlabisMockUser(authorities = {})
        void readsCarpoolEvent() throws Exception {
            stubEvent(TransportMode.CARPOOL, Capacity.unlimited(), true);

            getTransport()
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportMode").value("CARPOOL"))
                    .andExpect(jsonPath("$.members[0].transportStatus").value("NONE"))
                    .andExpect(jsonPath("$.members[1].transportStatus").value("NONE"))
                    .andExpect(jsonPath("$.totals.count").value(0))
                    .andExpect(jsonPath("$.totals.capacity").value(0))
                    .andExpect(jsonPath("$.totals.free").value(0))
                    .andExpect(jsonPath("$.totals.missing").value(2))
                    .andExpect(jsonPath("$.totals.interested").value(2));
        }

        @Test
        @DisplayName("an unlimited bus has no capacity, no free seats and no missing seats")
        @WithKlabisMockUser(authorities = {})
        void unlimitedBus() throws Exception {
            stubEvent(TransportMode.CLUB_BUS, Capacity.unlimited(), true);

            getTransport()
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totals.count").value(2))
                    .andExpect(jsonPath("$.totals.capacity").doesNotExist())
                    .andExpect(jsonPath("$.totals.free").doesNotExist())
                    .andExpect(jsonPath("$.totals.missing").value(0));
        }

        @Test
        @DisplayName("is not found when the event has no transport or is a draft")
        @WithKlabisMockUser(authorities = {})
        void notFound() throws Exception {
            when(transportPort.getTransportOverview(eq(eventId), any())).thenThrow(new EventNotFoundException(eventId));

            getTransport().andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("requires authentication")
        void unauthorized() throws Exception {
            getTransport().andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("transport link on the event detail")
    class TransportLink {

        private ResultActions getDetail() throws Exception {
            return mockMvc.perform(get("/api/events/{id}", EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE));
        }

        @Test
        @DisplayName("is present for every mode with transport")
        @WithKlabisMockUser(authorities = {com.klabis.common.users.Authority.EVENTS_READ})
        void presentPerMode() throws Exception {
            for (TransportMode mode : List.of(TransportMode.CLUB_BUS, TransportMode.CARPOOL, TransportMode.COMBINED)) {
                stubEvent(mode, Capacity.unlimited(), true);

                getDetail().andExpect(status().isOk())
                        .andExpect(jsonPath("$._links.transport.href").value(endsWith("/api/events/" + EVENT_ID + "/transport")));
            }
        }

        @Test
        @DisplayName("is absent without transport")
        @WithKlabisMockUser(authorities = {com.klabis.common.users.Authority.EVENTS_READ})
        void absentWithoutTransport() throws Exception {
            stubEvent(TransportMode.NONE, Capacity.unlimited(), true);

            getDetail().andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.transport").doesNotExist());
        }

        @Test
        @DisplayName("is absent on a draft event")
        @WithKlabisMockUser(authorities = {com.klabis.common.users.Authority.EVENTS_READ, com.klabis.common.users.Authority.EVENTS_MANAGE})
        void absentOnDraft() throws Exception {
            stubEvent(TransportMode.CARPOOL, Capacity.unlimited(), false);

            getDetail().andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.transport").doesNotExist());
        }
    }

    @Nested
    @DisplayName("cars")
    class CarsOnTheTab {

        private static final String USER_ID = "99999999-9999-9999-9999-999999999999";
        private final UserId driverId = new UserId(UUID.fromString("44444444-4444-4444-4444-444444444444"));

        private Car stubEventWithCar(boolean canOffer, boolean manageable) {
            Car car = new Car(CarId.newId(), driverId, new CarSeats(3), "odjezd 7:00 Hlinky");
            Event event = Event.reconstruct(eventId, "Race", java.time.LocalDate.now().plusDays(30), "Forest", "Club",
                    null, new java.util.LinkedHashSet<>(), null, com.klabis.events.domain.RegistrationDeadlines.none(),
                    com.klabis.events.domain.EventStatus.ACTIVE, null, List.of(), null, null,
                    TransportOffer.of(TransportMode.CARPOOL),
                    com.klabis.events.domain.AccommodationOffer.none(), com.klabis.events.domain.SiPolicy.defaultPolicy(), null,
                    new java.util.ArrayList<>(List.of(
                            EventRegistration.reconstruct(UUID.randomUUID(), T0,
                                    com.klabis.events.domain.EventRegistrationCreateEventRegistrationBuilder.builder()
                                            .memberId(first).siCardNumber(com.klabis.events.domain.SiCardNumber.of("123456"))
                                            .build(),
                                    new com.klabis.events.domain.TransportRequest(T0, car.id()), false, null, false))),
                    List.of(car), null);
            when(eventManagement.getEvent(eq(eventId), anyBoolean())).thenReturn(event);
            when(transportPort.getTransportOverview(eq(eventId), any()))
                    .thenAnswer(inv -> overviewOf(event, canOffer, manageable ? Set.of(car.id()) : Set.of()));
            return car;
        }

        @Test
        @DisplayName("shows the car with driver link, seats, free seats, note and passenger links")
        @WithKlabisMockUser(authorities = {})
        void showsCars() throws Exception {
            Car car = stubEventWithCar(false, false);

            getTransport()
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.cars.length()").value(1))
                    .andExpect(jsonPath("$.cars[0].seats").value(3))
                    .andExpect(jsonPath("$.cars[0].freeSeats").value(2))
                    .andExpect(jsonPath("$.cars[0].note").value("odjezd 7:00 Hlinky"))
                    .andExpect(jsonPath("$.cars[0].driverId").doesNotExist())
                    .andExpect(jsonPath("$.cars[0]._links.driver.href").value(endsWith("/api/users/" + driverId.uuid())))
                    .andExpect(jsonPath("$.cars[0].passengers.length()").value(1))
                    .andExpect(jsonPath("$.cars[0].passengers[0]._links.member.href")
                            .value(endsWith("/api/users/" + first.uuid())))
                    .andExpect(jsonPath("$.members[0].carId").value(car.id().value().toString()))
                    .andExpect(jsonPath("$.members[0].transportStatus").value("PLACE"))
                    .andExpect(jsonPath("$.totals.capacity").value(3))
                    .andExpect(jsonPath("$.totals.count").value(1))
                    .andExpect(jsonPath("$.totals.free").value(2));
        }

        @Test
        @DisplayName("offers offerCar when the viewer may offer a car and updateCar/cancelCar on manageable cars only")
        @WithKlabisMockUser(authorities = {})
        void templatesFollowOverview() throws Exception {
            Car car = stubEventWithCar(true, true);

            getTransport()
                    .andExpect(jsonPath("$._templates.offerCar.method").value("POST"))
                    .andExpect(jsonPath("$.cars[0]._templates.updateCar.method").value("PATCH"))
                    .andExpect(jsonPath("$.cars[0]._templates.cancelCar.method").value("DELETE"))
                    .andExpect(jsonPath("$.cars[0]._links.self.href")
                            .value(endsWith("/api/events/" + EVENT_ID + "/cars/" + car.id().value())));
        }

        @Test
        @DisplayName("offers no car templates to a viewer who may do nothing with cars")
        @WithKlabisMockUser(authorities = {})
        void noTemplates() throws Exception {
            Car car = stubEventWithCar(false, false);

            getTransport()
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.cars[0].id").value(car.id().value().toString()))
                    .andExpect(jsonPath("$._templates.offerCar").doesNotExist())
                    .andExpect(jsonPath("$.cars[0]._templates").doesNotExist());
        }

        @Test
        @DisplayName("POST /cars offers a car of the caller")
        @WithKlabisMockUser(userId = USER_ID, authorities = {})
        void offersCar() throws Exception {
            mockMvc.perform(post("/api/events/{eventId}/cars", EVENT_ID)
                            .contentType("application/json").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"seats\":3,\"note\":\"odjezd 7:00\"}"))
                    .andExpect(status().isNoContent());

            verify(transportPort).offerCar(eventId, new UserId(UUID.fromString(USER_ID)), new CarSeats(3), "odjezd 7:00");
        }

        @Test
        @DisplayName("POST /cars with fewer than one seat is a bad request")
        @WithKlabisMockUser(userId = USER_ID, authorities = {})
        void rejectsZeroSeats() throws Exception {
            mockMvc.perform(post("/api/events/{eventId}/cars", EVENT_ID)
                            .contentType("application/json").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"seats\":0}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("PATCH /cars/{carId} changes the car")
        @WithKlabisMockUser(userId = USER_ID, authorities = {})
        void changesCar() throws Exception {
            CarId carId = CarId.newId();

            mockMvc.perform(patch("/api/events/{eventId}/cars/{carId}", EVENT_ID, carId.value())
                            .contentType("application/json").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"seats\":4}"))
                    .andExpect(status().isNoContent());

            verify(transportPort).changeCar(eventId, carId, new CarSeats(4), null,
                    new UserId(UUID.fromString(USER_ID)));
        }

        @Test
        @DisplayName("seats below the passengers answer with the passenger count in the error")
        @WithKlabisMockUser(userId = USER_ID, authorities = {})
        void seatsBelowPassengers() throws Exception {
            CarId carId = CarId.newId();
            doThrow(new CarSeatsBelowPassengersException(3)).when(transportPort)
                    .changeCar(any(), any(), any(), any(), any());

            mockMvc.perform(patch("/api/events/{eventId}/cars/{carId}", EVENT_ID, carId.value())
                            .contentType("application/json").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"seats\":2}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value(endsWith("/errors/car-seats-below-passengers")))
                    .andExpect(jsonPath("$.passengers").value(3))
                    .andExpect(jsonPath("$.field").value("seats"));
        }

        @Test
        @DisplayName("DELETE /cars/{carId} cancels the car and an unknown car is not found")
        @WithKlabisMockUser(userId = USER_ID, authorities = {})
        void cancelsCar() throws Exception {
            CarId carId = CarId.newId();

            mockMvc.perform(delete("/api/events/{eventId}/cars/{carId}", EVENT_ID, carId.value())
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNoContent());
            verify(transportPort).cancelCar(eventId, carId, new UserId(UUID.fromString(USER_ID)));

            doThrow(new CarNotFoundException(carId)).when(transportPort).cancelCar(any(), any(), any());
            mockMvc.perform(delete("/api/events/{eventId}/cars/{carId}", EVENT_ID, carId.value())
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.type").value(endsWith("/errors/car-not-found")));
        }

        private void stubSeating(Car car, boolean seatable, boolean unseatable) {
            Event event = eventManagement.getEvent(eventId, false);
            when(transportPort.getTransportOverview(eq(eventId), any())).thenAnswer(inv -> {
                TransportOverview base = overviewOf(event, false, Set.of());
                return new TransportOverview(event, base.seating(), false, Set.of(),
                        seatable ? java.util.Map.of(car.id(), List.of(
                                new TransportOverview.SeatOption(second.uuid(), "Jan Novák"))) : java.util.Map.of(),
                        unseatable ? Set.of(first.uuid()) : Set.of());
            });
        }

        @Test
        @DisplayName("offers seatPassenger with the members the viewer may seat and unseatPassenger on passengers")
        @WithKlabisMockUser(authorities = {})
        void seatingTemplates() throws Exception {
            Car car = stubEventWithCar(false, false);
            stubSeating(car, true, true);

            getTransport()
                    .andExpect(jsonPath("$.cars[0]._templates.seatPassenger.method").value("POST"))
                    .andExpect(jsonPath("$.cars[0]._templates.seatPassenger.target")
                            .value(endsWith("/cars/" + car.id().value() + "/passengers")))
                    .andExpect(jsonPath("$.cars[0]._templates.seatPassenger.properties[?(@.name=='memberId')].options.inline[0].value")
                            .value(second.uuid().toString()))
                    .andExpect(jsonPath("$.cars[0]._templates.seatPassenger.properties[?(@.name=='memberId')].options.inline[0].prompt")
                            .value("Jan Novák"))
                    .andExpect(jsonPath("$.cars[0]._templates.updateCar").doesNotExist())
                    .andExpect(jsonPath("$.cars[0].passengers[0]._templates.unseatPassenger.method").value("DELETE"));
        }

        @Test
        @DisplayName("offers no seating templates to a viewer who may seat nobody")
        @WithKlabisMockUser(authorities = {})
        void noSeatingTemplates() throws Exception {
            Car car = stubEventWithCar(false, false);
            stubSeating(car, false, false);

            getTransport()
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.cars[0].id").value(car.id().value().toString()))
                    .andExpect(jsonPath("$.cars[0].passengers[0]").exists())
                    .andExpect(jsonPath("$.cars[0]._templates").doesNotExist())
                    .andExpect(jsonPath("$.cars[0].passengers[0]._templates").doesNotExist());
        }

        @Test
        @DisplayName("POST /cars/{carId}/passengers seats the member and DELETE takes them out")
        @WithKlabisMockUser(userId = USER_ID, authorities = {})
        void seatsAndUnseats() throws Exception {
            CarId carId = CarId.newId();

            mockMvc.perform(post("/api/events/{eventId}/cars/{carId}/passengers", EVENT_ID, carId.value())
                            .contentType("application/json").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"memberId\":\"" + first.uuid() + "\"}"))
                    .andExpect(status().isNoContent());
            verify(transportPort).seatPassenger(eventId, carId, first, new UserId(UUID.fromString(USER_ID)));

            mockMvc.perform(delete("/api/events/{eventId}/cars/{carId}/passengers/{memberId}", EVENT_ID,
                            carId.value(), first.uuid()).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNoContent());
            verify(transportPort).unseatPassenger(eventId, carId, first, new UserId(UUID.fromString(USER_ID)));
        }

        @Test
        @DisplayName("a refused seating is a bad request with its error type, a stranger gets 403")
        @WithKlabisMockUser(userId = USER_ID, authorities = {})
        void seatingErrors() throws Exception {
            CarId carId = CarId.newId();
            doThrow(com.klabis.events.domain.CarSeatingNotAllowedException.carFull())
                    .when(transportPort).seatPassenger(any(), any(), any(), any());
            mockMvc.perform(post("/api/events/{eventId}/cars/{carId}/passengers", EVENT_ID, carId.value())
                            .contentType("application/json").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"memberId\":\"" + first.uuid() + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value(endsWith("/errors/car-seating-car-full")));

            doThrow(new org.springframework.security.access.AccessDeniedException("no"))
                    .when(transportPort).unseatPassenger(any(), any(), any(), any());
            mockMvc.perform(delete("/api/events/{eventId}/cars/{carId}/passengers/{memberId}", EVENT_ID,
                            carId.value(), first.uuid()).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }
    }
}
