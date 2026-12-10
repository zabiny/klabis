package com.klabis.notifications.infrastructure.types;

import com.klabis.groups.freegroup.FreeGroupInvitationEvent;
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
        };
        notifications.forEach(notificationPort::notify);
    }
}
