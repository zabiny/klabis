package com.klabis.notifications.domain;

import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.klabis.notifications.domain.GroupChangeNotification.Change;

public class GroupChangesHandler implements NotificationTypeHandler<GroupChangeNotification> {

    /**
     * @param actor null for the automatic cancellation (the invitee was deactivated); it excludes nobody
     */
    public List<GroupChangeNotification> onInvitationCancelled(UUID group, String groupName, MemberId invitee,
                                                               @Nullable MemberId actor, @Nullable String reason,
                                                               Set<MemberId> owners, Instant occurredAt) {
        Change change = actor == null ? Change.INVITATION_CANCELLED_AUTOMATICALLY : Change.INVITATION_CANCELLED;
        return recipientsExcept(owners, actor).stream()
                .map(owner -> new GroupChangeNotification(owner.toUserId(), occurredAt, change, group, groupName,
                        invitee, reason))
                .toList();
    }

    private static Set<MemberId> recipientsExcept(Set<MemberId> recipients, @Nullable MemberId actor) {
        Set<MemberId> result = new LinkedHashSet<>(recipients);
        result.remove(actor);
        return result;
    }

    @Override
    public NotificationType type() {
        return GroupChangeNotification.TYPE;
    }

    @Override
    public String label() {
        return "Změny ve skupinách";
    }

    @Override
    public int displayOrder() {
        return 40;
    }

    @Override
    public ChannelDefaults defaults() {
        return new ChannelDefaults(true, false);
    }
}
