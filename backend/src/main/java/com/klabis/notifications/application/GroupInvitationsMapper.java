package com.klabis.notifications.application;

import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.GroupInvitationNotification;
import com.klabis.notifications.domain.Notification.NotificationData;
import com.klabis.notifications.domain.NotificationType;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
class GroupInvitationsMapper implements
        NotificationTypeMapper<GroupInvitationNotification, GroupInvitationsMapper.GroupInvitationAttributes> {

    public record GroupInvitationAttributes(GroupInvitationNotification.Change change, UUID group, String groupName,
                                            UUID member, @Nullable String reason) {
    }

    private final Members members;

    GroupInvitationsMapper(Members members) {
        this.members = members;
    }

    @Override
    public NotificationType type() {
        return GroupInvitationNotification.TYPE;
    }

    @Override
    public Class<GroupInvitationAttributes> attributesClass() {
        return GroupInvitationAttributes.class;
    }

    @Override
    public GroupInvitationAttributes attributesOf(GroupInvitationNotification notification) {
        return new GroupInvitationAttributes(notification.getChange(), notification.getGroup(),
                notification.getGroupName(), notification.getMember().uuid(), notification.getReason());
    }

    @Override
    public GroupInvitationNotification restore(NotificationData common, GroupInvitationAttributes attributes) {
        return new GroupInvitationNotification(common, attributes.change(), attributes.group(),
                attributes.groupName(), new MemberId(attributes.member()), attributes.reason());
    }

    @Override
    public Map<String, Object> templateVariables(GroupInvitationNotification notification) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("change", notification.getChange().name());
        variables.put("memberName", MemberNames.of(members, notification.getMember()));
        variables.put("groupName", notification.getGroupName());
        variables.put("reason", notification.getReason());
        return variables;
    }
}
