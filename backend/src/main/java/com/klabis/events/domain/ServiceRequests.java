package com.klabis.events.domain;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Registrations that asked for a shared service.
 */
final class ServiceRequests {

    private ServiceRequests() {
    }

    static List<EventRegistration> inOrder(List<UUID> registrationIds, Collection<EventRegistration> registrations) {
        Map<UUID, EventRegistration> byId = registrations.stream()
                .collect(Collectors.toMap(EventRegistration::id, Function.identity()));
        return registrationIds.stream().map(byId::get).toList();
    }
}
