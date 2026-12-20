package com.klabis.events.application;

import com.klabis.events.EventId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.NonNull;

@PrimaryPort
public interface EventTransportPort {

    /**
     * Transport overview of an event that offers transport and is not in DRAFT; for anybody who may list the
     * registrations of the event.
     *
     * @throws EventNotFoundException when the event does not exist, is in DRAFT or offers no transport
     */
    TransportOverview getTransportOverview(@NonNull EventId eventId);
}
