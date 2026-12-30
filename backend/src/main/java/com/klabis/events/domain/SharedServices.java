package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Views of all shared services of one event.
 */
@ValueObject
public record SharedServices(TransportSeating transport, AccommodationAllocation accommodation) {
}
