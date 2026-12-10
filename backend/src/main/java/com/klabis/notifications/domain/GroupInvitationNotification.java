package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

public class GroupInvitationNotification extends Notification {

    public static final NotificationType TYPE = new NotificationType("group-invitations");

    public enum Change {
        CREATED,
        CANCELLED,
        GROUP_DELETED
    }

    private final Change change;
    private final UUID group;
    private final String groupName;
    private final MemberId member;
    private final @Nullable String reason;

    GroupInvitationNotification(UserId recipient, Instant occurredAt, Change change, UUID group, String groupName,
                                MemberId member, @Nullable String reason) {
        super(recipient, recipient, occurredAt);
        this.change = change;
        this.group = group;
        this.groupName = groupName;
        this.member = member;
        this.reason = reason;
    }

    private GroupInvitationNotification(NewNotificationData common, GroupInvitationNotification source) {
        super(common);
        this.change = source.change;
        this.group = source.group;
        this.groupName = source.groupName;
        this.member = source.member;
        this.reason = source.reason;
    }

    public GroupInvitationNotification(NotificationData data, Change change, UUID group, String groupName,
                                       MemberId member, @Nullable String reason) {
        super(data);
        this.change = change;
        this.group = group;
        this.groupName = groupName;
        this.member = member;
        this.reason = reason;
    }

    @Override
    public NotificationType getType() {
        return TYPE;
    }

    @Override
    protected GroupInvitationNotification copyWith(NewNotificationData common) {
        return new GroupInvitationNotification(common, this);
    }

    public Change getChange() {
        return change;
    }

    public UUID getGroup() {
        return group;
    }

    public String getGroupName() {
        return groupName;
    }

    public MemberId getMember() {
        return member;
    }

    public @Nullable String getReason() {
        return reason;
    }
}
