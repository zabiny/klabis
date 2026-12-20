package com.klabis.events.application;

import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.TransportSeating;

import java.util.List;

/**
 * @param members registered, not excused members who want transport, in the order of their requests
 */
public record TransportOverview(Event event, TransportSeating seating, List<EventRegistration> members) {
}
