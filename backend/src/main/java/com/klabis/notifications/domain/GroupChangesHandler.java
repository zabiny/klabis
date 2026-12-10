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
     * @param actor null for the automatic cancellation (the invitee was deactivated); it excludes nobody and carries no reason, because the system reason is not for the owners
     */
    public List<GroupChangeNotification> onInvitationCancelled(UUID group, String groupName, MemberId invitee,
                                                               @Nullable MemberId actor, @Nullable String reason,
                                                               Set<MemberId> owners, Instant occurredAt) {
        Change change = actor == null ? Change.INVITATION_CANCELLED_AUTOMATICALLY : Change.INVITATION_CANCELLED;
        return notifyAll(recipientsExcept(owners, actor), occurredAt, change, group, groupName, invitee,
                actor == null ? null : reason);
    }

    public List<GroupChangeNotification> onInvitationAccepted(UUID group, String groupName, MemberId invitee,
                                                              Set<MemberId> owners, Instant occurredAt) {
        return notifyAll(owners, occurredAt, Change.INVITATION_ACCEPTED, group, groupName, invitee, null);
    }

    /**
     * The inviter hears about the rejection even after they stopped being an owner.
     */
    public List<GroupChangeNotification> onInvitationRejected(UUID group, String groupName, MemberId invitee,
                                                              MemberId invitedBy, @Nullable String reason,
                                                              Set<MemberId> owners, Instant occurredAt) {
        Set<MemberId> recipients = new LinkedHashSet<>(owners);
        recipients.add(invitedBy);
        return notifyAll(recipients, occurredAt, Change.INVITATION_REJECTED, group, groupName, invitee, reason);
    }

    /**
     * The removed member hears about it too, even though they can no longer open the group.
     */
    public List<GroupChangeNotification> onMemberRemoved(UUID group, String groupName, MemberId member,
                                                         @Nullable MemberId actor, @Nullable String reason,
                                                         Set<MemberId> owners, Instant occurredAt) {
        Set<MemberId> recipients = new LinkedHashSet<>(owners);
        recipients.add(member);
        return notifyAll(recipientsExcept(recipients, actor), occurredAt, Change.MEMBER_REMOVED, group, groupName,
                member, reason);
    }

    public List<GroupChangeNotification> onMemberLeft(UUID group, String groupName, MemberId member,
                                                      @Nullable String reason, Set<MemberId> owners,
                                                      Instant occurredAt) {
        return notifyAll(owners, occurredAt, Change.MEMBER_LEFT, group, groupName, member, reason);
    }

    /**
     * Only the affected person hears about it, and not when they did it themselves.
     */
    public List<GroupChangeNotification> onOwnerPromoted(UUID group, String groupName, MemberId member,
                                                         @Nullable MemberId actor, Instant occurredAt) {
        return notifyAll(recipientsExcept(Set.of(member), actor), occurredAt, Change.OWNER_PROMOTED, group,
                groupName, member, null);
    }

    public List<GroupChangeNotification> onOwnerReturnedToMembers(UUID group, String groupName, MemberId member,
                                                                  @Nullable MemberId actor, Instant occurredAt) {
        return notifyAll(recipientsExcept(Set.of(member), actor), occurredAt, Change.OWNER_RETURNED_TO_MEMBERS,
                group, groupName, member, null);
    }

    /**
     * The change concerns the whole group, not one member, so no member is attached.
     */
    public List<GroupChangeNotification> onGroupDeleted(UUID group, String groupName, @Nullable MemberId actor,
                                                        Set<MemberId> owners, Set<MemberId> members,
                                                        Instant occurredAt) {
        Set<MemberId> recipients = new LinkedHashSet<>(owners);
        recipients.addAll(members);
        return notifyAll(recipientsExcept(recipients, actor), occurredAt, Change.GROUP_DELETED, group, groupName,
                null, null);
    }

    private static List<GroupChangeNotification> notifyAll(Set<MemberId> recipients, Instant occurredAt,
                                                           Change change, UUID group, String groupName,
                                                           @Nullable MemberId member, @Nullable String reason) {
        return recipients.stream()
                .map(recipient -> new GroupChangeNotification(recipient.toUserId(), occurredAt, change, group,
                        groupName, member, reason))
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
