package com.klabis.events.application;

import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.NonNull;

@PrimaryPort
public interface EventAccommodationPort {

    /**
     * Accommodation overview of an event that offers shared accommodation and is not in DRAFT; for anybody who
     * may list the registrations of the event.
     *
     * @throws EventNotFoundException when the event does not exist, is in DRAFT or offers no accommodation
     */
    AccommodationOverview getAccommodationOverview(@NonNull EventId eventId, @NonNull UserId viewer);
}
