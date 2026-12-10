package com.klabis.notifications.domain;

import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GroupInvitationsHandler")
class GroupInvitationsHandlerTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    private final GroupInvitationsHandler handler = new GroupInvitationsHandler();
    private final MemberId invitee = new MemberId(UUID.randomUUID());
    private final MemberId owner = new MemberId(UUID.randomUUID());
    private final UUID group = UUID.randomUUID();

    @Test
    @DisplayName("new invitation notifies only the invitee, who is also the addressee")
    void createdNotifiesInvitee() {
        List<GroupInvitationNotification> notifications = handler.onInvitationCreated(group, "Štafety", invitee, NOW);

        assertThat(notifications).singleElement().satisfies(n -> {
            assertThat(n.getRecipient()).isEqualTo(invitee.toUserId());
            assertThat(n.addressee()).isEqualTo(invitee.toUserId());
            assertThat(n.getChange()).isEqualTo(GroupInvitationNotification.Change.CREATED);
            assertThat(n.getGroup()).isEqualTo(group);
            assertThat(n.getGroupName()).isEqualTo("Štafety");
            assertThat(n.getMember()).isEqualTo(invitee);
        });
    }

    @Test
    @DisplayName("manual cancellation notifies the invitee with the reason")
    void manualCancelNotifiesInvitee() {
        List<GroupInvitationNotification> notifications =
                handler.onInvitationCancelled(group, "Štafety", invitee, owner, "Změna plánů", NOW);

        assertThat(notifications).singleElement().satisfies(n -> {
            assertThat(n.getRecipient()).isEqualTo(invitee.toUserId());
            assertThat(n.addressee()).isEqualTo(invitee.toUserId());
            assertThat(n.getChange()).isEqualTo(GroupInvitationNotification.Change.CANCELLED);
            assertThat(n.getReason()).isEqualTo("Změna plánů");
        });
    }

    @Test
    @DisplayName("automatic cancellation notifies nobody, the invitee is deactivated")
    void automaticCancelNotifiesNobody() {
        assertThat(handler.onInvitationCancelled(group, "Štafety", invitee, null, "Member was deactivated", NOW))
                .isEmpty();
    }
}
