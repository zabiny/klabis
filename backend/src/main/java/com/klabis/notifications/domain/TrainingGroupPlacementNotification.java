package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

public class TrainingGroupPlacementNotification extends Notification {

    public static final NotificationType TYPE = new NotificationType("training-group-placement");

    private final MemberId member;
    private final UUID group;
    private final String groupName;
    private final @Nullable UUID previousGroup;
    private final @Nullable String previousGroupName;
    private final UUID linkedGroup;

    TrainingGroupPlacementNotification(UserId recipient, UserId addressee, Instant occurredAt, MemberId member,
                                       UUID group, String groupName, @Nullable UUID previousGroup,
                                       @Nullable String previousGroupName, UUID linkedGroup) {
        super(recipient, addressee, occurredAt);
        this.member = member;
        this.group = group;
        this.groupName = groupName;
        this.previousGroup = previousGroup;
        this.previousGroupName = previousGroupName;
        this.linkedGroup = linkedGroup;
    }

    private TrainingGroupPlacementNotification(NewNotificationData common, TrainingGroupPlacementNotification source) {
        super(common);
        this.member = source.member;
        this.group = source.group;
        this.groupName = source.groupName;
        this.previousGroup = source.previousGroup;
        this.previousGroupName = source.previousGroupName;
        this.linkedGroup = source.linkedGroup;
    }

    public TrainingGroupPlacementNotification(NotificationData data, MemberId member, UUID group, String groupName,
                                              @Nullable UUID previousGroup, @Nullable String previousGroupName,
                                              UUID linkedGroup) {
        super(data);
        this.member = member;
        this.group = group;
        this.groupName = groupName;
        this.previousGroup = previousGroup;
        this.previousGroupName = previousGroupName;
        this.linkedGroup = linkedGroup;
    }

    @Override
    public NotificationType getType() {
        return TYPE;
    }

    @Override
    protected TrainingGroupPlacementNotification copyWith(NewNotificationData common) {
        return new TrainingGroupPlacementNotification(common, this);
    }

    public MemberId getMember() {
        return member;
    }

    public UUID getGroup() {
        return group;
    }

    public String getGroupName() {
        return groupName;
    }

    public @Nullable UUID getPreviousGroup() {
        return previousGroup;
    }

    public @Nullable String getPreviousGroupName() {
        return previousGroupName;
    }

    /**
     * The group the notification page opens: trainers of the previous group may not see the new group.
     */
    public UUID getLinkedGroup() {
        return linkedGroup;
    }
}
