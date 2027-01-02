package com.klabis.events.infrastructure.restapi;

import com.klabis.common.FixedApplicationClock;
import com.klabis.common.users.UserId;
import com.klabis.events.EventCategory;
import com.klabis.events.EventCategoryId;
import com.klabis.events.EventId;
import com.klabis.events.domain.AccommodationOffer;
import com.klabis.events.domain.AllowedRegistrationWindow;
import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.Car;
import com.klabis.events.domain.CarSeats;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventEditRegistrationCommandBuilder;
import com.klabis.events.domain.EventRegisterCommandBuilder;
import com.klabis.events.domain.EventStatus;
import com.klabis.events.domain.EventUpdateEventBuilder;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.events.domain.RegistrationNote;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.events.domain.SiPolicy;
import com.klabis.events.domain.SiUsage;
import com.klabis.events.domain.TransportChoice;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportOffer;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@DisplayName("Fingerprint of the values of the registration edit form")
@FixedApplicationClock("2026-06-10T10:00:00Z")
class RegistrationFormValuesTest {

    private static final LocalDate EVENT_DATE = LocalDate.of(2026, 7, 1);
    private static final EventCategory MEN = new EventCategory(new EventCategoryId(UUID.randomUUID()), null, "H21", null);
    private static final EventCategory WOMEN = new EventCategory(new EventCategoryId(UUID.randomUUID()), null, "D21", null);

    private final MemberId member = new MemberId(UUID.randomUUID());
    private final MemberId other = new MemberId(UUID.randomUUID());
    private final Event event = anEvent(LocalDate.of(2026, 7, 1));

    private static Event anEvent(LocalDate date) {
        return Event.reconstruct(EventId.generate(), "Race", date, "Forest", "Club", null,
                new LinkedHashSet<>(), null, RegistrationDeadlines.none(), EventStatus.ACTIVE, null,
                List.of(MEN, WOMEN), null, null, TransportOffer.of(TransportMode.CARPOOL), new AccommodationOffer(true, Capacity.unlimited()),
                new SiPolicy(SiUsage.OPTIONAL, true), null, new ArrayList<>(), new ArrayList<>(), null);
    }

    private void register(MemberId who, TransportChoice transport) {
        event.registerMember(who, EventRegisterCommandBuilder.builder()
                .siCardNumber("123456").categoryId(MEN.id()).transport(transport)
                .wantsSharedAccommodation(false).build(), AllowedRegistrationWindow.REGULAR, who.toUserId());
    }

    private static Event.EditRegistrationCommand unchanged() {
        return new Event.EditRegistrationCommand(SiCardNumber.of("123456"), MEN.id(),
                new TransportChoice.NoTransport(), false, null, null, false);
    }

    private static EventEditRegistrationCommandBuilder change() {
        return EventEditRegistrationCommandBuilder.builder(unchanged());
    }

    private void edit(Event.EditRegistrationCommand command) {
        event.editRegistration(member, command, AllowedRegistrationWindow.REGULAR, member.toUserId());
    }

    private String fingerprint() {
        return RegistrationFormValues.of(event, member).orElseThrow().entityTag().headerValue();
    }

    static Stream<Arguments> editedValues() {
        return Stream.of(
                value("SI card number", c -> c.siCardNumber(SiCardNumber.of("654321"))),
                value("no SI card number", c -> c.siCardNumber(null)),
                value("SI rental", c -> c.wantsToRentSi(true)),
                value("category", c -> c.categoryId(WOMEN.id())),
                value("transport wanted", c -> c.transport(new TransportChoice.WantsTransport())),
                value("car offered", c -> c.transport(new TransportChoice.OffersCar(new CarSeats(3)))),
                value("accommodation", c -> c.wantsSharedAccommodation(true)),
                value("internal note", c -> c.internalNote(RegistrationNote.ofNullable("late"))),
                value("ORIS note", c -> c.orisNote(RegistrationNote.ofNullable("late"))));
    }

    private static Arguments value(String name, UnaryOperator<EventEditRegistrationCommandBuilder> change) {
        return argumentSet(name, change);
    }

    @ParameterizedTest
    @MethodSource("editedValues")
    @DisplayName("changes with each value of the form")
    void changesWithEachValue(UnaryOperator<EventEditRegistrationCommandBuilder> change) {
        register(member, new TransportChoice.NoTransport());
        String before = fingerprint();

        edit(change.apply(change()).build());

        assertThat(fingerprint()).isNotEqualTo(before);
    }

    @Test
    @DisplayName("is the same again when the values return")
    void sameValuesGiveTheSameFingerprint() {
        register(member, new TransportChoice.NoTransport());
        String before = fingerprint();

        edit(change().internalNote(RegistrationNote.ofNullable("late")).build());
        edit(unchanged());

        assertThat(fingerprint()).isEqualTo(before);
    }

    @Test
    @DisplayName("changes when a car is offered, changed or cancelled outside of the form")
    void changesWithTheCarOfTheMember() {
        register(member, new TransportChoice.NoTransport());
        String withoutCar = fingerprint();

        Car car = event.offerCar(member.toUserId(), new CarSeats(3), null);
        String offered = fingerprint();
        event.changeCar(car.id(), new CarSeats(4), null);
        String changed = fingerprint();
        event.cancelCar(car.id());

        assertThat(List.of(withoutCar, offered, changed)).doesNotHaveDuplicates();
        assertThat(fingerprint()).isEqualTo(withoutCar);
    }

    @Test
    @DisplayName("does not change with other registrations, their cars, or seating and unseating in a car")
    void ignoresOthersAndSeating() {
        register(member, new TransportChoice.WantsTransport());
        String before = fingerprint();

        register(other, new TransportChoice.NoTransport());
        Car car = event.offerCar(other.toUserId(), new CarSeats(2), null);
        event.seatPassenger(car.id(), member);
        assertThat(fingerprint()).as("seated").isEqualTo(before);

        event.unseatPassenger(car.id(), member);
        assertThat(fingerprint()).as("unseated").isEqualTo(before);

        event.seatPassenger(car.id(), member);
        event.cancelCar(car.id());
        assertThat(fingerprint()).as("car cancelled").isEqualTo(before);

        event.unregisterMember(new Event.UnregisterMember(other, other.toUserId(), null));
        assertThat(fingerprint()).as("other unregistered").isEqualTo(before);
    }

    @Test
    @DisplayName("does not change with an excuse, its withdrawal or presence")
    void ignoresExcuseAndPresence() {
        register(member, new TransportChoice.WantsTransport());
        String before = fingerprint();

        event.excuseRegistration(member, ExcuseReason.of("ill"), EVENT_DATE);
        assertThat(fingerprint()).as("excused").isEqualTo(before);

        event.withdrawExcuse(member, EVENT_DATE);
        assertThat(fingerprint()).as("excuse withdrawn").isEqualTo(before);

        event.markPresence(member, true, EVENT_DATE);
        assertThat(fingerprint()).as("present").isEqualTo(before);
    }

    @Test
    @DisplayName("does not change when the event stops offering transport or accommodation")
    void ignoresTheEventSettings() {
        register(member, new TransportChoice.WantsTransport());
        edit(change().transport(new TransportChoice.WantsTransport()).wantsSharedAccommodation(true).build());
        String before = fingerprint();

        event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                .transportOffer(TransportOffer.none()).sharedAccommodationEnabled(false).build());

        assertThat(fingerprint()).isEqualTo(before);
    }

    @Test
    @DisplayName("there is none for a member who is not registered")
    void noneWithoutRegistration() {
        assertThat(RegistrationFormValues.of(event, member)).isEmpty();
    }
}
