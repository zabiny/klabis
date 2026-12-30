package com.klabis.events.application;

import com.klabis.events.domain.Event;
import com.klabis.events.domain.ServiceTotals;
import org.jspecify.annotations.Nullable;

/**
 * An event together with what the viewer may additionally see on its detail.
 *
 * @param sharedServicesSummary per-offer tallies; {@code null} when the viewer may not read the event's
 *                              registrations, the event is not ACTIVE, or no offer is enabled
 */
public record EventDetail(Event event, @Nullable SharedServicesSummary sharedServicesSummary) {

    /**
     * Each tally is present only when its offer is enabled on the event.
     */
    public record SharedServicesSummary(@Nullable ServiceTotals sharedTransport,
                                        @Nullable ServiceTotals sharedAccommodation) {
    }
}
