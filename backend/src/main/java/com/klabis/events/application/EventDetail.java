package com.klabis.events.application;

import com.klabis.events.domain.Event;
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
    public record SharedServicesSummary(@Nullable ServiceSummary sharedTransport,
                                        @Nullable ServiceSummary sharedAccommodation) {
    }

    /**
     * @param count              places taken; all non-excused requests when there is no capacity
     * @param capacity           number of places; {@code null} when unlimited
     * @param substitutesWaiting members waiting behind a full capacity; 0 without a capacity
     * @param interested         registered, not excused members who asked for the service, whatever their status
     * @param free               places still free; {@code null} when unlimited
     * @param missing            requests exceeding all places, never below 0; 0 when unlimited
     */
    public record ServiceSummary(int count, @Nullable Integer capacity, int substitutesWaiting, int interested,
                                 @Nullable Integer free, int missing) {
    }
}
