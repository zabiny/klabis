package com.klabis.events.application;

import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public record RollCall(UUID eventId, List<Row> rows) {

    public record Row(MemberId memberId, String firstName, String lastName, @Nullable String telephone,
                      boolean present) {
    }
}
