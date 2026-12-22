package com.klabis.notifications.domain;

import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.klabis.notifications.domain.GroupInvitationNotification.Change;

public class GroupInvitationsHandler implements NotificationTypeHandler<GroupInvitationNotification> {

    public List<GroupInvitationNotification> onInvitationCreated(UUID group, String groupName, MemberId invitee,
                                                                 Instant occurredAt) {
        return List.of(forInvitee(Change.CREATED, group, groupName, invitee, null, occurredAt));
    }

    /**
     * @param actor null for the automatic cancellation: the invitee was deactivated and is told nothing
     */
    public List<GroupInvitationNotification> onInvitationCancelled(UUID group, String groupName, MemberId invitee,
                                                                   @Nullable MemberId actor, @Nullable String reason,
                                                                   Instant occurredAt) {
        if (actor == null) {
            return List.of();
        }
        return List.of(forInvitee(Change.CANCELLED, group, groupName, invitee, reason, occurredAt));
    }

    public List<GroupInvitationNotification> onGroupDeleted(UUID group, String groupName,
                                                            Set<MemberId> pendingInvitees, Instant occurredAt) {
        return pendingInvitees.stream()
                .map(invitee -> forInvitee(Change.GROUP_DELETED, group, groupName, invitee, null, occurredAt))
                .toList();
    }

    private static GroupInvitationNotification forInvitee(Change change, UUID group, String groupName,
                                                          MemberId invitee, @Nullable String reason,
                                                          Instant occurredAt) {
        return new GroupInvitationNotification(invitee.toUserId(), occurredAt, change, group, groupName, invitee,
                reason);
    }

    @Override
    public NotificationType type() {
        return GroupInvitationNotification.TYPE;
    }

    @Override
    public String label() {
        return "Pozvánky do skupin";
    }

    @Override
    public int displayOrder() {
        return 30;
    }

    @Override
    public NotificationCategory category() {
        return NotificationCategory.GROUPS;
    }
}
