package com.klabis.events.application;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public record TransportList(UUID eventId, String eventName, List<Row> rows) {

    public int count() {
        return rows.size();
    }

    public record Row(String firstName, String lastName, @Nullable String telephone) {
    }
}
