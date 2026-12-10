package com.klabis.notifications.infrastructure.types;

import com.klabis.groups.freegroup.FreeGroupDeletedEvent;
import com.klabis.groups.freegroup.FreeGroupInvitationEvent;
import com.klabis.notifications.application.NotificationPort;
import com.klabis.notifications.domain.GroupInvitationsHandler;
import com.klabis.notifications.domain.GroupInvitationNotification;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.util.List;

@PrimaryAdapter
@Component
class GroupInvitationsListener {

    private final GroupInvitationsHandler handler;
    private final NotificationPort notificationPort;

    GroupInvitationsListener(GroupInvitationsHandler handler, NotificationPort notificationPort) {
        this.handler = handler;
        this.notificationPort = notificationPort;
    }

    @ApplicationModuleListener
    void on(FreeGroupInvitationEvent event) {
        List<GroupInvitationNotification> notifications = switch (event) {
            case FreeGroupInvitationEvent.Created created ->
                    handler.onInvitationCreated(created.group().uuid(), created.groupName(), created.invitee(),
                            created.occurredAt());
            case FreeGroupInvitationEvent.Cancelled cancelled ->
                    handler.onInvitationCancelled(cancelled.group().uuid(), cancelled.groupName(),
                            cancelled.invitee(), cancelled.actor(), cancelled.reason(), cancelled.occurredAt());
            case FreeGroupInvitationEvent.Accepted ignored -> List.of();
            case FreeGroupInvitationEvent.Rejected ignored -> List.of();
        };
        notifications.forEach(notificationPort::notify);
    }

    @ApplicationModuleListener
    void on(FreeGroupDeletedEvent event) {
        handler.onGroupDeleted(event.group().uuid(), event.groupName(), event.pendingInvitees(), event.occurredAt())
                .forEach(notificationPort::notify);
    }
}
