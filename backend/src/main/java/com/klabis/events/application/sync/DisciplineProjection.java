package com.klabis.events.application.sync;

import com.klabis.sync.domain.SyncEntityType;
import com.klabis.sync.domain.SyncProjection;

/**
 * The ORIS-owned fields of a {@code Discipline}: {@code code} and
 * {@code name}, the only fields a {@code Discipline} has. There is no Klabis-owned field to omit and no
 * write-time-only value to smuggle through a {@code @JsonIgnore} component — a
 * discipline carries no local identity of its own beyond its generated
 * {@code DisciplineId}, and the ORIS pairing lives entirely in the {@code sync}
 * module's {@code SyncRecord}.
 */
public record DisciplineProjection(
        String code,
        String name
) implements SyncProjection {

    @Override
    public SyncEntityType entityType() {
        return SyncEntityType.DISCIPLINE;
    }
}
