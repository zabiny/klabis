package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Totals of a shared service of an event (transport, accommodation).
 *
 * @param taken              members with a place
 * @param capacity           number of places; {@code null} when unlimited
 * @param substitutesWaiting members waiting as substitutes
 * @param interested         registered, not excused members who asked for the service, whatever their status
 * @param free               places still free; {@code null} when unlimited
 * @param missing            requests exceeding all places, never below 0; 0 when unlimited
 */
@ValueObject
public record ServiceTotals(int taken, @Nullable Integer capacity, int substitutesWaiting, int interested,
                            @Nullable Integer free, int missing) {
}
