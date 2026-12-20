package com.klabis.events.application;

import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.events.domain.CapacityAllocation;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.NonNull;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class EventAccommodationService implements EventAccommodationPort {

    private final EventManagementPort eventManagement;

    EventAccommodationService(EventManagementPort eventManagement) {
        this.eventManagement = eventManagement;
    }

    @Override
    public AccommodationOverview getAccommodationOverview(@NonNull EventId eventId, @NonNull UserId viewer) {
        Event event = eventManagement.getEvent(eventId, false);
        if (!event.isSharedAccommodationEnabled()) {
            throw new EventNotFoundException(eventId);
        }
        CapacityAllocation allocation = event.accommodationAllocation();
        Map<UUID, EventRegistration> byId = event.getRegistrations().stream()
                .collect(Collectors.toMap(EventRegistration::id, Function.identity()));
        List<EventRegistration> members = allocation.order().stream().map(byId::get).toList();
        return new AccommodationOverview(event, allocation, members);
    }
}
