package com.klabis.events.application;

import com.klabis.events.EventId;
import com.klabis.events.domain.ParticipationState;
import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.util.List;

public record RegisteredList(EventId eventId, String eventName, List<Row> rows) {

    public record Row(EventId eventId, MemberId memberId, String firstName, String lastName, String registrationNumber,
                      @Nullable String category, @Nullable String siCardNumber, boolean wantsToRentSi,
                      ParticipationState participationState, @Nullable String excuseReason,
                      @Nullable String internalNote) {
    }
}
