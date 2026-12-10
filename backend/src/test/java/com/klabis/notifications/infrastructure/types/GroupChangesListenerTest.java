package com.klabis.notifications.infrastructure.types;

import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.FreeGroupInvitationEvent;
import com.klabis.members.MemberId;
import com.klabis.notifications.application.NotificationPort;
import com.klabis.notifications.domain.GroupChangeNotification;
import com.klabis.notifications.domain.GroupChangesHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@DisplayName("GroupChangesListener")
class GroupChangesListenerTest {

    private final NotificationPort notificationPort = mock(NotificationPort.class);
    private final GroupChangesListener listener = new GroupChangesListener(new GroupChangesHandler(), notificationPort);
    private final MemberId invitee = new MemberId(UUID.randomUUID());
    private final MemberId o1 = new MemberId(UUID.randomUUID());
    private final MemberId o2 = new MemberId(UUID.randomUUID());
    private final FreeGroupId group = new FreeGroupId(UUID.randomUUID());

    @Test
    @DisplayName("a new invitation is not a change for the owners")
    void created() {
        listener.on(new FreeGroupInvitationEvent.Created(group, "Štafety", invitee, o1));

        verify(notificationPort, never()).notify(any());
    }

    @Test
    @DisplayName("cancellation reaches the handler and notifies owners except the actor")
    void cancelled() {
        listener.on(new FreeGroupInvitationEvent.Cancelled(group, "Štafety", invitee, o1, "důvod", Set.of(o1, o2)));

        ArgumentCaptor<GroupChangeNotification> captor = ArgumentCaptor.forClass(GroupChangeNotification.class);
        verify(notificationPort).notify(captor.capture());
        assertThat(captor.getValue().getRecipient()).isEqualTo(o2.toUserId());
    }

    @Test
    @DisplayName("automatic cancellation notifies every owner")
    void automatic() {
        listener.on(new FreeGroupInvitationEvent.Cancelled(group, "Štafety", invitee, null, "x", Set.of(o1, o2)));

        verify(notificationPort, times(2)).notify(any(GroupChangeNotification.class));
    }
}
