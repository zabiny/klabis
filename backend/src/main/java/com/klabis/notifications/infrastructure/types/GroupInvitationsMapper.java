package com.klabis.notifications.infrastructure.types;

import com.klabis.common.groups.infrastructure.restapi.GroupsApi;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.GroupInvitationNotification;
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
        variables.put("memberName", memberName(notification.getMember()));
        variables.put("groupName", notification.getGroupName());
        variables.put("reason", notification.getReason());
        return variables;
    }

    /**
     * The invitee cannot open the group before accepting, so invitations lead to the group list with the pending
     * invitations.
     */
    @Override
    public Optional<Link> link(GroupInvitationNotification notification) {
        return Optional.of(linkTo(methodOn(GroupsApi.class).listGroups(null)).withSelfRel());
    }

    private String memberName(MemberId member) {
        return members.findById(member).map(m -> m.firstName() + " " + m.lastName()).orElse("Člen");
    }
}
