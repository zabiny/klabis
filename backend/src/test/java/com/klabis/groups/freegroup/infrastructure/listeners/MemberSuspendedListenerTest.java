package com.klabis.groups.freegroup.infrastructure.listeners;

import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.FreeGroupInvitationEvent;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.freegroup.domain.FreeGroupFilter;
import com.klabis.groups.freegroup.domain.FreeGroupRepository;
import com.klabis.groups.freegroup.domain.Invitation;
import com.klabis.members.MemberId;
import com.klabis.members.MemberSuspendedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("MemberSuspendedListener")
@ExtendWith(MockitoExtension.class)
class MemberSuspendedListenerTest {

    private static final MemberId OWNER = new MemberId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final MemberId INVITEE = new MemberId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final FreeGroupId GROUP_ID = new FreeGroupId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
    private static final FreeGroupId SECOND_GROUP_ID = new FreeGroupId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));

    @Mock
    private FreeGroupRepository freeGroupRepository;

    private MemberSuspendedListener listener;

    @BeforeEach
    void setUp() {
        listener = new MemberSuspendedListener(freeGroupRepository);
    }

    private MemberSuspendedEvent suspendedEvent(MemberId memberId) {
        return new MemberSuspendedEvent(memberId, Instant.now());
    }

    @Nested
    @DisplayName("on(MemberSuspendedEvent) — PENDING invitations")
    class PendingInvitationsScenario {

        @Test
        @DisplayName("should cancel all pending invitations for the deactivated member and save the group")
        void shouldCancelAllPendingInvitationsForDeactivatedMember() {
            Invitation pending = Invitation.createPending(OWNER, INVITEE);
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(OWNER), Set.of(), Set.of(pending), Set.of(), null);

            when(freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(INVITEE)))
                    .thenReturn(List.of(group));
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            listener.on(suspendedEvent(INVITEE));

            assertThat(group.getPendingInvitations()).isEmpty();
            assertThat(group.getInvitations()).allSatisfy(inv -> assertThat(inv.getCancelledBy()).isEmpty());
            assertThat(group.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    FreeGroupInvitationEvent.Cancelled.class, e -> {
                        assertThat(e.invitee()).isEqualTo(INVITEE);
                        assertThat(e.actor()).isNull();
                        assertThat(e.owners()).containsExactly(OWNER);
                    });
            verify(freeGroupRepository).save(group);
        }

        @Test
        @DisplayName("should cancel pending invitations across multiple groups — each group saved once")
        void shouldCancelPendingInvitationsAcrossMultipleGroups() {
            Invitation pending1 = Invitation.createPending(OWNER, INVITEE);
            Invitation pending2 = Invitation.createPending(OWNER, INVITEE);
            FreeGroup group1 = FreeGroup.reconstruct(GROUP_ID, "Group One", Set.of(OWNER), Set.of(), Set.of(pending1), Set.of(), null);
            FreeGroup group2 = FreeGroup.reconstruct(SECOND_GROUP_ID, "Group Two", Set.of(OWNER), Set.of(), Set.of(pending2), Set.of(), null);

            when(freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(INVITEE)))
                    .thenReturn(List.of(group1, group2));
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            listener.on(suspendedEvent(INVITEE));

            verify(freeGroupRepository, times(1)).save(group1);
            verify(freeGroupRepository, times(1)).save(group2);
        }
    }

    @Nested
    @DisplayName("on(MemberSuspendedEvent) — non-PENDING invitations are unchanged")
    class NonPendingInvitationsScenario {

        @Test
        @DisplayName("should not attempt to cancel when the member has no pending invitations")
        void shouldNotCancelWhenNoPendingInvitations() {
            when(freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(INVITEE)))
                    .thenReturn(List.of());

            listener.on(suspendedEvent(INVITEE));

            verify(freeGroupRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("on(MemberSuspendedEvent) — partial failure handling")
    class PartialFailureScenario {

        @Test
        @DisplayName("should continue cancelling remaining groups when one save fails")
        void shouldContinueWhenOneGroupSaveFails() {
            Invitation pending1 = Invitation.createPending(OWNER, INVITEE);
            Invitation pending2 = Invitation.createPending(OWNER, INVITEE);
            FreeGroup group1 = FreeGroup.reconstruct(GROUP_ID, "Group One", Set.of(OWNER), Set.of(), Set.of(pending1), Set.of(), null);
            FreeGroup group2 = FreeGroup.reconstruct(SECOND_GROUP_ID, "Group Two", Set.of(OWNER), Set.of(), Set.of(pending2), Set.of(), null);

            when(freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(INVITEE)))
                    .thenReturn(List.of(group1, group2));
            doThrow(new RuntimeException("Simulated failure")).when(freeGroupRepository).save(group1);
            when(freeGroupRepository.save(group2)).thenAnswer(inv -> inv.getArgument(0));

            assertThatCode(() -> listener.on(suspendedEvent(INVITEE))).doesNotThrowAnyException();

            verify(freeGroupRepository, times(1)).save(group2);
        }
    }
}
