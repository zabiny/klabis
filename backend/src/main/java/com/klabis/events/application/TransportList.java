package com.klabis.events.application;

import com.klabis.events.EventId;
import org.jspecify.annotations.Nullable;

import java.util.List;

public record TransportList(EventId eventId, String eventName, List<Row> rows) {

    public enum Group {
        CAR, BUS, NOT_SEATED
    }

    /**
     * People with a place: drivers, car passengers and members with a bus seat.
     */
    public int count() {
        return (int) rows.stream().filter(row -> row.group() != Group.NOT_SEATED && !row.substitute()).count();
    }

    /**
     * @param driverName name of the driver of the car, for rows of the {@link Group#CAR} group; the driver's own row
     *                   carries their own name
     */
    public record Row(String firstName, String lastName, @Nullable String telephone, boolean substitute, Group group,
                      @Nullable String driverName) {
    }
}
