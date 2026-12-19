package com.klabis.events.application;

import com.klabis.events.EventId;
import org.jspecify.annotations.Nullable;

import java.util.List;

public record TransportList(EventId eventId, String eventName, List<Row> rows) {

    public int count() {
        return (int) rows.stream().filter(row -> !row.substitute()).count();
    }

    public record Row(String firstName, String lastName, @Nullable String telephone, boolean substitute) {
    }
}
