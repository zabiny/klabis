package com.klabis.notifications.infrastructure.types;

import com.klabis.common.groups.infrastructure.restapi.GroupsApi;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.GroupChangeNotification;
import com.klabis.notifications.domain.Notification.NotificationData;
import com.klabis.notifications.domain.NotificationType;
import org.jspecify.annotations.Nullable;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@Component
class GroupChangesMapper implements
        NotificationTypeMapper<GroupChangeNotification, GroupChangesMapper.GroupChangeAttributes> {

    public record GroupChangeAttributes(GroupChangeNotification.Change change, UUID group, String groupName,
                                        @Nullable UUID member, @Nullable String reason) {
    }

    private final Members members;

    GroupChangesMapper(Members members) {
        this.members = members;
    }

    @Override
    public NotificationType type() {
        return GroupChangeNotification.TYPE;
    }

    @Override
    public Class<GroupChangeAttributes> attributesClass() {
        return GroupChangeAttributes.class;
    }

    @Override
    public GroupChangeAttributes attributesOf(GroupChangeNotification notification) {
        return new GroupChangeAttributes(notification.getChange(), notification.getGroup(),
                notification.getGroupName(), notification.getMember() == null ? null : notification.getMember().uuid(),
                notification.getReason());
    }

    @Override
    public GroupChangeNotification restore(NotificationData common, GroupChangeAttributes attributes) {
        return new GroupChangeNotification(common, attributes.change(), attributes.group(), attributes.groupName(),
                attributes.member() == null ? null : new MemberId(attributes.member()), attributes.reason());
    }

    @Override
    public Map<String, Object> templateVariables(GroupChangeNotification notification) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("change", notification.getChange().name());
        MemberId member = notification.getMember();
        variables.put("addressedIsMember", member != null && notification.getRecipient().equals(member.toUserId()));
        variables.put("memberName", member == null ? null : MemberNames.of(members, member));
        variables.put("groupName", notification.getGroupName());
        variables.put("reason", notification.getReason());
        return variables;
    }

    @Override
    public Optional<Link> link(GroupChangeNotification notification) {
        MemberId member = notification.getMember();
        boolean addressedIsMember = member != null && notification.getRecipient().equals(member.toUserId());
        if ((notification.getChange() == GroupChangeNotification.Change.MEMBER_REMOVED && addressedIsMember)
                || notification.getChange() == GroupChangeNotification.Change.GROUP_DELETED) {
            return Optional.of(linkTo(methodOn(GroupsApi.class).listGroups(null)).withSelfRel());
        }
        return Optional.of(linkTo(methodOn(GroupsApi.class).getGroup(notification.getGroup(), null))
                .withSelfRel());
    }
}
