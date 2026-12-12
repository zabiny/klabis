package com.klabis.groups.freegroup.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.groups.domain.CannotRemoveLastOwnerException;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.groups.domain.GroupNotFoundException;
import com.klabis.common.users.Authority;
import com.klabis.groups.freegroup.FreeGroupDeletedEvent;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.FreeGroupInvitationEvent;
import com.klabis.groups.freegroup.domain.*;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("FreeGroupManagementService")
@ExtendWith(MockitoExtension.class)
class FreeGroupManagementServiceTest {

    private static final MemberId CREATOR = new MemberId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final MemberId OTHER_MEMBER = new MemberId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final MemberId ANOTHER_MEMBER = new MemberId(UUID.fromString("33333333-3333-3333-3333-333333333333"));
    private static final FreeGroupId GROUP_ID = new FreeGroupId(UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc"));

    @Mock
    private FreeGroupRepository freeGroupRepository;

    @Mock
    private AuthorizationEvaluator authorizationEvaluator;

    private FreeGroupManagementService service;

    @BeforeEach
    void setUp() {
        service = new FreeGroupManagementService(freeGroupRepository, authorizationEvaluator);
    }

    @Nested
    @DisplayName("createGroup()")
    class CreateGroupMethod {

        @Test
        @DisplayName("should create group with the creator as its only owner and save it")
        void shouldCreateGroupAndSaveIt() {
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            FreeGroup result = service.createGroup("Test Group", CREATOR, Set.of());

            assertThat(result.getOwners()).containsExactly(CREATOR);
            assertThat(result.hasMember(CREATOR)).isFalse();
            assertThat(result.getName()).isEqualTo("Test Group");
            assertThat(result.delegatedAuthorities()).isEmpty();
            verify(freeGroupRepository).save(any(FreeGroup.class));
        }

        @Test
        @DisplayName("should create group delegating the chosen authorities")
        void shouldCreateGroupWithDelegatedAuthorities() {
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            FreeGroup result = service.createGroup("Test Group", CREATOR, Set.of(Authority.MEMBERS_EDIT_PROFILE));

            assertThat(result.delegatedAuthorities()).containsExactly(Authority.MEMBERS_EDIT_PROFILE);
        }

        @Test
        @DisplayName("should refuse to delegate an administrator authority and save nothing")
        void shouldRefuseAdministratorAuthority() {
            assertThatThrownBy(() -> service.createGroup("Test Group", CREATOR, Set.of(Authority.MEMBERS_MANAGE)))
                    .isInstanceOf(InvalidDelegatedAuthorityException.class);

            verify(freeGroupRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("getGroup()")
    class GetGroupMethod {

        @Test
        @DisplayName("should return group when found")
        void shouldReturnGroupWhenFound() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(), Set.of(), Set.of(), null);
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));

            FreeGroup result = service.getGroup(GROUP_ID);

            assertThat(result.getId()).isEqualTo(GROUP_ID);
            assertThat(result.getName()).isEqualTo("Test Group");
        }

        @Test
        @DisplayName("should throw GroupNotFoundException when group does not exist")
        void shouldThrowWhenGroupNotFound() {
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getGroup(GROUP_ID))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("listGroupsForMember()")
    class ListGroupsForMemberMethod {

        @Test
        @DisplayName("should return all groups for member")
        void shouldReturnGroupsForMember() {
            FreeGroupId otherId = new FreeGroupId(UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd"));
            FreeGroup group1 = FreeGroup.reconstruct(GROUP_ID, "Group A", Set.of(CREATOR), Set.of(), Set.of(), Set.of(), null);
            FreeGroup group2 = FreeGroup.reconstruct(otherId, "Group B", Set.of(CREATOR), Set.of(), Set.of(), Set.of(), null);
            when(freeGroupRepository.findAll(FreeGroupFilter.all().withOwnerOrMemberIs(CREATOR))).thenReturn(List.of(group1, group2));

            List<FreeGroup> result = service.listGroupsForMember(CREATOR);

            assertThat(result).hasSize(2);
            assertThat(result).extracting(FreeGroup::getName).containsExactlyInAnyOrder("Group A", "Group B");
        }
    }

    @Nested
    @DisplayName("renameGroup()")
    class RenameGroupMethod {

        @Test
        @DisplayName("should rename group and save it")
        void shouldRenameGroupAndSave() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Old Name", Set.of(CREATOR), Set.of(), Set.of(), Set.of(), null);
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            FreeGroup result = service.renameGroup(GROUP_ID, "New Name");

            assertThat(result.getName()).isEqualTo("New Name");
            verify(freeGroupRepository).save(any(FreeGroup.class));
        }

        @Test
        @DisplayName("should throw GroupNotFoundException when group does not exist")
        void shouldThrowWhenGroupNotFound() {
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.renameGroup(GROUP_ID, "New Name"))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("deleteGroup()")
    class DeleteGroupMethod {

        @Test
        @DisplayName("should delete group when owner requests deletion")
        void shouldDeleteGroupWhenExists() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(), Set.of(), Set.of(), null);
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));

            service.deleteGroup(GROUP_ID, CREATOR);

            verify(freeGroupRepository).delete(group);
            assertThat(group.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    FreeGroupDeletedEvent.class, event -> assertThat(event.actor()).isEqualTo(CREATOR));
        }

        @Test
        @DisplayName("should throw GroupNotFoundException when group does not exist")
        void shouldThrowWhenGroupNotFound() {
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.deleteGroup(GROUP_ID, CREATOR))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("addOwner()")
    class AddOwnerMethod {

        @Test
        @DisplayName("should add owner and save")
        void shouldAddOwnerAndSave() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(GroupMembership.of(OTHER_MEMBER)), Set.of(), Set.of(), null);
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.addOwner(GROUP_ID, OTHER_MEMBER, CREATOR);

            ArgumentCaptor<FreeGroup> captor = ArgumentCaptor.forClass(FreeGroup.class);
            verify(freeGroupRepository).save(captor.capture());
            assertThat(captor.getValue().isOwner(OTHER_MEMBER)).isTrue();
        }

        @Test
        @DisplayName("should throw GroupNotFoundException when group does not exist")
        void shouldThrowWhenGroupNotFound() {
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.addOwner(GROUP_ID, OTHER_MEMBER, CREATOR))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("returnOwnerToMembers()")
    class ReturnOwnerToMembersMethod {

        @Test
        @DisplayName("should return the owner to the members and save")
        void shouldReturnOwnerToMembersAndSave() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR, OTHER_MEMBER), Set.of(), Set.of(), Set.of(), null);
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.returnOwnerToMembers(GROUP_ID, OTHER_MEMBER, CREATOR);

            ArgumentCaptor<FreeGroup> captor = ArgumentCaptor.forClass(FreeGroup.class);
            verify(freeGroupRepository).save(captor.capture());
            assertThat(captor.getValue().isOwner(OTHER_MEMBER)).isFalse();
            assertThat(captor.getValue().hasMember(OTHER_MEMBER)).isTrue();
        }

        @Test
        @DisplayName("should throw CannotRemoveLastOwnerException when removing last owner")
        void shouldThrowWhenRemovingLastOwner() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(), Set.of(), Set.of(), null);
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));

            assertThatThrownBy(() -> service.returnOwnerToMembers(GROUP_ID, CREATOR, CREATOR))
                    .isInstanceOf(CannotRemoveLastOwnerException.class);
        }

        @Test
        @DisplayName("should throw GroupNotFoundException when group does not exist")
        void shouldThrowWhenGroupNotFound() {
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.returnOwnerToMembers(GROUP_ID, CREATOR, CREATOR))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("removeMember()")
    class RemoveMemberMethod {

        @Test
        @DisplayName("should remove non-owner member and save")
        void shouldRemoveMemberAndSave() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR),
                    Set.of(GroupMembership.of(OTHER_MEMBER)),
                    Set.of(), Set.of(), null);
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(authorizationEvaluator.has(Authority.GROUPS_OWNER, TargetRef.group(GROUP_ID.uuid()))).thenReturn(true);

            service.removeMember(GROUP_ID, OTHER_MEMBER, CREATOR, null);

            ArgumentCaptor<FreeGroup> captor = ArgumentCaptor.forClass(FreeGroup.class);
            verify(freeGroupRepository).save(captor.capture());
            assertThat(captor.getValue().hasMember(OTHER_MEMBER)).isFalse();
        }

        @Test
        @DisplayName("should let a member remove themselves and save")
        void shouldLetMemberRemoveThemselves() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(GroupMembership.of(OTHER_MEMBER)), Set.of(), Set.of(), null);
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.removeMember(GROUP_ID, OTHER_MEMBER, OTHER_MEMBER, null);

            ArgumentCaptor<FreeGroup> captor = ArgumentCaptor.forClass(FreeGroup.class);
            verify(freeGroupRepository).save(captor.capture());
            assertThat(captor.getValue().hasMember(OTHER_MEMBER)).isFalse();
        }

        @Test
        @DisplayName("should throw InsufficientAuthorityException when a caller without group ownership removes someone else")
        void shouldThrowWhenNotOwner() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR),
                    Set.of(GroupMembership.of(OTHER_MEMBER), GroupMembership.of(ANOTHER_MEMBER)),
                    Set.of(), Set.of(), null);
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(authorizationEvaluator.has(Authority.GROUPS_OWNER, TargetRef.group(GROUP_ID.uuid()))).thenReturn(false);

            assertThatThrownBy(() -> service.removeMember(GROUP_ID, ANOTHER_MEMBER, OTHER_MEMBER, null))
                    .isInstanceOf(InsufficientAuthorityException.class);
            verify(freeGroupRepository, never()).save(any());
        }

        @Test
        @DisplayName("should throw GroupNotFoundException when group does not exist")
        void shouldThrowWhenGroupNotFound() {
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.removeMember(GROUP_ID, OTHER_MEMBER, CREATOR, null))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("inviteMembers()")
    class InviteMemberMethod {

        @Test
        @DisplayName("should create pending invitation and save")
        void shouldCreatePendingInvitationAndSave() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(), Set.of(), Set.of(), null);
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.inviteMembers(GROUP_ID, CREATOR, Set.of(OTHER_MEMBER));

            ArgumentCaptor<FreeGroup> captor = ArgumentCaptor.forClass(FreeGroup.class);
            verify(freeGroupRepository).save(captor.capture());
            assertThat(captor.getValue().getPendingInvitations()).hasSize(1);
        }

        @Test
        @DisplayName("should throw GroupNotFoundException when group does not exist")
        void shouldThrowWhenGroupNotFound() {
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.inviteMembers(GROUP_ID, CREATOR, Set.of(OTHER_MEMBER)))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("acceptInvitation()")
    class AcceptInvitationMethod {

        @Test
        @DisplayName("should accept invitation and add member when correct member accepts")
        void shouldAcceptInvitationAndAddMember() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(), Set.of(), Set.of(), null);
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.acceptInvitation(GROUP_ID, invitationId, OTHER_MEMBER);

            ArgumentCaptor<FreeGroup> captor = ArgumentCaptor.forClass(FreeGroup.class);
            verify(freeGroupRepository).save(captor.capture());
            assertThat(captor.getValue().hasMember(OTHER_MEMBER)).isTrue();
        }

        @Test
        @DisplayName("should throw NotInvitedMemberException when different member tries to accept")
        void shouldThrowWhenWrongMemberAccepts() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(), Set.of(), Set.of(), null);
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));

            assertThatThrownBy(() -> service.acceptInvitation(GROUP_ID, invitationId, ANOTHER_MEMBER))
                    .isInstanceOf(NotInvitedMemberException.class);
        }

        @Test
        @DisplayName("should throw GroupNotFoundException when group does not exist")
        void shouldThrowWhenGroupNotFound() {
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.acceptInvitation(GROUP_ID, InvitationId.newId(), OTHER_MEMBER))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("rejectInvitation()")
    class RejectInvitationMethod {

        @Test
        @DisplayName("should reject invitation when correct member rejects")
        void shouldRejectInvitation() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(), Set.of(), Set.of(), null);
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.rejectInvitation(GROUP_ID, invitationId, OTHER_MEMBER, "No time");

            ArgumentCaptor<FreeGroup> captor = ArgumentCaptor.forClass(FreeGroup.class);
            verify(freeGroupRepository).save(captor.capture());
            Invitation rejected = captor.getValue().getInvitations().stream()
                    .filter(inv -> inv.getId().equals(invitationId))
                    .findFirst().orElseThrow();
            assertThat(rejected.getStatus()).isEqualTo(InvitationStatus.REJECTED);
        }

        @Test
        @DisplayName("should throw NotInvitedMemberException when different member tries to reject")
        void shouldThrowWhenWrongMemberRejects() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(), Set.of(), Set.of(), null);
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));

            assertThatThrownBy(() -> service.rejectInvitation(GROUP_ID, invitationId, ANOTHER_MEMBER, null))
                    .isInstanceOf(NotInvitedMemberException.class);
        }

        @Test
        @DisplayName("should throw GroupNotFoundException when group does not exist")
        void shouldThrowWhenGroupNotFound() {
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.rejectInvitation(GROUP_ID, InvitationId.newId(), OTHER_MEMBER, null))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("cancelInvitation()")
    class CancelInvitationMethod {

        @Test
        @DisplayName("should record the acting member as the one who cancelled the invitation")
        void shouldRecordActingMember() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(), Set.of(), Set.of(), null);
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();
            when(freeGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.cancelInvitation(GROUP_ID, invitationId, CREATOR, "Changed plans");

            ArgumentCaptor<FreeGroup> captor = ArgumentCaptor.forClass(FreeGroup.class);
            verify(freeGroupRepository).save(captor.capture());
            Invitation cancelled = captor.getValue().getInvitations().iterator().next();
            assertThat(cancelled.getStatus()).isEqualTo(InvitationStatus.CANCELLED);
            assertThat(cancelled.getCancelledBy()).contains(CREATOR);
        }
    }

    @Nested
    @DisplayName("getGroupsWithPendingInvitations()")
    class GetGroupsWithPendingInvitationsMethod {

        @Test
        @DisplayName("should return groups with pending invitations for member")
        void shouldReturnGroupsWithPendingInvitations() {
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(), Set.of(), Set.of(), null);
            when(freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(OTHER_MEMBER)))
                    .thenReturn(List.of(group));

            List<FreeGroup> result = service.getGroupsWithPendingInvitations(OTHER_MEMBER);

            assertThat(result).hasSize(1);
        }

        @Test
        @DisplayName("should return empty list when no pending invitations")
        void shouldReturnEmptyListWhenNoPendingInvitations() {
            when(freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(OTHER_MEMBER)))
                    .thenReturn(List.of());

            List<FreeGroup> result = service.getGroupsWithPendingInvitations(OTHER_MEMBER);

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("getPendingInvitationsForMember()")
    class GetPendingInvitationsForMemberMethod {

        @Test
        @DisplayName("should return flat list of pending invitations for member across groups")
        void shouldReturnFlatListOfPendingInvitations() {
            InvitationId invitationId = InvitationId.newId();
            Invitation invitation = Invitation.reconstruct(
                    invitationId, OTHER_MEMBER, CREATOR, InvitationStatus.PENDING, Instant.now(), null, null, null);
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(), Set.of(invitation), Set.of(), null);
            when(freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(OTHER_MEMBER)))
                    .thenReturn(List.of(group));

            List<PendingInvitationView> result = service.getPendingInvitationsForMember(OTHER_MEMBER);

            assertThat(result).hasSize(1);
            assertThat(result.get(0).groupId()).isEqualTo(GROUP_ID);
            assertThat(result.get(0).groupName()).isEqualTo("Test Group");
            assertThat(result.get(0).invitation().getId()).isEqualTo(invitationId);
        }

        @Test
        @DisplayName("should filter out invitations not addressed to the requesting member")
        void shouldFilterInvitationsForOtherMembers() {
            InvitationId invForOther = InvitationId.newId();
            Invitation otherInvitation = Invitation.reconstruct(
                    invForOther, ANOTHER_MEMBER, CREATOR, InvitationStatus.PENDING, Instant.now(), null, null, null);
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(), Set.of(otherInvitation), Set.of(), null);
            when(freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(OTHER_MEMBER)))
                    .thenReturn(List.of(group));

            List<PendingInvitationView> result = service.getPendingInvitationsForMember(OTHER_MEMBER);

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("should return empty list when no groups have pending invitations")
        void shouldReturnEmptyListWhenNoGroups() {
            when(freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(OTHER_MEMBER)))
                    .thenReturn(List.of());

            List<PendingInvitationView> result = service.getPendingInvitationsForMember(OTHER_MEMBER);

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("cancelInvitationsOf()")
    class CancelInvitationsOfMethod {

        private static final FreeGroupId SECOND_GROUP_ID =
                new FreeGroupId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));

        @Test
        @DisplayName("should cancel all pending invitations of the member on behalf of the system and save the group")
        void shouldCancelAllPendingInvitationsOfMember() {
            Invitation pending = Invitation.createPending(CREATOR, OTHER_MEMBER);
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Test Group", Set.of(CREATOR), Set.of(), Set.of(pending), Set.of(), null);
            when(freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(OTHER_MEMBER)))
                    .thenReturn(List.of(group));
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.cancelInvitationsOf(OTHER_MEMBER);

            assertThat(group.getPendingInvitations()).isEmpty();
            assertThat(group.getInvitations()).allSatisfy(inv -> {
                assertThat(inv.getCancelledBy()).isEmpty();
                assertThat(inv.getCancellationReason()).contains("Member was deactivated");
            });
            assertThat(group.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    FreeGroupInvitationEvent.Cancelled.class, e -> {
                        assertThat(e.invitee()).isEqualTo(OTHER_MEMBER);
                        assertThat(e.actor()).isNull();
                        assertThat(e.owners()).containsExactly(CREATOR);
                    });
            verify(freeGroupRepository).save(group);
        }

        @Test
        @DisplayName("should save each of several groups once")
        void shouldSaveEachGroupOnce() {
            FreeGroup group1 = FreeGroup.reconstruct(GROUP_ID, "Group One", Set.of(CREATOR), Set.of(),
                    Set.of(Invitation.createPending(CREATOR, OTHER_MEMBER)), Set.of(), null);
            FreeGroup group2 = FreeGroup.reconstruct(SECOND_GROUP_ID, "Group Two", Set.of(CREATOR), Set.of(),
                    Set.of(Invitation.createPending(CREATOR, OTHER_MEMBER)), Set.of(), null);
            when(freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(OTHER_MEMBER)))
                    .thenReturn(List.of(group1, group2));
            when(freeGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.cancelInvitationsOf(OTHER_MEMBER);

            verify(freeGroupRepository, times(1)).save(group1);
            verify(freeGroupRepository, times(1)).save(group2);
        }

        @Test
        @DisplayName("should do nothing when the member has no pending invitations")
        void shouldDoNothingWithoutPendingInvitations() {
            when(freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(OTHER_MEMBER)))
                    .thenReturn(List.of());

            service.cancelInvitationsOf(OTHER_MEMBER);

            verify(freeGroupRepository, never()).save(any());
        }

        @Test
        @DisplayName("should continue with the remaining groups when one save fails")
        void shouldContinueWhenOneGroupSaveFails() {
            FreeGroup group1 = FreeGroup.reconstruct(GROUP_ID, "Group One", Set.of(CREATOR), Set.of(),
                    Set.of(Invitation.createPending(CREATOR, OTHER_MEMBER)), Set.of(), null);
            FreeGroup group2 = FreeGroup.reconstruct(SECOND_GROUP_ID, "Group Two", Set.of(CREATOR), Set.of(),
                    Set.of(Invitation.createPending(CREATOR, OTHER_MEMBER)), Set.of(), null);
            when(freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(OTHER_MEMBER)))
                    .thenReturn(List.of(group1, group2));
            doThrow(new RuntimeException("Simulated failure")).when(freeGroupRepository).save(group1);
            when(freeGroupRepository.save(group2)).thenAnswer(inv -> inv.getArgument(0));

            assertThatCode(() -> service.cancelInvitationsOf(OTHER_MEMBER)).doesNotThrowAnyException();

            verify(freeGroupRepository, times(1)).save(group2);
        }
    }
}
