package com.klabis.events.application;

import com.klabis.events.domain.CarId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.TransportSeating;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * @param members              registered, not excused members who want transport, in the order of their requests
 * @param canOfferCar          the viewer may offer a car now
 * @param manageableCars       cars the viewer may change or cancel now
 * @param seatOptions          members the viewer may seat now, per car with a free seat; cars without option are absent
 * @param unseatablePassengers members (their ids) the viewer may take out of their car now
 */
public record TransportOverview(Event event, TransportSeating seating, List<EventRegistration> members,
                                boolean canOfferCar, Set<CarId> manageableCars,
                                Map<CarId, List<SeatOption>> seatOptions, Set<UUID> unseatablePassengers) {

    public TransportOverview(Event event, TransportSeating seating, List<EventRegistration> members) {
        this(event, seating, members, false, Set.of());
    }

    public TransportOverview(Event event, TransportSeating seating, List<EventRegistration> members,
                             boolean canOfferCar, Set<CarId> manageableCars) {
        this(event, seating, members, canOfferCar, manageableCars, Map.of(), Set.of());
    }

    /**
     * @param name display name of the member, offered as the prompt of the option
     */
    public record SeatOption(UUID memberId, String name) {
    }
}
