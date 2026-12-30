package com.klabis.events.application;

import com.klabis.events.EventId;
import com.klabis.events.domain.Event;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.NonNull;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class EventAccommodationService implements EventAccommodationPort {

    private final EventManagementPort eventManagement;

    EventAccommodationService(EventManagementPort eventManagement) {
        this.eventManagement = eventManagement;
    }

    @Override
    public AccommodationOverview getAccommodationOverview(@NonNull EventId eventId) {
        Event event = eventManagement.getEvent(eventId, false);
        if (!event.isSharedAccommodationEnabled()) {
            throw new EventNotFoundException(eventId);
        }
        return new AccommodationOverview(event, event.accommodationAllocation());
    }
}
