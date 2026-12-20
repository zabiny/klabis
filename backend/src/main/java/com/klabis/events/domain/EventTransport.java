package com.klabis.events.domain;

import com.klabis.events.EventId;
import org.jmolecules.ddd.annotation.Entity;
import org.jmolecules.ddd.annotation.Identity;

import java.util.Collection;
import java.util.List;

/**
 * Transport of an {@link Event}: owns the transport offer. Identified by the owning event, as it is 1:1 with it; persisted in the event's own row.
 */
@Entity
class EventTransport {

    @Identity
    private final EventId eventId;
    private TransportOffer offer;

    EventTransport(EventId eventId, TransportOffer offer) {
        this.eventId = eventId;
        this.offer = offer;
    }

    TransportOffer offer() {
        return offer;
    }

    void changeOffer(TransportOffer offer) {
        this.offer = offer;
    }

    TransportSeating seating(Collection<EventRegistration> registrations) {
        if (offer.mode() == TransportMode.NONE) {
            return TransportSeating.empty();
        }
        List<CapacityAllocation.Entry> entries = registrations.stream()
                .filter(registration -> !registration.isExcused())
                .flatMap(registration -> registration.transportRequest()
                        .map(request -> new CapacityAllocation.Entry(registration.id(), registration.registeredAt(), request))
                        .stream())
                .toList();
        CapacityAllocation allocation = offer.hasBus()
                ? CapacityAllocation.of(offer.busCapacity(), entries)
                : CapacityAllocation.withoutPlaces(entries);
        return new TransportSeating(allocation, offer.hasBus());
    }
}
