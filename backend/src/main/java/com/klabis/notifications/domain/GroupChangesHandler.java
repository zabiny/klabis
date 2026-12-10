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

    public List<GroupChangeNotification> onInvitationAccepted(UUID group, String groupName, MemberId invitee,
                                                              Set<MemberId> owners, Instant occurredAt) {
        return owners.stream()
                .map(owner -> new GroupChangeNotification(owner.toUserId(), occurredAt, Change.INVITATION_ACCEPTED,
                        group, groupName, invitee, null))
                .toList();
    }

    /**
     * The inviter hears about the rejection even after they stopped being an owner.
     */
    public List<GroupChangeNotification> onInvitationRejected(UUID group, String groupName, MemberId invitee,
                                                              MemberId invitedBy, @Nullable String reason,
                                                              Set<MemberId> owners, Instant occurredAt) {
        Set<MemberId> recipients = new LinkedHashSet<>(owners);
        recipients.add(invitedBy);
        return recipients.stream()
                .map(recipient -> new GroupChangeNotification(recipient.toUserId(), occurredAt,
                        Change.INVITATION_REJECTED, group, groupName, invitee, reason))
                .toList();
    }

    /**
     * The removed member hears about it too, even though they can no longer open the group.
     */
    public List<GroupChangeNotification> onMemberRemoved(UUID group, String groupName, MemberId member,
                                                         @Nullable MemberId actor, @Nullable String reason,
                                                         Set<MemberId> owners, Instant occurredAt) {
        Set<MemberId> recipients = new LinkedHashSet<>(owners);
        recipients.add(member);
        return recipientsExcept(recipients, actor).stream()
                .map(recipient -> new GroupChangeNotification(recipient.toUserId(), occurredAt,
                        Change.MEMBER_REMOVED, group, groupName, member, reason))
                .toList();
    }

    public List<GroupChangeNotification> onMemberLeft(UUID group, String groupName, MemberId member,
                                                      @Nullable String reason, Set<MemberId> owners,
                                                      Instant occurredAt) {
        return owners.stream()
                .map(owner -> new GroupChangeNotification(owner.toUserId(), occurredAt, Change.MEMBER_LEFT, group,
                        groupName, member, reason))
                .toList();
    }

    /**
     * Only the affected person hears about it, and not when they did it themselves.
     */
    public List<GroupChangeNotification> onOwnerPromoted(UUID group, String groupName, MemberId member,
                                                         @Nullable MemberId actor, Instant occurredAt) {
        return affectedPersonExceptActor(Change.OWNER_PROMOTED, group, groupName, member, actor, occurredAt);
    }

    public List<GroupChangeNotification> onOwnerReturnedToMembers(UUID group, String groupName, MemberId member,
                                                                  @Nullable MemberId actor, Instant occurredAt) {
        return affectedPersonExceptActor(Change.OWNER_RETURNED_TO_MEMBERS, group, groupName, member, actor,
                occurredAt);
    }

    /**
     * The notified person is also stored as the member: the change concerns the whole group, not one member.
     */
    public List<GroupChangeNotification> onGroupDeleted(UUID group, String groupName, @Nullable MemberId actor,
                                                        Set<MemberId> owners, Set<MemberId> members,
                                                        Instant occurredAt) {
        Set<MemberId> recipients = new LinkedHashSet<>(owners);
        recipients.addAll(members);
        return recipientsExcept(recipients, actor).stream()
                .map(recipient -> new GroupChangeNotification(recipient.toUserId(), occurredAt,
                        Change.GROUP_DELETED, group, groupName, recipient, null))
                .toList();
    }

    private static List<GroupChangeNotification> affectedPersonExceptActor(Change change, UUID group,
                                                                           String groupName, MemberId member,
                                                                           @Nullable MemberId actor,
                                                                           Instant occurredAt) {
        return recipientsExcept(Set.of(member), actor).stream()
                .map(recipient -> new GroupChangeNotification(recipient.toUserId(), occurredAt, change, group,
                        groupName, member, null))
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
