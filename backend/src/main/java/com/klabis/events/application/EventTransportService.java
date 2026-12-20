package com.klabis.events.application;

import com.klabis.events.EventId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportSeating;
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
class EventTransportService implements EventTransportPort {

    private final EventManagementPort eventManagement;

    EventTransportService(EventManagementPort eventManagement) {
        this.eventManagement = eventManagement;
    }

    @Override
    public TransportOverview getTransportOverview(@NonNull EventId eventId) {
        Event event = eventManagement.getEvent(eventId, false);
        if (event.getTransportOffer().mode() == TransportMode.NONE) {
            throw new EventNotFoundException(eventId);
        }

        TransportSeating seating = event.transportSeating();
        Map<UUID, EventRegistration> registrationsById = event.getRegistrations().stream()
                .collect(Collectors.toMap(EventRegistration::id, Function.identity()));
        List<EventRegistration> members = seating.registrationIds().stream().map(registrationsById::get).toList();
        return new TransportOverview(event, seating, members);
    }
}
