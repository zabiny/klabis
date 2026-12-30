package com.klabis.events.infrastructure.restapi;

import com.klabis.common.ui.HalFormsCustomization;
import com.klabis.common.ui.HalFormsInlineOption;
import com.klabis.common.ui.HalFormsOptionsDef;
import com.klabis.common.users.UserId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.domain.CarSeats;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.events.domain.SiPolicy;
import com.klabis.events.domain.SiUsage;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.infrastructure.restapi.RegistrationTemplates.Place;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.klabis.events.infrastructure.restapi.RegistrationTemplates.Place.MANAGEMENT_ROW;
import static com.klabis.events.infrastructure.restapi.RegistrationTemplates.Place.REGISTRATION;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Registration templates")
class RegistrationTemplatesTest {

    private final MemberId member = new MemberId(UUID.randomUUID());
    private final UserId self = member.toUserId();
    private final UserId someoneElse = UserId.newId();

    private static EventTestDataBuilder anEvent() {
        return EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(30));
    }

    private static Event eventWith(TransportMode mode) {
        return anEvent().withTransportMode(mode).buildPublished();
    }

    private Event eventWithCarOfMember(TransportMode mode) {
        Event event = anEvent().withTransportMode(mode)
                .addRegistration(registrationOfMember())
                .buildPublished();
        event.offerCar(self, new CarSeats(3), null);
        return event;
    }

    private EventRegistration registrationOfMember() {
        return EventTestDataBuilder.aRegistration(member, SiCardNumber.of("123456"));
    }

    private HalFormsCustomization write(Event event, UserId actor, Place place) {
        return RegistrationTemplates.of(event, member, actor, place, false).write();
    }

    private static List<String> transportChoices(HalFormsCustomization customization) {
        return ((HalFormsOptionsDef.Values) customization.options().get("transportChoice")).values();
    }

    @Nested
    @DisplayName("shared transport")
    class Transport {

        @Test
        @DisplayName("is hidden while the event offers no transport")
        void hiddenWithoutTransport() {
            assertThat(write(eventWith(TransportMode.NONE), self, REGISTRATION).hidden())
                    .contains("transportChoice", "offeredCarSeats");
        }

        @Test
        @DisplayName("offers no car in a mode without cars")
        void noCarInBusMode() {
            HalFormsCustomization write = write(eventWith(TransportMode.CLUB_BUS), self, REGISTRATION);

            assertThat(write.hidden()).contains("offeredCarSeats").doesNotContain("transportChoice");
            assertThat(write.readOnly()).isEmpty();
            assertThat(transportChoices(write)).containsExactly("NONE", "WANTS_TRANSPORT");
        }

        @ParameterizedTest
        @EnumSource(value = TransportMode.class, names = {"CARPOOL", "COMBINED"})
        @DisplayName("offers the car in the member's own registration in a mode with cars")
        void carInOwnRegistration(TransportMode mode) {
            HalFormsCustomization write = write(eventWith(mode), self, REGISTRATION);

            assertThat(write.hidden()).doesNotContain("transportChoice", "offeredCarSeats");
            assertThat(write.readOnly()).isEmpty();
            assertThat(transportChoices(write)).containsExactly("NONE", "WANTS_TRANSPORT", "OFFERS_CAR");
        }

        @Test
        @DisplayName("offers no car in somebody else's registration")
        void noCarForOthers() {
            HalFormsCustomization write = write(eventWith(TransportMode.CARPOOL), someoneElse, REGISTRATION);

            assertThat(write.hidden()).contains("offeredCarSeats").doesNotContain("transportChoice");
            assertThat(transportChoices(write)).containsExactly("NONE", "WANTS_TRANSPORT");
        }

        @Test
        @DisplayName("offers no car in the management table, not even in the own row")
        void noCarInTable() {
            HalFormsCustomization write = write(eventWith(TransportMode.CARPOOL), self, MANAGEMENT_ROW);

            assertThat(write.hidden()).contains("offeredCarSeats");
            assertThat(transportChoices(write)).containsExactly("NONE", "WANTS_TRANSPORT");
        }

        @Test
        @DisplayName("lets the driver change their own car offer")
        void driverChangesOwnCar() {
            HalFormsCustomization write = write(eventWithCarOfMember(TransportMode.CARPOOL), self, REGISTRATION);

            assertThat(write.hidden()).doesNotContain("transportChoice", "offeredCarSeats");
            assertThat(write.readOnly()).isEmpty();
            assertThat(transportChoices(write)).contains("OFFERS_CAR");
        }

        @Test
        @DisplayName("shows a driver's car offer read-only to somebody else")
        void driverReadOnlyForOthers() {
            HalFormsCustomization write =
                    write(eventWithCarOfMember(TransportMode.CARPOOL), someoneElse, REGISTRATION);

            assertThat(write.hidden()).doesNotContain("transportChoice", "offeredCarSeats");
            assertThat(write.readOnly()).containsExactlyInAnyOrder("transportChoice", "offeredCarSeats");
        }

        @Test
        @DisplayName("shows a driver's car offer read-only in the management table")
        void driverReadOnlyInTable() {
            HalFormsCustomization write = write(eventWithCarOfMember(TransportMode.COMBINED), self, MANAGEMENT_ROW);

            assertThat(write.hidden()).doesNotContain("transportChoice", "offeredCarSeats");
            assertThat(write.readOnly()).containsExactlyInAnyOrder("transportChoice", "offeredCarSeats");
        }

        @ParameterizedTest
        @EnumSource(Place.class)
        @DisplayName("offers somebody else a transport choice when registering a driver who is not registered")
        void driverNotRegisteredYet(Place place) {
            Event event = eventWith(TransportMode.CARPOOL);
            event.offerCar(self, new CarSeats(3), null);

            HalFormsCustomization write = write(event, someoneElse, place);

            assertThat(write.readOnly()).isEmpty();
            assertThat(write.hidden()).contains("offeredCarSeats").doesNotContain("transportChoice");
            assertThat(transportChoices(write)).containsExactly("NONE", "WANTS_TRANSPORT");
        }

        @Test
        @DisplayName("ignores a car the transport mode hides")
        void hiddenCar() {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withTransportMode(TransportMode.CLUB_BUS)
                    .addRegistration(registrationOfMember())
                    .withCars(List.of(new com.klabis.events.domain.Car(com.klabis.events.domain.CarId.newId(), self,
                            new CarSeats(3), null)))
                    .buildPublished();

            HalFormsCustomization write = write(event, someoneElse, REGISTRATION);

            assertThat(write.hidden()).contains("offeredCarSeats").doesNotContain("transportChoice");
            assertThat(write.readOnly()).isEmpty();
        }
    }

    @Nested
    @DisplayName("shared accommodation")
    class Accommodation {

        @Test
        @DisplayName("is hidden while the event offers none")
        void hiddenWithoutOffer() {
            assertThat(write(anEvent().buildPublished(), self, REGISTRATION).hidden())
                    .contains("accommodationChoice");
        }

        @Test
        @DisplayName("is offered in every place")
        void offered() {
            Event event = anEvent().withSharedAccommodationEnabled(true).buildPublished();

            assertThat(write(event, self, REGISTRATION).hidden()).doesNotContain("accommodationChoice");
            assertThat(write(event, someoneElse, MANAGEMENT_ROW).hidden()).doesNotContain("accommodationChoice");
        }
    }

    @Nested
    @DisplayName("SI card")
    class SiCard {

        private static Event eventWith(SiUsage usage, boolean rentalAllowed) {
            return anEvent().withSiPolicy(SiPolicy.of(usage, rentalAllowed)).buildPublished();
        }

        @ParameterizedTest
        @EnumSource(Place.class)
        @DisplayName("number and rental are hidden when the event does not use SI cards")
        void notUsed(Place place) {
            HalFormsCustomization write = write(eventWith(SiUsage.NOT_USED, true), self, place);

            assertThat(write.hidden()).contains("siCardNumber", "wantsToRentSi");
            assertThat(write.required()).isEmpty();
        }

        @ParameterizedTest
        @EnumSource(Place.class)
        @DisplayName("number is required when the SI card is required and rental is not allowed")
        void requiredWithoutRental(Place place) {
            HalFormsCustomization write = write(eventWith(SiUsage.REQUIRED, false), self, place);

            assertThat(write.required()).containsExactly("siCardNumber");
            assertThat(write.hidden()).contains("wantsToRentSi").doesNotContain("siCardNumber");
        }

        @ParameterizedTest
        @EnumSource(Place.class)
        @DisplayName("number is optional when the SI card can be rented")
        void optionalWithRental(Place place) {
            HalFormsCustomization write = write(eventWith(SiUsage.REQUIRED, true), self, place);

            assertThat(write.required()).isEmpty();
            assertThat(write.hidden()).doesNotContain("siCardNumber", "wantsToRentSi");
        }

        @ParameterizedTest
        @EnumSource(Place.class)
        @DisplayName("number is optional when the event does not require it")
        void optionalSiCard(Place place) {
            HalFormsCustomization write = write(eventWith(SiUsage.OPTIONAL, false), self, place);

            assertThat(write.required()).isEmpty();
            assertThat(write.hidden()).contains("wantsToRentSi").doesNotContain("siCardNumber");
        }
    }

    @Nested
    @DisplayName("category")
    class Category {

        @ParameterizedTest
        @EnumSource(Place.class)
        @DisplayName("is hidden when the event has no categories")
        void hiddenWithoutCategories(Place place) {
            assertThat(write(anEvent().buildPublished(), self, place).hidden()).contains("categoryId");
        }

        @ParameterizedTest
        @EnumSource(Place.class)
        @DisplayName("offers the event's categories")
        void offersCategories(Place place) {
            Event event = anEvent().withCategoryNames("M21", "W21").buildPublished();

            HalFormsCustomization write = write(event, self, place);

            assertThat(write.hidden()).doesNotContain("categoryId");
            assertThat(((HalFormsOptionsDef.Inline) write.options().get("categoryId")).values())
                    .extracting(HalFormsInlineOption::prompt)
                    .containsExactly("M21", "W21");
        }
    }

    @Nested
    @DisplayName("unregister reason")
    class UnregisterReason {

        private HalFormsCustomization unregister(boolean reasonRequired) {
            return RegistrationTemplates.of(anEvent().buildPublished(), member, someoneElse, REGISTRATION,
                    reasonRequired).unregister();
        }

        @Test
        @DisplayName("is present and required when the actor has to give one")
        void required() {
            HalFormsCustomization unregister = unregister(true);

            assertThat(unregister.hidden()).isEmpty();
            assertThat(unregister.required()).containsExactly("reason");
            assertThat(unregister.deleteBody()).isTrue();
        }

        @Test
        @DisplayName("is absent when not required, leaving a delete without properties")
        void absentWhenNotRequired() {
            HalFormsCustomization unregister = unregister(false);

            assertThat(unregister.hidden()).containsExactly("reason");
            assertThat(unregister.required()).isEmpty();
            assertThat(unregister.deleteBody()).isTrue();
        }
    }
}
