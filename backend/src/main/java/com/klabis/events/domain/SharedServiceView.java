package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Read view of a shared service (transport, accommodation) an event offers to its registered members. Derived from
 * the registrations, never persisted.
 *
 * @param <H> what the service tells a member before they ask for it
 */
public sealed interface SharedServiceView<H> permits TransportSeating, AccommodationAllocation {

    /**
     * Whether the event offers the service now; a view that is not offered has no requesters.
     */
    boolean offered();

    /**
     * Registered, not excused members who asked for the service, in the order of their requests, each with its status.
     */
    List<Requester> requesters();

    /**
     * Status as shown next to the member's choice, present only while it means something.
     */
    Optional<AllocationStatus> shownStatusOf(EventRegistration registration);

    /**
     * Prospective hint for a registration, or for a not yet existing one when {@code null}; empty when excused.
     */
    Optional<H> hintFor(@Nullable EventRegistration registration);

    ServiceTotals totals();

    @ValueObject
    record Requester(EventRegistration registration, AllocationStatus status) {
    }
}
