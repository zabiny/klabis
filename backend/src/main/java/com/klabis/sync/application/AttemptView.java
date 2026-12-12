package com.klabis.sync.application;

import com.klabis.sync.domain.SyncAttempt;
import com.klabis.sync.domain.SyncTarget;
import org.jspecify.annotations.Nullable;

/**
 * An attempt together with what it belongs to — the attempt alone does not know which entity it
 * is about. {@code performedBy} is the username of the acting user, absent for automatic attempts and
 * when the acting user cannot be resolved.
 */
public record AttemptView(SyncAttempt attempt, SyncTarget target, String externalId, @Nullable String performedBy) {

    AttemptView withPerformedBy(@Nullable String performedBy) {
        return new AttemptView(attempt, target, externalId, performedBy);
    }
}
