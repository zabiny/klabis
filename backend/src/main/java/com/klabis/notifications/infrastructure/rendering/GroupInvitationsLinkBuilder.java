package com.klabis.notifications.infrastructure.rendering;

import com.klabis.notifications.domain.GroupInvitationNotification;
import com.klabis.notifications.domain.NotificationType;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class GroupInvitationsLinkBuilder implements NotificationLinkBuilder<GroupInvitationNotification> {

    @Override
    public NotificationType type() {
        return GroupInvitationNotification.TYPE;
    }

    /**
     * The invitee cannot open the group before accepting, so invitations lead to the group list with the pending
     * invitations.
     */
    @Override
    public Optional<Link> link(GroupInvitationNotification notification) {
        return Optional.of(Link.of(GroupChangesLinkBuilder.GROUP_LIST_PATH));
    }
}
