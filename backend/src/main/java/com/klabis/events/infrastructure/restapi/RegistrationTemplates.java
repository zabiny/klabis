package com.klabis.events.infrastructure.restapi;

import com.klabis.common.ui.HalFormsCustomization;
import com.klabis.common.ui.HalFormsInlineOption;
import com.klabis.common.ui.HalFormsOptionsDef;
import com.klabis.common.users.UserId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.SharedServices;
import com.klabis.events.domain.SiPolicy;
import com.klabis.events.domain.SiUsage;
import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Which registration fields a template offers for this event, member, actor and place.
 *
 * @param write      for registerForEvent and editRegistration
 * @param unregister for unregisterFromEvent
 */
record RegistrationTemplates(HalFormsCustomization write, HalFormsCustomization unregister) {

    enum Place { REGISTRATION, MANAGEMENT_ROW }

    static RegistrationTemplates of(Event event, MemberId member, @Nullable UserId actor, Place place,
                                    boolean unregisterReasonRequired) {
        return new RegistrationTemplates(
                writeCustomization(event, member, actor, place),
                unregisterCustomization(unregisterReasonRequired));
    }

    static RegistrationTemplates forCurrentUser(Event event, MemberId member, Place place,
                                                boolean unregisterReasonRequired) {
        return of(event, member, EventAffordanceSupport.currentActor(), place, unregisterReasonRequired);
    }

    private static HalFormsCustomization writeCustomization(Event event, MemberId member, @Nullable UserId actor,
                                                            Place place) {
        SharedServices services = event.sharedServices();
        SiPolicy siPolicy = event.getSiPolicy();
        boolean carOfferChangeable = place == Place.REGISTRATION && event.isCarOfferChangeable(member, actor);
        // A car offer the actor may not change stays visible and is sent back unchanged.
        // A new registration keeps the car too, but still has a transport choice to make.
        boolean carKept = !carOfferChangeable
                && event.findRegistration(member).isPresent()
                && services.transport().carDrivenBy(member.toUserId()).isPresent();
        List<String> transportChoices = carOfferChangeable
                ? List.of("NONE", "WANTS_TRANSPORT", "OFFERS_CAR") : List.of("NONE", "WANTS_TRANSPORT");

        HalFormsCustomization customization = HalFormsCustomization.options(Map.of(
                        "categoryId", new HalFormsOptionsDef.Inline(categoryOptions(event)),
                        "transportChoice", HalFormsOptionsDef.values(transportChoices)))
                .hideUnless(!event.getCategories().isEmpty(), "categoryId")
                .hideUnless(services.transport().offered(), "transportChoice")
                .hideUnless(carOfferChangeable || carKept, "offeredCarSeats")
                .hideUnless(services.accommodation().offered(), "accommodationChoice")
                .hideUnless(siPolicy.rentalAllowed(), "wantsToRentSi")
                .hideUnless(siPolicy.usage() != SiUsage.NOT_USED, "siCardNumber")
                // "Required unless renting" depends on the same form, so only the client can express it.
                .requireIf(siPolicy.usage() == SiUsage.REQUIRED && !siPolicy.rentalAllowed(), "siCardNumber");
        return carKept ? customization.readOnly("transportChoice", "offeredCarSeats") : customization;
    }

    private static HalFormsCustomization unregisterCustomization(boolean reasonRequired) {
        return HalFormsCustomization.none()
                .hideUnless(reasonRequired, "reason")
                .requireIf(reasonRequired, "reason")
                .withDeleteBody();
    }

    private static List<HalFormsInlineOption> categoryOptions(Event event) {
        return event.getCategories().stream()
                .map(category -> new HalFormsInlineOption(category.id().toString(), category.name()))
                .toList();
    }
}
