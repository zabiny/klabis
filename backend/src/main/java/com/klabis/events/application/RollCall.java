package com.klabis.events.application;

import com.klabis.events.EventId;
import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.util.List;

public record RollCall(EventId eventId, List<Row> rows) {

    public record Row(MemberId memberId, String firstName, String lastName, @Nullable String telephone,
                      boolean present) {
    }
}
