package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;

import java.util.List;

/**
 * Read view of a shared service (transport, accommodation) an event offers to its registered members. Derived from
 * the registrations, never persisted; without an offer it has no requesters.
 */
public sealed interface SharedServiceView permits TransportSeating, AccommodationAllocation {

    /**
     * Registered, not excused members who asked for the service, in the order of their requests, each with its status.
     */
    List<Requester> requesters();

    ServiceTotals totals();

    @ValueObject
    record Requester(EventRegistration registration, AllocationStatus status) {
    }
}
