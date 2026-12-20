package com.klabis.events.application;

import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.Excuse;
import com.klabis.events.domain.Substitutes;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportOffer;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.common.users.UserId;
import com.klabis.events.domain.Car;
import com.klabis.events.domain.CarId;
import com.klabis.events.domain.CarSeats;
import com.klabis.members.application.UserContact;
import com.klabis.members.application.UserContacts;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.springframework.security.access.AccessDeniedException;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistrationRequestingTransport;
import static com.klabis.events.EventTestDataBuilder.aRegistrationWithSharedServices;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("TransportListService Unit Tests")
class TransportListServiceTest {

    @Mock
    private EventManagementPort eventManagement;

    @Mock
    private Members members;

    @Mock
    private UserContacts userContacts;

    private TransportListPort service;

    @BeforeEach
    void setUp() {
        service = new TransportListService(eventManagement, members, userContacts);
    }

    private static UserContact contact(MemberId id, String firstName, String lastName) {
        return new UserContact(id.toUserId(), firstName, lastName, null, null);
    }

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    private final MemberId karel = new MemberId(UUID.randomUUID());
    private final MemberId jan = new MemberId(UUID.randomUUID());
    private final MemberId eva = new MemberId(UUID.randomUUID());
    private final MemberId petr = new MemberId(UUID.randomUUID());

    private void stubMembers() {
        when(userContacts.resolve(any())).thenReturn(List.of(
                contact(karel, "Karel", "Zeman"),
                contact(jan, "Jan", "Adam"),
                contact(eva, "Eva", "Nová"),
                contact(petr, "Petr", "Dlouhý")));
        when(members.findEffectiveTelephonesByIds(any())).thenReturn(Map.of(
                karel, "+420111222333",
                jan, "+420777888999"));
    }

    private Event busEvent(Capacity capacity, EventRegistration... registrations) {
        Event event = EventTestDataBuilder.anEvent()
                .withName("Camp")
                .withTransportOffer(TransportOffer.of(TransportMode.CLUB_BUS, capacity))
                .addRegistrations(List.of(registrations))
                .buildPublished();
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
        return event;
    }

    @Test
    @DisplayName("lists members who asked for transport in the order of requests with effective telephone and count, not excused ones")
    void listsInOrderOfRequestsWithoutExcused() {
        Event event = busEvent(Capacity.unlimited(),
                aRegistrationRequestingTransport(karel, T0.plusSeconds(60)),
                aRegistrationRequestingTransport(jan, T0),
                aRegistrationRequestingTransport(eva, T0.plusSeconds(30), new Excuse(ExcuseReason.of("Nemoc"), T0)),
                aRegistrationWithSharedServices(petr, SiCardNumber.of("4444"), false, false));
        stubMembers();

        TransportList result = service.getTransportList(event.getId());

        assertThat(result.eventId()).isEqualTo(event.getId());
        assertThat(result.eventName()).isEqualTo("Camp");
        assertThat(result.count()).isEqualTo(2);
        assertThat(result.rows()).containsExactly(
                new TransportList.Row("Jan", "Adam", "+420777888999", false, TransportList.Group.BUS, null),
                new TransportList.Row("Karel", "Zeman", "+420111222333", false, TransportList.Group.BUS, null));
    }

    @Test
    @DisplayName("lists members with a seat first and substitutes after them, leaves out members without a seat")
    void substitutesAfterSeats() {
        Event event = busEvent(Capacity.limited(2, Substitutes.limited(1)),
                aRegistrationRequestingTransport(petr, T0.plusSeconds(30)),
                aRegistrationRequestingTransport(karel, T0),
                aRegistrationRequestingTransport(eva, T0.plusSeconds(60)),
                aRegistrationRequestingTransport(jan, T0.plusSeconds(20)));
        stubMembers();

        TransportList result = service.getTransportList(event.getId());

        assertThat(result.count()).isEqualTo(2);
        assertThat(result.rows()).containsExactly(
                new TransportList.Row("Karel", "Zeman", "+420111222333", false, TransportList.Group.BUS, null),
                new TransportList.Row("Jan", "Adam", "+420777888999", false, TransportList.Group.BUS, null),
                new TransportList.Row("Petr", "Dlouhý", null, true, TransportList.Group.BUS, null));
    }

    @Test
    @DisplayName("does not list an excused member who would otherwise hold a seat, the next one moves up")
    void excusedDoesNotTakeSeat() {
        Event event = busEvent(Capacity.limited(1, Substitutes.none()),
                aRegistrationRequestingTransport(karel, T0, new Excuse(ExcuseReason.of("Nemoc"), T0)),
                aRegistrationRequestingTransport(jan, T0.plusSeconds(10)));
        stubMembers();

        TransportList result = service.getTransportList(event.getId());

        assertThat(result.rows()).containsExactly(new TransportList.Row("Jan", "Adam", "+420777888999", false, TransportList.Group.BUS, null));
    }

    @Test
    @DisplayName("a member without a telephone has a null telephone")
    void missingTelephone() {
        MemberId id = new MemberId(UUID.randomUUID());
        Event event = EventTestDataBuilder.anEvent()
                .withSharedTransportEnabled(true)
                .addRegistration(aRegistrationWithSharedServices(id, SiCardNumber.of("1111"), true, false))
                .buildPublished();
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
        when(userContacts.resolve(any())).thenReturn(List.of(contact(id, "Jan", "Adam")));
        when(members.findEffectiveTelephonesByIds(any())).thenReturn(Map.of());

        assertThat(service.getTransportList(event.getId()).rows())
                .containsExactly(new TransportList.Row("Jan", "Adam", null, false, TransportList.Group.BUS, null));
    }

    @Test
    @DisplayName("is refused when the event does not offer shared transport")
    void refusedWithoutOffer() {
        Event event = EventTestDataBuilder.anEvent().withSharedTransportEnabled(false).buildPublished();
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);

        assertThatThrownBy(() -> service.getTransportList(event.getId()))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(members, userContacts);
    }

    private final UserId driverUser = UserId.newId();

    private Event carEvent(TransportOffer offer, Car car, EventRegistration... registrations) {
        Event event = EventTestDataBuilder.anEvent()
                .withName("Camp")
                .withTransportOffer(offer)
                .withCars(car == null ? List.of() : List.of(car))
                .addRegistrations(List.of(registrations))
                .buildPublished();
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
        return event;
    }

    @Test
    @DisplayName("groups rows by car (driver first, then passengers), bus seats, bus substitutes and not seated members")
    void groupedByCarsAndBus() {
        Car car = new Car(CarId.newId(), driverUser, new CarSeats(2), null);
        Event event = carEvent(TransportOffer.of(TransportMode.COMBINED, Capacity.limited(1, Substitutes.limited(1))), car,
                aRegistrationRequestingTransport(petr, T0),
                EventTestDataBuilder.aRegistrationSeatedInCar(karel, T0.plusSeconds(10), car.id()),
                aRegistrationRequestingTransport(jan, T0.plusSeconds(20)),
                aRegistrationRequestingTransport(eva, T0.plusSeconds(30)));
        when(userContacts.resolve(any())).thenReturn(List.of(
                new UserContact(driverUser, "Pavel", "Novák", null, "+420555000111"),
                contact(karel, "Karel", "Zeman"),
                contact(jan, "Jan", "Adam"),
                contact(eva, "Eva", "Nová"),
                contact(petr, "Petr", "Dlouhý")));
        when(members.findEffectiveTelephonesByIds(any())).thenReturn(Map.of(karel, "+420111222333"));

        TransportList result = service.getTransportList(event.getId());

        assertThat(result.rows()).containsExactly(
                new TransportList.Row("Pavel", "Novák", "+420555000111", false, TransportList.Group.CAR, "Pavel Novák"),
                new TransportList.Row("Karel", "Zeman", "+420111222333", false, TransportList.Group.CAR, "Pavel Novák"),
                new TransportList.Row("Petr", "Dlouhý", null, false, TransportList.Group.BUS, null),
                new TransportList.Row("Jan", "Adam", null, true, TransportList.Group.BUS, null),
                new TransportList.Row("Eva", "Nová", null, false, TransportList.Group.NOT_SEATED, null));
        assertThat(result.count()).isEqualTo(3);
    }

    @Test
    @DisplayName("lists a driver who is not registered, and counts the driver as a person with a place")
    void driverWithoutRegistration() {
        Car car = new Car(CarId.newId(), driverUser, new CarSeats(2), null);
        Event event = carEvent(TransportOffer.of(TransportMode.CARPOOL), car,
                EventTestDataBuilder.aRegistrationSeatedInCar(karel, T0, car.id()));
        when(userContacts.resolve(any())).thenReturn(List.of(
                new UserContact(driverUser, "Pavel", "Novák", null, "+420555000111"),
                contact(karel, "Karel", "Zeman")));
        when(members.findEffectiveTelephonesByIds(any())).thenReturn(Map.of());

        TransportList result = service.getTransportList(event.getId());

        assertThat(result.count()).isEqualTo(2);
        assertThat(result.rows()).extracting(TransportList.Row::lastName).containsExactly("Novák", "Zeman");
    }

    @Test
    @DisplayName("in the carpool mode a member sitting in no car is not seated yet")
    void carpoolNotSeated() {
        Event event = carEvent(TransportOffer.of(TransportMode.CARPOOL), null,
                aRegistrationRequestingTransport(karel, T0));
        stubMembers();

        TransportList result = service.getTransportList(event.getId());

        assertThat(result.count()).isEqualTo(0);
        assertThat(result.rows()).containsExactly(
                new TransportList.Row("Karel", "Zeman", "+420111222333", false, TransportList.Group.NOT_SEATED, null));
    }

    @Test
    @DisplayName("in the bus-only mode a member without a seat or substitute place is not listed")
    void busOnlyOmitsNotSeated() {
        Event event = busEvent(Capacity.limited(1, Substitutes.none()),
                aRegistrationRequestingTransport(karel, T0),
                aRegistrationRequestingTransport(jan, T0.plusSeconds(10)));
        stubMembers();

        assertThat(service.getTransportList(event.getId()).rows()).extracting(TransportList.Row::lastName)
                .containsExactly("Zeman");
    }
}
