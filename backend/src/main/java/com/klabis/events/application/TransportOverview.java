package com.klabis.events.application;

import com.klabis.events.domain.CarId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.TransportSeating;

import java.util.List;
import java.util.Set;

/**
 * @param members        registered, not excused members who want transport, in the order of their requests
 * @param canOfferCar    the viewer may offer a car now
 * @param manageableCars cars the viewer may change or cancel now
 */
public record TransportOverview(Event event, TransportSeating seating, List<EventRegistration> members,
                                boolean canOfferCar, Set<CarId> manageableCars) {

    public TransportOverview(Event event, TransportSeating seating, List<EventRegistration> members) {
        this(event, seating, members, false, Set.of());
    }
}
