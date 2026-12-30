package com.klabis.events.application;

import com.klabis.events.domain.AccommodationAllocation;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;

import java.util.List;

/**
 * @param members    registered, not excused members who asked for accommodation, in bed order
 * @param allocation bed status of every member in {@code members}
 */
public record AccommodationOverview(Event event, AccommodationAllocation allocation, List<EventRegistration> members) {
}
