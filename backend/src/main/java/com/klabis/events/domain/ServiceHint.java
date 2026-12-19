package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Prospective outcome of asking for a shared service now: the places still free (zero when full) and the
 * {@link AllocationStatus} the request would get. Shared by every service (transport, accommodation).
 */
@ValueObject
public record ServiceHint(int freePlaces, AllocationStatus status) {
}
