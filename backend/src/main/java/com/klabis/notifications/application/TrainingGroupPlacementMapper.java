package com.klabis.notifications.application;

import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.Notification.NotificationData;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.TrainingGroupPlacementNotification;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
class TrainingGroupPlacementMapper implements
        NotificationTypeMapper<TrainingGroupPlacementNotification, TrainingGroupPlacementMapper.TrainingGroupPlacementAttributes> {

    public record TrainingGroupPlacementAttributes(UUID member, UUID group, String groupName,
                                                   @Nullable UUID previousGroup, @Nullable String previousGroupName,
                                                   UUID linkedGroup) {
    }

    private final Members members;

    TrainingGroupPlacementMapper(Members members) {
        this.members = members;
    }

    @Override
    public NotificationType type() {
        return TrainingGroupPlacementNotification.TYPE;
    }

    @Override
    public Class<TrainingGroupPlacementAttributes> attributesClass() {
        return TrainingGroupPlacementAttributes.class;
    }

    @Override
    public TrainingGroupPlacementAttributes attributesOf(TrainingGroupPlacementNotification notification) {
        return new TrainingGroupPlacementAttributes(notification.getMember().uuid(), notification.getGroup(),
                notification.getGroupName(), notification.getPreviousGroup(), notification.getPreviousGroupName(),
                notification.getLinkedGroup());
    }

    @Override
    public TrainingGroupPlacementNotification restore(NotificationData common,
                                                      TrainingGroupPlacementAttributes attributes) {
        return new TrainingGroupPlacementNotification(common, new MemberId(attributes.member()), attributes.group(),
                attributes.groupName(), attributes.previousGroup(), attributes.previousGroupName(),
                attributes.linkedGroup());
    }

    @Override
    public Map<String, Object> templateVariables(TrainingGroupPlacementNotification notification) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("memberName", MemberNames.of(members, notification.getMember()));
        variables.put("groupName", notification.getGroupName());
        variables.put("previousGroupName", notification.getPreviousGroupName());
        return variables;
    }
}
