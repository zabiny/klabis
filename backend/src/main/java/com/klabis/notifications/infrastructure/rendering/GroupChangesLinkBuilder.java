package com.klabis.notifications.infrastructure.rendering;

import com.klabis.members.MemberId;
import com.klabis.notifications.domain.GroupChangeNotification;
import com.klabis.notifications.domain.NotificationType;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class GroupChangesLinkBuilder implements NotificationLinkBuilder<GroupChangeNotification> {

    static final String GROUP_LIST_PATH = "/api/groups";
    static final String GROUP_PATH = "/api/groups/";

    @Override
    public NotificationType type() {
        return GroupChangeNotification.TYPE;
    }

    @Override
    public Optional<Link> link(GroupChangeNotification notification) {
        MemberId member = notification.getMember();
        boolean addressedIsMember = member != null && notification.getRecipient().equals(member.toUserId());
        if ((notification.getChange() == GroupChangeNotification.Change.MEMBER_REMOVED && addressedIsMember)
                || notification.getChange() == GroupChangeNotification.Change.GROUP_DELETED) {
            return Optional.of(Link.of(GROUP_LIST_PATH));
        }
        return Optional.of(Link.of(GROUP_PATH + notification.getGroup()));
    }
}
