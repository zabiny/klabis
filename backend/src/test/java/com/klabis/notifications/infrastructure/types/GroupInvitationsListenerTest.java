package com.klabis.notifications.infrastructure.types;

import com.klabis.groups.freegroup.FreeGroupDeletedEvent;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.FreeGroupInvitationEvent;
import com.klabis.members.MemberId;
import com.klabis.notifications.application.NotificationPort;
import com.klabis.notifications.domain.GroupInvitationNotification;
import com.klabis.notifications.domain.GroupInvitationsHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@DisplayName("GroupInvitationsListener")
class GroupInvitationsListenerTest {

    private final NotificationPort notificationPort = mock(NotificationPort.class);
    private final GroupInvitationsListener listener =
            new GroupInvitationsListener(new GroupInvitationsHandler(), notificationPort);
    private final MemberId invitee = new MemberId(UUID.randomUUID());
    private final MemberId owner = new MemberId(UUID.randomUUID());
    private final FreeGroupId group = new FreeGroupId(UUID.randomUUID());

    @Test
    @DisplayName("created invitation reaches the handler")
    void created() {
        listener.on(new FreeGroupInvitationEvent.Created(group, "Štafety", invitee, owner));

        ArgumentCaptor<GroupInvitationNotification> captor = ArgumentCaptor.forClass(GroupInvitationNotification.class);
        verify(notificationPort).notify(captor.capture());
        assertThat(captor.getValue().getRecipient()).isEqualTo(invitee.toUserId());
        assertThat(captor.getValue().getChange()).isEqualTo(GroupInvitationNotification.Change.CREATED);
    }

    @Test
    @DisplayName("manual cancellation reaches the handler")
    void cancelled() {
        listener.on(new FreeGroupInvitationEvent.Cancelled(group, "Štafety", invitee, owner, "důvod", Set.of(owner)));

        ArgumentCaptor<GroupInvitationNotification> captor = ArgumentCaptor.forClass(GroupInvitationNotification.class);
        verify(notificationPort).notify(captor.capture());
        assertThat(captor.getValue().getChange()).isEqualTo(GroupInvitationNotification.Change.CANCELLED);
        assertThat(captor.getValue().getReason()).isEqualTo("důvod");
    }

    @Test
    @DisplayName("automatic cancellation notifies nobody")
    void automaticCancellation() {
        listener.on(new FreeGroupInvitationEvent.Cancelled(group, "Štafety", invitee, null, "x", Set.of(owner)));

        verify(notificationPort, never()).notify(any());
    }

    @Test
    @DisplayName("acceptance and rejection are not invitations for the invitee")
    void acceptedAndRejectedNotifyNobody() {
        listener.on(new FreeGroupInvitationEvent.Accepted(group, "Štafety", invitee, Set.of(owner)));
        listener.on(new FreeGroupInvitationEvent.Rejected(group, "Štafety", invitee, owner, "důvod", Set.of(owner)));

        verify(notificationPort, never()).notify(any());
    }

    @Test
    @DisplayName("group deletion notifies the pending invitees")
    void groupDeleted() {
        listener.on(new FreeGroupDeletedEvent(group, "Štafety", owner, Set.of(owner), Set.of(),
                Set.of(invitee)));

        ArgumentCaptor<GroupInvitationNotification> captor = ArgumentCaptor.forClass(GroupInvitationNotification.class);
        verify(notificationPort).notify(captor.capture());
        assertThat(captor.getValue().getRecipient()).isEqualTo(invitee.toUserId());
        assertThat(captor.getValue().getChange()).isEqualTo(GroupInvitationNotification.Change.GROUP_DELETED);
    }
}
