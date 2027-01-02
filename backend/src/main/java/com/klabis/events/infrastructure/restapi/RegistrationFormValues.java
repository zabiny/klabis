package com.klabis.events.infrastructure.restapi;

import com.klabis.common.mvc.etag.EntityTag;
import com.klabis.common.mvc.etag.Fingerprint;
import com.klabis.events.domain.Car;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.RegistrationNote;
import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * The values of a registration offered in its edit form, named as the fields of the edit request.
 * <p>
 * They are the stored choices, independent of what the event currently offers, and leave out what others may change
 * without the form being outdated: seating in a car, excuse and presence.
 */
record RegistrationFormValues(@Nullable String siCardNumber, boolean wantsToRentSi, @Nullable UUID categoryId,
                              String transportChoice, @Nullable Integer offeredCarSeats,
                              boolean accommodationChoice, @Nullable String internalNote,
                              @Nullable String orisNote) {

    /**
     * @return empty when the member is not registered
     */
    static Optional<RegistrationFormValues> of(Event event, MemberId memberId) {
        Optional<Car> offeredCar = event.getCars().stream()
                .filter(car -> car.isDrivenBy(memberId.toUserId()))
                .findFirst();
        return event.findRegistration(memberId).map(registration -> of(registration, offeredCar));
    }

    private static RegistrationFormValues of(EventRegistration registration, Optional<Car> offeredCar) {
        String transportChoice = offeredCar.isPresent() ? "OFFERS_CAR"
                : registration.wantsSharedTransport() ? "WANTS_TRANSPORT" : "NONE";
        return new RegistrationFormValues(
                registration.siCardNumber() != null ? registration.siCardNumber().value() : null,
                registration.wantsToRentSi(),
                registration.categoryId() != null ? registration.categoryId().value() : null,
                transportChoice,
                offeredCar.map(car -> car.seats().value()).orElse(null),
                registration.wantsSharedAccommodation(),
                RegistrationNote.textOrNull(registration.internalNote()),
                RegistrationNote.textOrNull(registration.orisNote()));
    }

    EntityTag entityTag() {
        return EntityTag.of(Fingerprint.of(this));
    }
}
