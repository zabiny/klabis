package com.klabis.common.timetravel;

import com.klabis.common.timetravel.domain.TimeOffset;
import org.jmolecules.event.annotation.DomainEvent;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Published after the application time was moved forward by time travel. The application clock already reads the
 * new day when this event is published.
 */
@DomainEvent
public record ApplicationTimeAdvanced(LocalDate newToday, TimeOffset offset) {

    public ApplicationTimeAdvanced {
        Objects.requireNonNull(newToday, "New today is required");
        Objects.requireNonNull(offset, "Offset is required");
    }
}
