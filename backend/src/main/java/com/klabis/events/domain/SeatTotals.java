package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Seat totals of an event's transport. With an unlimited bus {@code seats}, {@code free} and {@code missing}
 * are 0 and {@code unlimited} is set; {@code taken} then counts all members who want transport.
 *
 * @param seats              seats offered
 * @param taken              members with a seat
 * @param free               seats offered minus seats taken
 * @param missing            members who want transport minus all seats, never below 0
 * @param substitutesWaiting members waiting as bus substitutes
 */
@ValueObject
public record SeatTotals(int seats, int taken, int free, int missing, int substitutesWaiting, boolean unlimited) {
}
