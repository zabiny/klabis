package com.klabis.events.application;

import com.klabis.events.domain.AccommodationAllocation;
import com.klabis.events.domain.Event;

public record AccommodationOverview(Event event, AccommodationAllocation allocation) {
}
