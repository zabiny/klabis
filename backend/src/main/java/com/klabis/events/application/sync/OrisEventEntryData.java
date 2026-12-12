package com.klabis.events.application.sync;

import io.soabase.recordbuilder.core.RecordBuilder;

import java.time.Instant;

/**
 * One ORIS entry as the ORIS reader hands it over: raw values, no Klabis rules applied yet.
 */
@RecordBuilder
public record OrisEventEntryData(
        String categoryOrisId,
        Integer siCard,
        boolean rentSi,
        String note,
        Instant registeredAt
) {
}
