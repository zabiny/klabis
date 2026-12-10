package com.klabis.notifications.infrastructure.types;

import com.klabis.groups.freegroup.FreeGroupDeletedEvent;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.FreeGroupInvitationEvent;
import com.klabis.groups.freegroup.FreeGroupMembershipChangedEvent;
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

    @Test
    @DisplayName("acceptance notifies every owner")
    void accepted() {
        listener.on(new FreeGroupInvitationEvent.Accepted(group, "Štafety", invitee, Set.of(o1, o2)));

        ArgumentCaptor<GroupChangeNotification> captor = ArgumentCaptor.forClass(GroupChangeNotification.class);
        verify(notificationPort, times(2)).notify(captor.capture());
        assertThat(captor.getAllValues()).extracting(GroupChangeNotification::getRecipient)
                .containsExactlyInAnyOrder(o1.toUserId(), o2.toUserId());
        assertThat(captor.getAllValues()).extracting(GroupChangeNotification::getChange)
                .containsOnly(GroupChangeNotification.Change.INVITATION_ACCEPTED);
    }

    @Test
    @DisplayName("rejection notifies the owners and the inviter with the reason")
    void rejected() {
        MemberId inviter = new MemberId(UUID.randomUUID());
        listener.on(new FreeGroupInvitationEvent.Rejected(group, "Štafety", invitee, inviter, "důvod",
                Set.of(o1, o2)));

        ArgumentCaptor<GroupChangeNotification> captor = ArgumentCaptor.forClass(GroupChangeNotification.class);
        verify(notificationPort, times(3)).notify(captor.capture());
        assertThat(captor.getAllValues()).extracting(GroupChangeNotification::getRecipient)
                .containsExactlyInAnyOrder(o1.toUserId(), o2.toUserId(), inviter.toUserId());
        assertThat(captor.getAllValues()).extracting(GroupChangeNotification::getReason).containsOnly("důvod");
    }

    @Test
    @DisplayName("removal notifies the removed member and the owners except the actor")
    void removed() {
        MemberId removed = new MemberId(UUID.randomUUID());
        listener.on(new FreeGroupMembershipChangedEvent.MemberRemoved(group, "Štafety", removed, o1, Set.of(o1, o2),
                "důvod"));

        ArgumentCaptor<GroupChangeNotification> captor = ArgumentCaptor.forClass(GroupChangeNotification.class);
        verify(notificationPort, times(2)).notify(captor.capture());
        assertThat(captor.getAllValues()).extracting(GroupChangeNotification::getRecipient)
                .containsExactlyInAnyOrder(removed.toUserId(), o2.toUserId());
        assertThat(captor.getAllValues()).extracting(GroupChangeNotification::getChange)
                .containsOnly(GroupChangeNotification.Change.MEMBER_REMOVED);
    }

    @Test
    @DisplayName("leaving notifies the owners with the reason")
    void left() {
        MemberId leaver = new MemberId(UUID.randomUUID());
        listener.on(new FreeGroupMembershipChangedEvent.MemberLeft(group, "Štafety", leaver, leaver, Set.of(o1, o2),
                "důvod"));

        ArgumentCaptor<GroupChangeNotification> captor = ArgumentCaptor.forClass(GroupChangeNotification.class);
        verify(notificationPort, times(2)).notify(captor.capture());
        assertThat(captor.getAllValues()).extracting(GroupChangeNotification::getRecipient)
                .containsExactlyInAnyOrder(o1.toUserId(), o2.toUserId());
        assertThat(captor.getAllValues()).extracting(GroupChangeNotification::getChange)
                .containsOnly(GroupChangeNotification.Change.MEMBER_LEFT);
        assertThat(captor.getAllValues()).extracting(GroupChangeNotification::getReason).containsOnly("důvod");
    }

    @Test
    @DisplayName("promotion notifies the promoted member")
    void promoted() {
        MemberId promoted = new MemberId(UUID.randomUUID());
        listener.on(new FreeGroupMembershipChangedEvent.OwnerPromoted(group, "Štafety", promoted, o1,
                Set.of(o1, promoted)));

        ArgumentCaptor<GroupChangeNotification> captor = ArgumentCaptor.forClass(GroupChangeNotification.class);
        verify(notificationPort).notify(captor.capture());
        assertThat(captor.getValue().getRecipient()).isEqualTo(promoted.toUserId());
        assertThat(captor.getValue().getChange()).isEqualTo(GroupChangeNotification.Change.OWNER_PROMOTED);
    }

    @Test
    @DisplayName("returning an owner to the members notifies that owner")
    void returned() {
        MemberId returned = new MemberId(UUID.randomUUID());
        listener.on(new FreeGroupMembershipChangedEvent.OwnerReturnedToMembers(group, "Štafety", returned, o1,
                Set.of(o1)));

        ArgumentCaptor<GroupChangeNotification> captor = ArgumentCaptor.forClass(GroupChangeNotification.class);
        verify(notificationPort).notify(captor.capture());
        assertThat(captor.getValue().getRecipient()).isEqualTo(returned.toUserId());
        assertThat(captor.getValue().getChange())
                .isEqualTo(GroupChangeNotification.Change.OWNER_RETURNED_TO_MEMBERS);
    }

    @Test
    @DisplayName("group deletion notifies owners and members except the actor")
    void groupDeleted() {
        listener.on(new FreeGroupDeletedEvent(group, "Štafety", o1, Set.of(o1, o2), Set.of(invitee),
                Set.of(new MemberId(UUID.randomUUID()))));

        ArgumentCaptor<GroupChangeNotification> captor = ArgumentCaptor.forClass(GroupChangeNotification.class);
        verify(notificationPort, times(2)).notify(captor.capture());
        assertThat(captor.getAllValues()).extracting(GroupChangeNotification::getRecipient)
                .containsExactlyInAnyOrder(o2.toUserId(), invitee.toUserId());
        assertThat(captor.getAllValues()).extracting(GroupChangeNotification::getChange)
                .containsOnly(GroupChangeNotification.Change.GROUP_DELETED);
    }
}
