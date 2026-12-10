package com.klabis.events.application;

import com.klabis.events.domain.ParticipationState;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public record RegisteredList(UUID eventId, String eventName, List<Row> rows) {

    public record Row(UUID eventId, UUID memberId, String firstName, String lastName, String registrationNumber,
                      @Nullable String category, @Nullable String siCardNumber, boolean wantsToRentSi,
                      ParticipationState participationState, @Nullable String excuseReason,
                      @Nullable String internalNote) {
    }
}
