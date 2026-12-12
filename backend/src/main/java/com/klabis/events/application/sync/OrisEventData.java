package com.klabis.events.application.sync;

import io.soabase.recordbuilder.core.RecordBuilder;

import java.time.LocalDate;
import java.util.List;

/**
 * An ORIS event as the ORIS reader hands it over: ORIS field values without any Klabis decision applied
 * (organizer fallback, base entry fee, event type, deadline validation are made in {@link EventSynchronization}).
 */
@RecordBuilder
public record OrisEventData(
        int orisId,
        String name,
        LocalDate date,
        String place,
        String websiteUrl,
        String organizer1Abbreviation,
        String organizer2Abbreviation,
        LocalDate entryDate1,
        LocalDate entryDate2,
        LocalDate entryDate3,
        Integer disciplineId,
        Integer levelId,
        String levelShortName,
        String levelName,
        String currency,
        List<EventClass> classes
) {

    public record EventClass(String id, String name, String fee) {
    }
}
