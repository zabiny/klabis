package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

public class GroupChangeNotification extends Notification {

    public static final NotificationType TYPE = new NotificationType("group-changes");

    public enum Change {
        INVITATION_CANCELLED,
        INVITATION_CANCELLED_AUTOMATICALLY,
        INVITATION_ACCEPTED,
        INVITATION_REJECTED,
        MEMBER_REMOVED,
        MEMBER_LEFT,
        OWNER_PROMOTED,
        OWNER_RETURNED_TO_MEMBERS,
        GROUP_DELETED
    }

    private final Change change;
    private final UUID group;
    private final String groupName;
    private final @Nullable MemberId member;
    private final @Nullable String reason;

    GroupChangeNotification(UserId recipient, Instant occurredAt, Change change, UUID group, String groupName,
                                @Nullable MemberId member, @Nullable String reason) {
        super(recipient, recipient, occurredAt);
        this.change = change;
        this.group = group;
        this.groupName = groupName;
        this.member = member;
        this.reason = reason;
    }

    private GroupChangeNotification(NewNotificationData common, GroupChangeNotification source) {
        super(common);
        this.change = source.change;
        this.group = source.group;
        this.groupName = source.groupName;
        this.member = source.member;
        this.reason = source.reason;
    }

    public GroupChangeNotification(NotificationData data, Change change, UUID group, String groupName,
                                       @Nullable MemberId member, @Nullable String reason) {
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
    protected GroupChangeNotification copyWith(NewNotificationData common) {
        return new GroupChangeNotification(common, this);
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

    public @Nullable MemberId getMember() {
        return member;
    }

    public @Nullable String getReason() {
        return reason;
    }
}
