package com.klabis.events.domain;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Registrations that asked for a shared service.
 */
final class ServiceRequests {

    private ServiceRequests() {
    }

    /**
     * Requests to allocate: of the registrations that asked for the service and are not excused.
     */
    static List<CapacityAllocation.Entry> of(
            Collection<EventRegistration> registrations,
            Function<EventRegistration, Optional<? extends ServiceRequest>> requestOf) {
        return registrations.stream()
                .filter(registration -> !registration.isExcused())
                .flatMap(registration -> requestOf.apply(registration)
                        .map(request -> new CapacityAllocation.Entry(
                                registration.id(), registration.registeredAt(), request))
                        .stream())
                .toList();
    }

    static List<EventRegistration> inOrder(List<UUID> registrationIds, Collection<EventRegistration> registrations) {
        Map<UUID, EventRegistration> byId = registrations.stream()
                .collect(Collectors.toMap(EventRegistration::id, Function.identity()));
        return registrationIds.stream().map(byId::get).toList();
    }
}
