package com.klabis.groups.freegroup.domain;

import com.klabis.common.FixedApplicationClock;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Invitation lifecycle timestamps are business facts, so they follow the application time and a test can pin them
 * to a date far away from the real one.
 */
@DisplayName("Invitation application time")
@FixedApplicationClock("2020-05-15T10:00:00Z")
class InvitationApplicationTimeTest {

    private static final Instant PINNED_NOW = Instant.parse("2020-05-15T10:00:00Z");
    private static final MemberId OWNER = new MemberId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final MemberId INVITEE = new MemberId(UUID.fromString("33333333-3333-3333-3333-333333333333"));

    @Test
    @DisplayName("stamps createdAt of a pending invitation from the application clock")
    void stampsCreatedAtFromApplicationClock() {
        Invitation invitation = Invitation.createPending(OWNER, INVITEE);

        assertThat(invitation.getCreatedAt()).isEqualTo(PINNED_NOW);
        assertThat(invitation.getCancelledAt()).isEmpty();
    }

    @Test
    @DisplayName("stamps cancelledAt from the application clock")
    void stampsCancelledAtFromApplicationClock() {
        Invitation invitation = Invitation.createPending(OWNER, INVITEE);

        invitation.cancel(OWNER, "no longer needed");

        assertThat(invitation.getCancelledAt()).contains(PINNED_NOW);
        assertThat(invitation.getCancelledBy()).contains(OWNER);
    }
}
