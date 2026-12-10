package com.klabis.notifications.infrastructure.types;

import com.klabis.groups.freegroup.FreeGroupDeletedEvent;
import com.klabis.groups.freegroup.FreeGroupInvitationEvent;
import com.klabis.groups.freegroup.FreeGroupMembershipChangedEvent;
import com.klabis.notifications.application.NotificationPort;
import com.klabis.notifications.domain.GroupChangeNotification;
import com.klabis.notifications.domain.GroupChangesHandler;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.util.List;

@PrimaryAdapter
@Component
class GroupChangesListener {

    private final GroupChangesHandler handler;
    private final NotificationPort notificationPort;

    GroupChangesListener(GroupChangesHandler handler, NotificationPort notificationPort) {
        this.handler = handler;
        this.notificationPort = notificationPort;
    }

    @ApplicationModuleListener
    void on(FreeGroupInvitationEvent event) {
        List<GroupChangeNotification> notifications = switch (event) {
            case FreeGroupInvitationEvent.Created ignored -> List.of();
            case FreeGroupInvitationEvent.Cancelled cancelled ->
                    handler.onInvitationCancelled(cancelled.group().uuid(), cancelled.groupName(),
                            cancelled.invitee(), cancelled.actor(), cancelled.reason(), cancelled.owners(),
                            cancelled.occurredAt());
            case FreeGroupInvitationEvent.Accepted accepted ->
                    handler.onInvitationAccepted(accepted.group().uuid(), accepted.groupName(), accepted.invitee(),
                            accepted.owners(), accepted.occurredAt());
            case FreeGroupInvitationEvent.Rejected rejected ->
                    handler.onInvitationRejected(rejected.group().uuid(), rejected.groupName(), rejected.invitee(),
                            rejected.invitedBy(), rejected.reason(), rejected.owners(), rejected.occurredAt());
        };
        notifications.forEach(notificationPort::notify);
    }

    @ApplicationModuleListener
    void on(FreeGroupMembershipChangedEvent event) {
        List<GroupChangeNotification> notifications = switch (event) {
            case FreeGroupMembershipChangedEvent.MemberRemoved removed ->
                    handler.onMemberRemoved(removed.group().uuid(), removed.groupName(), removed.member(),
                            removed.actor(), removed.reason(), removed.owners(), removed.occurredAt());
            case FreeGroupMembershipChangedEvent.MemberLeft left ->
                    handler.onMemberLeft(left.group().uuid(), left.groupName(), left.member(), left.reason(),
                            left.owners(), left.occurredAt());
            case FreeGroupMembershipChangedEvent.OwnerPromoted promoted ->
                    handler.onOwnerPromoted(promoted.group().uuid(), promoted.groupName(), promoted.member(),
                            promoted.actor(), promoted.occurredAt());
            case FreeGroupMembershipChangedEvent.OwnerReturnedToMembers returned ->
                    handler.onOwnerReturnedToMembers(returned.group().uuid(), returned.groupName(),
                            returned.member(), returned.actor(), returned.occurredAt());
        };
        notifications.forEach(notificationPort::notify);
    }

    @ApplicationModuleListener
    void on(FreeGroupDeletedEvent event) {
        handler.onGroupDeleted(event.group().uuid(), event.groupName(), event.actor(), event.owners(),
                        event.members(), event.occurredAt())
                .forEach(notificationPort::notify);
    }
}
