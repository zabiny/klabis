package com.klabis.groups.freegroup.domain;

import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.groups.domain.CannotRemoveLastOwnerException;
import com.klabis.common.groups.domain.DirectMemberAdditionNotAllowedException;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.groups.domain.MemberNotInGroupException;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.users.Authority;
import com.klabis.groups.freegroup.FreeGroupDeletedEvent;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.FreeGroupInvitationEvent;
import com.klabis.groups.freegroup.FreeGroupMembershipChangedEvent;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

@DisplayName("FreeGroup domain unit tests")
class FreeGroupTest {

    private static final MemberId CREATOR = new MemberId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final MemberId OTHER_MEMBER = new MemberId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final MemberId ANOTHER_MEMBER = new MemberId(UUID.fromString("33333333-3333-3333-3333-333333333333"));

    @Nested
    @DisplayName("create()")
    class CreateMethod {

        @Test
        @DisplayName("should create group with name and creator as its only owner")
        void shouldCreateGroupWithNameAndCreator() {
            FreeGroup.CreateFreeGroup command = new FreeGroup.CreateFreeGroup("Orienteering Friends", CREATOR, Set.of());

            FreeGroup group = FreeGroup.create(command);

            assertThat(group.getId()).isNotNull();
            assertThat(group.getName()).isEqualTo("Orienteering Friends");
            assertThat(group.getOwners()).containsExactly(CREATOR);
            assertThat(group.getMembers()).isEmpty();
            assertThat(group.hasMember(CREATOR)).isFalse();
            assertThat(group.isOwner(CREATOR)).isTrue();
        }

        @Test
        @DisplayName("should generate unique IDs for different groups")
        void shouldGenerateUniqueIds() {
            FreeGroup.CreateFreeGroup command = new FreeGroup.CreateFreeGroup("Group A", CREATOR, Set.of());

            FreeGroup group1 = FreeGroup.create(command);
            FreeGroup group2 = FreeGroup.create(command);

            assertThat(group1.getId()).isNotEqualTo(group2.getId());
        }

        @Test
        @DisplayName("should reject blank group name")
        void shouldRejectBlankName() {
            assertThatThrownBy(() -> new FreeGroup.CreateFreeGroup("", CREATOR, Set.of()))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("should reject null creator")
        void shouldRejectNullCreator() {
            assertThatThrownBy(() -> new FreeGroup.CreateFreeGroup("Valid Name", null, Set.of()))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("should delegate nothing when created without delegated authorities")
        void shouldDelegateNothingByDefault() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("No Delegation", CREATOR, Set.of()));

            assertThat(group.delegatedAuthorities()).isEmpty();
        }

        @Test
        @DisplayName("should delegate nothing when created with an empty set")
        void shouldDelegateNothingWithEmptySet() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("No Delegation", CREATOR, Set.of()));

            assertThat(group.delegatedAuthorities()).isEmpty();
        }

        @Test
        @DisplayName("should delegate MEMBERS_EDIT_PROFILE when chosen at creation")
        void shouldDelegateChosenAuthority() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup(
                    "Delegating", CREATOR, Set.of(Authority.MEMBERS_EDIT_PROFILE)));

            assertThat(group.delegatedAuthorities()).containsExactly(Authority.MEMBERS_EDIT_PROFILE);
        }

        static Stream<Arguments> delegations() {
            return Stream.of(
                    Arguments.of("registration management", Set.of(Authority.EVENTS_REGISTER_MEMBER), false),
                    Arguments.of("inviting", Set.of(Authority.GROUPS_INVITATIONS), true),
                    Arguments.of("nothing", Set.<Authority>of(), false));
        }

        @ParameterizedTest(name = "chosen at creation: {0}")
        @MethodSource("delegations")
        void shouldDelegateWhatWasChosenAtCreation(String description, Set<Authority> delegated, boolean delegatesInvitations) {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Delegating", CREATOR, delegated));

            assertThat(group.delegatedAuthorities()).containsExactlyInAnyOrderElementsOf(delegated);
            assertThat(group.delegatesInvitations()).isEqualTo(delegatesInvitations);
        }

        @Test
        @DisplayName("should reject an administrator authority that cannot be held over specific members")
        void shouldRejectAdministratorAuthority() {
            assertThatThrownBy(() -> FreeGroup.create(new FreeGroup.CreateFreeGroup(
                    "Escalating", CREATOR, Set.of(Authority.MEMBERS_MANAGE))))
                    .isInstanceOf(InvalidDelegatedAuthorityException.class)
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining(Authority.MEMBERS_MANAGE.getValue());
        }

        @Test
        @DisplayName("should reject account viewing, which only legal guardian groups delegate")
        void shouldRejectFinanceView() {
            assertThatThrownBy(() -> FreeGroup.create(new FreeGroup.CreateFreeGroup(
                    "Peeking", CREATOR, Set.of(Authority.FINANCE_VIEW))))
                    .isInstanceOf(InvalidDelegatedAuthorityException.class)
                    .hasMessageContaining(Authority.FINANCE_VIEW.getValue());
        }

        @Test
        @DisplayName("should reject an authority mixed with a delegatable one")
        void shouldRejectAdministratorAuthorityAmongDelegatable() {
            Set<Authority> chosen = EnumSet.of(Authority.MEMBERS_EDIT_PROFILE, Authority.MEMBERS_PERMISSIONS);

            assertThatThrownBy(() -> FreeGroup.create(new FreeGroup.CreateFreeGroup("Mixed", CREATOR, chosen)))
                    .isInstanceOf(InvalidDelegatedAuthorityException.class);
        }

        @Test
        @DisplayName("should reject null delegated authorities")
        void shouldRejectNullDelegatedAuthorities() {
            assertThatThrownBy(() -> new FreeGroup.CreateFreeGroup("Valid Name", CREATOR, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("delegatedAuthorities immutability")
    class DelegatedAuthoritiesImmutability {

        @Test
        @DisplayName("should expose a read-only set")
        void shouldExposeReadOnlySet() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup(
                    "Delegating", CREATOR, Set.of(Authority.MEMBERS_EDIT_PROFILE)));

            assertThatThrownBy(() -> group.delegatedAuthorities().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
            assertThatThrownBy(() -> group.delegatedAuthorities().add(Authority.MEMBERS_MANAGE))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("should not change when the set passed at creation is modified afterwards")
        void shouldNotShareSetWithCaller() {
            Set<Authority> chosen = EnumSet.of(Authority.MEMBERS_EDIT_PROFILE);
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Delegating", CREATOR, chosen));

            chosen.clear();

            assertThat(group.delegatedAuthorities()).containsExactly(Authority.MEMBERS_EDIT_PROFILE);
        }

        @Test
        @DisplayName("should be kept when other aspects of the group change")
        void shouldSurviveOtherChanges() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup(
                    "Delegating", CREATOR, Set.of(Authority.MEMBERS_EDIT_PROFILE)));

            group.rename("Renamed");
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            group.acceptInvitation(group.getPendingInvitations().getFirst().getId(), OTHER_MEMBER);

            assertThat(group.delegatedAuthorities()).containsExactly(Authority.MEMBERS_EDIT_PROFILE);
        }

        @Test
        @DisplayName("should be restored by reconstruct")
        void shouldBeRestoredByReconstruct() {
            FreeGroup group = FreeGroup.reconstruct(new FreeGroupId(UUID.randomUUID()), "Restored",
                    Set.of(CREATOR), Set.of(), Set.of(), Set.of(Authority.MEMBERS_EDIT_PROFILE), null);

            assertThat(group.delegatedAuthorities()).containsExactly(Authority.MEMBERS_EDIT_PROFILE);
        }

        @Test
        @DisplayName("should reject an administrator authority when reconstructing")
        void shouldRejectAdministratorAuthorityOnReconstruct() {
            assertThatThrownBy(() -> FreeGroup.reconstruct(new FreeGroupId(UUID.randomUUID()), "Restored",
                    Set.of(CREATOR), Set.of(), Set.of(), Set.of(Authority.MEMBERS_MANAGE), null))
                    .isInstanceOf(InvalidDelegatedAuthorityException.class);
        }
    }

    @Nested
    @DisplayName("rename()")
    class RenameMethod {

        @Test
        @DisplayName("should rename group")
        void shouldRenameGroup() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Old Name", CREATOR, Set.of()));

            group.rename("New Name");

            assertThat(group.getName()).isEqualTo("New Name");
        }

        @Test
        @DisplayName("should reject blank new name")
        void shouldRejectBlankName() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Old Name", CREATOR, Set.of()));

            assertThatThrownBy(() -> group.rename(""))
                    .isInstanceOf(IllegalArgumentException.class);
        }

    }

    @Nested
    @DisplayName("addMember() — direct addition blocked")
    class AddMemberMethod {

        @Test
        @DisplayName("should throw DirectMemberAdditionNotAllowedException — FreeGroup requires invitation flow")
        void shouldThrowDirectMemberAdditionNotAllowedException() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));

            assertThatThrownBy(() -> group.addMember(OTHER_MEMBER))
                    .isInstanceOf(DirectMemberAdditionNotAllowedException.class);
        }
    }

    @Nested
    @DisplayName("removeMember()")
    class RemoveMemberMethod {

        @Test
        @DisplayName("removeMember by another member registers MemberRemoved with actor, reason and owners")
        void removalRegistersMemberRemoved() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);
            group.clearDomainEvents();

            group.removeMember(OTHER_MEMBER, CREATOR, "Neaktivní");

            assertThat(group.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    FreeGroupMembershipChangedEvent.MemberRemoved.class, e -> {
                        assertThat(e.member()).isEqualTo(OTHER_MEMBER);
                        assertThat(e.actor()).isEqualTo(CREATOR);
                        assertThat(e.reason()).isEqualTo("Neaktivní");
                        assertThat(e.owners()).containsExactly(CREATOR);
                        assertThat(e.groupName()).isEqualTo("Test Group");
                        assertThat(e.group()).isEqualTo(group.getId());
                    });
        }

        @Test
        @DisplayName("removeMember by the member themselves registers MemberLeft")
        void leavingRegistersMemberLeft() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);
            group.clearDomainEvents();

            group.removeMember(OTHER_MEMBER, OTHER_MEMBER, "Stěhuji se");

            assertThat(group.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    FreeGroupMembershipChangedEvent.MemberLeft.class, e -> {
                        assertThat(e.member()).isEqualTo(OTHER_MEMBER);
                        assertThat(e.reason()).isEqualTo("Stěhuji se");
                        assertThat(e.owners()).containsExactly(CREATOR);
                    });
        }

        @Test
        @DisplayName("a refused removal registers no event")
        void refusedRemovalRegistersNothing() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.clearDomainEvents();

            assertThatThrownBy(() -> group.removeMember(OTHER_MEMBER, CREATOR, null))
                    .isInstanceOf(RuntimeException.class);

            assertThat(group.getDomainEvents()).isEmpty();
        }

        @Test
        @DisplayName("should remove non-owner member from group")
        void shouldRemoveNonOwnerMember() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);

            group.removeMember(OTHER_MEMBER, null, null);

            assertThat(group.hasMember(OTHER_MEMBER)).isFalse();
            assertThat(group.getMembers()).isEmpty();
        }

        @Test
        @DisplayName("should throw when removing owner from group")
        void shouldThrowWhenRemovingOwner() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));

            assertThatThrownBy(() -> group.removeMember(CREATOR, null, null))
                    .isInstanceOf(BusinessRuleViolationException.class);
        }

        @Test
        @DisplayName("should throw when removing member not in group")
        void shouldThrowWhenRemovingMemberNotInGroup() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));

            assertThatThrownBy(() -> group.removeMember(OTHER_MEMBER, null, null))
                    .isInstanceOf(BusinessRuleViolationException.class);
        }

        @Test
        @DisplayName("should let a member remove themselves to leave the group")
        void shouldLetMemberLeaveThemselves() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);
            addMemberViaInvitation(group, ANOTHER_MEMBER);

            group.removeMember(OTHER_MEMBER, null, null);

            assertThat(group.hasMember(OTHER_MEMBER)).isFalse();
            assertThat(group.hasMember(ANOTHER_MEMBER)).isTrue();
            assertThat(group.getOwners()).containsExactly(CREATOR);
        }

        @Test
        @DisplayName("should throw MemberNotInGroupException when the caller was never a member")
        void shouldRejectLeavingWhenNotAMember() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);

            assertThatThrownBy(() -> group.removeMember(ANOTHER_MEMBER, null, null))
                    .isInstanceOf(MemberNotInGroupException.class)
                    .hasMessageContaining(ANOTHER_MEMBER.toString());
        }

        @Test
        @DisplayName("should not let an owner use the leave path — owners leave via removeOwner")
        void shouldNotLetOwnerUseLeavePath() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);

            assertThatThrownBy(() -> group.removeMember(CREATOR, null, null))
                    .isInstanceOf(MemberNotInGroupException.class);
            assertThat(group.isOwner(CREATOR)).isTrue();
        }

        @Test
        @DisplayName("should allow re-inviting a member who left the group")
        void shouldAllowReInviteAfterLeaving() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);
            group.removeMember(OTHER_MEMBER, null, null);

            group.invite(CREATOR, Set.of(OTHER_MEMBER));

            List<Invitation> pending = group.getPendingInvitations();
            assertThat(pending).hasSize(1);
            assertThat(pending.get(0).getInvitedMember()).isEqualTo(OTHER_MEMBER);
            assertThat(pending.get(0).getStatus()).isEqualTo(InvitationStatus.PENDING);
        }

        @Test
        @DisplayName("should allow removing one of multiple non-owner members")
        void shouldRemoveOneOfMultipleMembers() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);
            addMemberViaInvitation(group, ANOTHER_MEMBER);

            group.removeMember(OTHER_MEMBER, null, null);

            assertThat(group.hasMember(OTHER_MEMBER)).isFalse();
            assertThat(group.hasMember(ANOTHER_MEMBER)).isTrue();
            assertThat(group.getMembers()).hasSize(1);
        }
    }

    @Nested
    @DisplayName("addOwner() / returnOwnerToMembers()")
    class OwnerManagement {

        @Test
        @DisplayName("should throw CannotPromoteNonMemberToOwnerException when promoting a non-member to owner")
        void shouldThrowWhenPromotingNonMemberToOwner() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            int memberCountBefore = group.getMembers().size();

            assertThatThrownBy(() -> group.addOwner(OTHER_MEMBER, null))
                    .isInstanceOf(com.klabis.groups.freegroup.domain.CannotPromoteNonMemberToOwnerException.class);
            assertThat(group.getMembers()).hasSize(memberCountBefore);
        }

        @Test
        @DisplayName("should move the promoted member out of the member list")
        void shouldMovePromotedMemberOutOfMembers() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);

            group.addOwner(OTHER_MEMBER, null);

            assertThat(group.isOwner(OTHER_MEMBER)).isTrue();
            assertThat(group.hasMember(OTHER_MEMBER)).isFalse();
            assertThat(group.getMembers()).isEmpty();
        }

        @Test
        @DisplayName("should return the owner to the members instead of taking them out of the group")
        void shouldReturnOwnerToMembers() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);
            group.addOwner(OTHER_MEMBER, null);

            group.returnOwnerToMembers(OTHER_MEMBER, CREATOR);

            assertThat(group.isOwner(OTHER_MEMBER)).isFalse();
            assertThat(group.hasMember(OTHER_MEMBER)).isTrue();
            assertThat(group.getOwners()).containsExactly(CREATOR);
        }

        @Test
        @DisplayName("should throw CannotRemoveLastOwnerException when the last owner steps back")
        void shouldThrowWhenReturningLastOwner() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));

            assertThatThrownBy(() -> group.returnOwnerToMembers(CREATOR, CREATOR))
                    .isInstanceOf(CannotRemoveLastOwnerException.class);
            assertThat(group.isOwner(CREATOR)).isTrue();
            assertThat(group.hasMember(CREATOR)).isFalse();
        }

        @Test
        @DisplayName("should reject returning a person who is not an owner")
        void shouldRejectReturningNonOwner() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);

            assertThatThrownBy(() -> group.returnOwnerToMembers(OTHER_MEMBER, CREATOR))
                    .isInstanceOf(MemberNotInGroupException.class);
            assertThat(group.hasMember(OTHER_MEMBER)).isTrue();
        }

        @Test
        @DisplayName("should register OwnerPromoted with the promoted member, the actor and the owners")
        void shouldRegisterOwnerPromoted() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);
            group.clearDomainEvents();

            group.addOwner(OTHER_MEMBER, CREATOR);

            assertThat(group.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    FreeGroupMembershipChangedEvent.OwnerPromoted.class, event -> {
                        assertThat(event.group()).isEqualTo(group.getId());
                        assertThat(event.groupName()).isEqualTo("Test Group");
                        assertThat(event.member()).isEqualTo(OTHER_MEMBER);
                        assertThat(event.actor()).isEqualTo(CREATOR);
                        assertThat(event.owners()).containsExactlyInAnyOrder(CREATOR, OTHER_MEMBER);
                    });
        }

        @Test
        @DisplayName("should register OwnerReturnedToMembers with the owners left after the change")
        void shouldRegisterOwnerReturnedToMembers() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);
            group.addOwner(OTHER_MEMBER, null);
            group.clearDomainEvents();

            group.returnOwnerToMembers(OTHER_MEMBER, CREATOR);

            assertThat(group.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    FreeGroupMembershipChangedEvent.OwnerReturnedToMembers.class, event -> {
                        assertThat(event.member()).isEqualTo(OTHER_MEMBER);
                        assertThat(event.actor()).isEqualTo(CREATOR);
                        assertThat(event.owners()).containsExactly(CREATOR);
                    });
        }

        @Test
        @DisplayName("isLastOwner should return true for sole owner")
        void shouldReturnTrueForLastOwner() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));

            assertThat(group.isLastOwner(CREATOR)).isTrue();
        }

        @Test
        @DisplayName("isLastOwner should return false when multiple owners exist")
        void shouldReturnFalseWhenMultipleOwners() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);
            group.addOwner(OTHER_MEMBER, null);

            assertThat(group.isLastOwner(CREATOR)).isFalse();
        }
    }

    @Nested
    @DisplayName("nonInvitable()")
    class NonInvitable {

        private static final MemberId OWNER = new MemberId(UUID.randomUUID());
        private static final MemberId MEMBER = new MemberId(UUID.randomUUID());
        private static final MemberId INVITED_BY_OWNER = new MemberId(UUID.randomUUID());
        private static final MemberId INVITED_BY_MEMBER = new MemberId(UUID.randomUUID());
        private static final MemberId REJECTED = new MemberId(UUID.randomUUID());
        private static final MemberId CANCELLED = new MemberId(UUID.randomUUID());
        private static final MemberId OUTSIDER = new MemberId(UUID.randomUUID());

        private static FreeGroup group() {
            FreeGroup group = FreeGroup.reconstruct(new FreeGroupId(UUID.randomUUID()), "Test Group", Set.of(OWNER),
                    Set.of(GroupMembership.of(MEMBER)), Set.of(), Set.of(Authority.GROUPS_INVITATIONS), null);
            group.invite(OWNER, Set.of(INVITED_BY_OWNER, REJECTED, CANCELLED));
            group.invite(MEMBER, Set.of(INVITED_BY_MEMBER));
            group.rejectInvitation(invitationOf(group, REJECTED), REJECTED, null);
            group.cancelInvitation(invitationOf(group, CANCELLED), OWNER, null);
            return group;
        }

        private static InvitationId invitationOf(FreeGroup group, MemberId invitee) {
            return group.getPendingInvitations().stream()
                    .filter(invitation -> invitation.isForMember(invitee))
                    .findFirst().orElseThrow().getId();
        }

        @Test
        @DisplayName("contains owners, members and the invitees of pending invitations from any inviter")
        void containsOwnersMembersAndPendingInvitees() {
            assertThat(group().nonInvitable())
                    .containsExactlyInAnyOrder(OWNER, MEMBER, INVITED_BY_OWNER, INVITED_BY_MEMBER);
        }

        static Stream<MemberId> fixtures() {
            return Stream.of(OWNER, MEMBER, INVITED_BY_OWNER, INVITED_BY_MEMBER, REJECTED, CANCELLED, OUTSIDER);
        }

        @ParameterizedTest
        @MethodSource("fixtures")
        @DisplayName("contains exactly those an invitation is rejected for")
        void matchesInviteRule(MemberId candidate) {
            FreeGroup group = group();
            boolean listed = group.nonInvitable().contains(candidate);

            Throwable rejection = catchThrowable(() -> group.invite(OWNER, Set.of(candidate)));

            if (listed) {
                assertThat(rejection).isInstanceOfAny(CannotInviteExistingMemberException.class,
                        DuplicatePendingInvitationException.class);
            } else {
                assertThat(rejection).isNull();
            }
        }
    }

    @Nested
    @DisplayName("invite()")
    class InviteMethod {

        @Test
        @DisplayName("should create pending invitation when inviting a member")
        void shouldCreatePendingInvitationForMember() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));

            group.invite(CREATOR, Set.of(OTHER_MEMBER));

            List<Invitation> pending = group.getPendingInvitations();
            assertThat(pending).hasSize(1);
            assertThat(pending.get(0).getInvitedMember()).isEqualTo(OTHER_MEMBER);
            assertThat(pending.get(0).getInvitedBy()).isEqualTo(CREATOR);
            assertThat(pending.get(0).getStatus()).isEqualTo(InvitationStatus.PENDING);
        }

        @Test
        @DisplayName("should record a member as the inviter when the group delegates inviting")
        void shouldRecordMemberAsInviterWhenDelegated() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup(
                    "Open", CREATOR, Set.of(Authority.GROUPS_INVITATIONS)));
            addMemberViaInvitation(group, OTHER_MEMBER);

            group.invite(OTHER_MEMBER, Set.of(ANOTHER_MEMBER));

            assertThat(group.getPendingInvitations()).singleElement().satisfies(invitation -> {
                assertThat(invitation.getInvitedMember()).isEqualTo(ANOTHER_MEMBER);
                assertThat(invitation.getInvitedBy()).isEqualTo(OTHER_MEMBER);
            });
        }

        @Test
        @DisplayName("should create a pending invitation for each of three invitees")
        void shouldCreateInvitationsForAllInvitees() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            MemberId third = new MemberId(UUID.randomUUID());

            group.invite(CREATOR, Set.of(OTHER_MEMBER, ANOTHER_MEMBER, third));

            assertThat(group.getPendingInvitations())
                    .extracting(Invitation::getInvitedMember)
                    .containsExactlyInAnyOrder(OTHER_MEMBER, ANOTHER_MEMBER, third);
        }

        @Test
        @DisplayName("should name the invalid invitee and create no invitation when one of several is invalid")
        void shouldCreateNothingWhenOneInviteeIsInvalid() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));

            assertThatThrownBy(() -> group.invite(CREATOR, Set.of(OTHER_MEMBER, ANOTHER_MEMBER, CREATOR)))
                    .isInstanceOfSatisfying(CannotInviteExistingMemberException.class,
                            ex -> assertThat(ex.getMemberId()).isEqualTo(CREATOR));

            assertThat(group.getPendingInvitations()).isEmpty();
        }

        @Test
        @DisplayName("should throw when inviting an existing member")
        void shouldThrowWhenInvitingExistingMember() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);

            assertThatThrownBy(() -> group.invite(CREATOR, Set.of(OTHER_MEMBER)))
                    .isInstanceOf(CannotInviteExistingMemberException.class)
                    .hasMessageContaining(OTHER_MEMBER.toString());
        }

        @Test
        @DisplayName("should throw when inviting an owner")
        void shouldThrowWhenInvitingOwner() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));

            assertThatThrownBy(() -> group.invite(CREATOR, Set.of(CREATOR)))
                    .isInstanceOf(CannotInviteExistingMemberException.class);
        }

        @Test
        @DisplayName("should throw when inviting a member who already has a pending invitation")
        void shouldThrowWhenDuplicatePendingInvitation() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));

            assertThatThrownBy(() -> group.invite(CREATOR, Set.of(OTHER_MEMBER)))
                    .isInstanceOf(DuplicatePendingInvitationException.class);
        }

        @Test
        @DisplayName("should allow re-inviting a member whose previous invitation was rejected")
        void shouldAllowReInviteAfterRejection() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId firstInvitationId = group.getPendingInvitations().get(0).getId();
            group.rejectInvitation(firstInvitationId, OTHER_MEMBER, null);

            group.invite(CREATOR, Set.of(OTHER_MEMBER));

            List<Invitation> pending = group.getPendingInvitations();
            assertThat(pending).hasSize(1);
            assertThat(pending.get(0).getInvitedMember()).isEqualTo(OTHER_MEMBER);
        }
    }

    @Nested
    @DisplayName("membership-changing operations register exactly one event")
    class EveryMembershipChangeRegistersAnEvent {

        private static final MemberId INVITEE = new MemberId(UUID.fromString("44444444-4444-4444-4444-444444444444"));

        private FreeGroup groupWithPendingInvitationMemberAndCoOwner() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);
            addMemberViaInvitation(group, ANOTHER_MEMBER);
            group.addOwner(ANOTHER_MEMBER, CREATOR);
            group.invite(CREATOR, Set.of(INVITEE));
            group.clearDomainEvents();
            return group;
        }

        private static InvitationId pendingInvitation(FreeGroup group) {
            return group.getPendingInvitations().getFirst().getId();
        }

        static Stream<Arguments> operations() {
            return Stream.of(
                    Arguments.of("invite", (Consumer<FreeGroup>) g -> g.invite(CREATOR, Set.of(new MemberId(UUID.randomUUID()))),
                            FreeGroupInvitationEvent.Created.class),
                    Arguments.of("acceptInvitation", (Consumer<FreeGroup>) g -> g.acceptInvitation(pendingInvitation(g), INVITEE),
                            FreeGroupInvitationEvent.Accepted.class),
                    Arguments.of("rejectInvitation", (Consumer<FreeGroup>) g -> g.rejectInvitation(pendingInvitation(g), INVITEE, null),
                            FreeGroupInvitationEvent.Rejected.class),
                    Arguments.of("cancelInvitation", (Consumer<FreeGroup>) g -> g.cancelInvitation(pendingInvitation(g), CREATOR, "důvod"),
                            FreeGroupInvitationEvent.Cancelled.class),
                    Arguments.of("removeMember (removal)", (Consumer<FreeGroup>) g -> g.removeMember(OTHER_MEMBER, CREATOR, null),
                            FreeGroupMembershipChangedEvent.MemberRemoved.class),
                    Arguments.of("removeMember (leaving)", (Consumer<FreeGroup>) g -> g.removeMember(OTHER_MEMBER, OTHER_MEMBER, null),
                            FreeGroupMembershipChangedEvent.MemberLeft.class),
                    Arguments.of("addOwner", (Consumer<FreeGroup>) g -> g.addOwner(OTHER_MEMBER, CREATOR),
                            FreeGroupMembershipChangedEvent.OwnerPromoted.class),
                    Arguments.of("returnOwnerToMembers", (Consumer<FreeGroup>) g -> g.returnOwnerToMembers(ANOTHER_MEMBER, CREATOR),
                            FreeGroupMembershipChangedEvent.OwnerReturnedToMembers.class),
                    Arguments.of("markDeleted", (Consumer<FreeGroup>) g -> g.markDeleted(CREATOR),
                            FreeGroupDeletedEvent.class));
        }

        @Test
        void markDeletedSnapshotsEveryoneTheDeletionConcerns() {
            FreeGroup group = groupWithPendingInvitationMemberAndCoOwner();

            group.markDeleted(null);

            assertThat(group.getDomainEvents()).singleElement().isInstanceOfSatisfying(FreeGroupDeletedEvent.class,
                    event -> {
                        assertThat(event.group()).isEqualTo(group.getId());
                        assertThat(event.groupName()).isEqualTo("Test Group");
                        assertThat(event.actor()).isNull();
                        assertThat(event.owners()).containsExactlyInAnyOrder(CREATOR, ANOTHER_MEMBER);
                        assertThat(event.members()).containsExactly(OTHER_MEMBER);
                        assertThat(event.pendingInvitees()).containsExactly(INVITEE);
                    });
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("operations")
        void registersExactlyOneEventOfTheExpectedType(String ignored, Consumer<FreeGroup> operation,
                                                       Class<?> expectedEvent) {
            FreeGroup group = groupWithPendingInvitationMemberAndCoOwner();

            operation.accept(group);

            assertThat(group.getDomainEvents()).singleElement().isInstanceOf(expectedEvent);
        }
    }

    @Nested
    @DisplayName("invitation events")
    class InvitationEvents {

        @Test
        @DisplayName("invite registers Created per invitee with group name and inviter")
        void inviteRegistersCreatedPerInvitee() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));

            group.invite(CREATOR, Set.of(OTHER_MEMBER, ANOTHER_MEMBER));

            assertThat(group.getDomainEvents())
                    .allSatisfy(e -> assertThat(e).isInstanceOf(FreeGroupInvitationEvent.Created.class))
                    .extracting(e -> (FreeGroupInvitationEvent.Created) e)
                    .extracting(FreeGroupInvitationEvent.Created::invitee)
                    .containsExactlyInAnyOrder(OTHER_MEMBER, ANOTHER_MEMBER);
            assertThat(group.getDomainEvents())
                    .extracting(e -> (FreeGroupInvitationEvent.Created) e)
                    .allSatisfy(e -> {
                        assertThat(e.group()).isEqualTo(group.getId());
                        assertThat(e.groupName()).isEqualTo("Test Group");
                        assertThat(e.invitedBy()).isEqualTo(CREATOR);
                        assertThat(e.eventId()).isNotNull();
                        assertThat(e.occurredAt()).isNotNull();
                    });
        }

        @Test
        @DisplayName("a rejected invite registers no event")
        void rejectedInviteRegistersNothing() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));

            assertThatThrownBy(() -> group.invite(CREATOR, Set.of(OTHER_MEMBER, CREATOR)))
                    .isInstanceOf(CannotInviteExistingMemberException.class);

            assertThat(group.getDomainEvents()).isEmpty();
        }

        @Test
        @DisplayName("cancelInvitation registers Cancelled with actor, reason and owners snapshot")
        void cancelRegistersCancelledWithActor() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            group.clearDomainEvents();

            group.cancelInvitation(group.getPendingInvitations().get(0).getId(), CREATOR, "Changed plans");

            assertThat(group.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    FreeGroupInvitationEvent.Cancelled.class, e -> {
                        assertThat(e.invitee()).isEqualTo(OTHER_MEMBER);
                        assertThat(e.actor()).isEqualTo(CREATOR);
                        assertThat(e.reason()).isEqualTo("Changed plans");
                        assertThat(e.owners()).containsExactly(CREATOR);
                        assertThat(e.groupName()).isEqualTo("Test Group");
                    });
        }

        @Test
        @DisplayName("acceptInvitation registers Accepted with the owners snapshot")
        void acceptRegistersAccepted() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            group.clearDomainEvents();

            group.acceptInvitation(group.getPendingInvitations().get(0).getId(), OTHER_MEMBER);

            assertThat(group.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    FreeGroupInvitationEvent.Accepted.class, e -> {
                        assertThat(e.invitee()).isEqualTo(OTHER_MEMBER);
                        assertThat(e.owners()).containsExactly(CREATOR);
                        assertThat(e.groupName()).isEqualTo("Test Group");
                        assertThat(e.group()).isEqualTo(group.getId());
                    });
        }

        @Test
        @DisplayName("rejectInvitation registers Rejected with inviter, reason and owners snapshot")
        void rejectRegistersRejected() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            group.clearDomainEvents();

            group.rejectInvitation(group.getPendingInvitations().get(0).getId(), OTHER_MEMBER, "No time");

            assertThat(group.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    FreeGroupInvitationEvent.Rejected.class, e -> {
                        assertThat(e.invitee()).isEqualTo(OTHER_MEMBER);
                        assertThat(e.invitedBy()).isEqualTo(CREATOR);
                        assertThat(e.reason()).isEqualTo("No time");
                        assertThat(e.owners()).containsExactly(CREATOR);
                        assertThat(e.groupName()).isEqualTo("Test Group");
                    });
        }

        @Test
        @DisplayName("cancelInvitation without actor registers Cancelled without actor")
        void cancelWithoutActor() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            group.clearDomainEvents();

            group.cancelInvitation(group.getPendingInvitations().get(0).getId(), null, "Member deactivated");

            assertThat(group.getDomainEvents()).singleElement().isInstanceOfSatisfying(
                    FreeGroupInvitationEvent.Cancelled.class, e -> assertThat(e.actor()).isNull());
        }
    }

    @Nested
    @DisplayName("acceptInvitation(InvitationId, MemberId)")
    class AcceptInvitationWithMember {

        @Test
        @DisplayName("should add member to group when the correct invited member accepts")
        void shouldAddMemberWhenInvitedMemberAccepts() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();

            group.acceptInvitation(invitationId, OTHER_MEMBER);

            assertThat(group.hasMember(OTHER_MEMBER)).isTrue();
            assertThat(group.getPendingInvitations()).isEmpty();
            assertThat(group.getInvitations()).singleElement()
                    .extracting(Invitation::getStatus).isEqualTo(InvitationStatus.ACCEPTED);
        }

        @Test
        @DisplayName("should throw NotInvitedMemberException when a different member tries to accept")
        void shouldThrowWhenNonInvitedMemberAccepts() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();

            assertThatThrownBy(() -> group.acceptInvitation(invitationId, ANOTHER_MEMBER))
                    .isInstanceOf(NotInvitedMemberException.class);
        }
    }

    @Nested
    @DisplayName("rejectInvitation(InvitationId, MemberId, reason)")
    class RejectInvitationWithMember {

        @Test
        @DisplayName("should reject invitation when the correct invited member rejects")
        void shouldRejectInvitationWhenInvitedMemberRejects() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();

            group.rejectInvitation(invitationId, OTHER_MEMBER, null);

            assertThat(group.hasMember(OTHER_MEMBER)).isFalse();
            assertThat(group.getPendingInvitations()).isEmpty();
            assertThat(group.getInvitations()).singleElement()
                    .extracting(Invitation::getStatus).isEqualTo(InvitationStatus.REJECTED);
        }

        @Test
        @DisplayName("should throw NotInvitedMemberException when a different member tries to reject")
        void shouldThrowWhenNonInvitedMemberRejects() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();

            assertThatThrownBy(() -> group.rejectInvitation(invitationId, ANOTHER_MEMBER, null))
                    .isInstanceOf(NotInvitedMemberException.class);
        }
    }

    @Nested
    @DisplayName("getPendingInvitations()")
    class GetPendingInvitationsMethod {

        @Test
        @DisplayName("should return only pending invitations, excluding accepted and rejected")
        void shouldReturnOnlyPendingInvitations() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            group.invite(CREATOR, Set.of(ANOTHER_MEMBER));
            InvitationId pendingId = group.getPendingInvitations().stream()
                    .filter(inv -> inv.getInvitedMember().equals(OTHER_MEMBER))
                    .findFirst().orElseThrow().getId();
            group.acceptInvitation(pendingId, OTHER_MEMBER);

            List<Invitation> pending = group.getPendingInvitations();

            assertThat(pending).hasSize(1);
            assertThat(pending.get(0).getInvitedMember()).isEqualTo(ANOTHER_MEMBER);
        }
    }

    @Nested
    @DisplayName("isInvitedMember(MemberId, InvitationId)")
    class IsInvitedMemberMethod {

        @Test
        @DisplayName("should return true when invitation belongs to the given member")
        void shouldReturnTrueForCorrectMember() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();

            assertThat(group.isInvitedMember(OTHER_MEMBER, invitationId)).isTrue();
        }

        @Test
        @DisplayName("should return false when invitation belongs to a different member")
        void shouldReturnFalseForWrongMember() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();

            assertThat(group.isInvitedMember(ANOTHER_MEMBER, invitationId)).isFalse();
        }

        @Test
        @DisplayName("should return false for an unknown invitation ID")
        void shouldReturnFalseForUnknownInvitationId() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));

            assertThat(group.isInvitedMember(OTHER_MEMBER, InvitationId.newId())).isFalse();
        }
    }

    @Nested
    @DisplayName("isOwner() and hasMember()")
    class QueryMethods {

        @Test
        @DisplayName("should return true for owner")
        void shouldReturnTrueForOwner() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));

            assertThat(group.isOwner(CREATOR)).isTrue();
        }

        @Test
        @DisplayName("should return false for non-owner")
        void shouldReturnFalseForNonOwner() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);

            assertThat(group.isOwner(OTHER_MEMBER)).isFalse();
        }

        @Test
        @DisplayName("should return true for member added via invitation")
        void shouldReturnTrueForMember() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);

            assertThat(group.hasMember(OTHER_MEMBER)).isTrue();
        }

        @Test
        @DisplayName("should return false for non-member")
        void shouldReturnFalseForNonMember() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));

            assertThat(group.hasMember(OTHER_MEMBER)).isFalse();
        }
    }

    @Nested
    @DisplayName("cancelInvitation()")
    class CancelInvitationMethod {

        @Test
        @DisplayName("should cancel pending invitation with reason")
        void shouldCancelPendingInvitationWithReason() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();

            group.cancelInvitation(invitationId, CREATOR, "Changed plans");

            Invitation invitation = group.getInvitations().stream()
                    .filter(inv -> inv.getId().equals(invitationId))
                    .findFirst().orElseThrow();
            assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.CANCELLED);
            assertThat(invitation.getCancelledAt()).isPresent();
            assertThat(invitation.getCancelledBy()).contains(CREATOR);
            assertThat(invitation.getCancellationReason()).contains("Changed plans");
            assertThat(group.getPendingInvitations()).isEmpty();
        }

        @Test
        @DisplayName("should cancel pending invitation without reason — reason stays null")
        void shouldCancelPendingInvitationWithoutReason() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();

            group.cancelInvitation(invitationId, CREATOR, null);

            Invitation invitation = group.getInvitations().stream()
                    .filter(inv -> inv.getId().equals(invitationId))
                    .findFirst().orElseThrow();
            assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.CANCELLED);
            assertThat(invitation.getCancelledAt()).isPresent();
            assertThat(invitation.getCancellationReason()).isEmpty();
        }

        @Test
        @DisplayName("should record no actor when cancelled by the system")
        void shouldRecordNoActorForSystemCancellation() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();

            group.cancelInvitation(invitationId, null, "Member deactivated");

            assertThat(group.getInvitations().iterator().next().getCancelledBy()).isEmpty();
        }

        @Test
        @DisplayName("should throw InvitationNotCancellableException when cancelling an ACCEPTED invitation")
        void shouldThrowWhenCancellingAcceptedInvitation() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();
            group.acceptInvitation(invitationId, OTHER_MEMBER);

            assertThatThrownBy(() -> group.cancelInvitation(invitationId, CREATOR, null))
                    .isInstanceOf(InvitationNotCancellableException.class);
        }

        @Test
        @DisplayName("should throw InvitationNotCancellableException when cancelling a REJECTED invitation")
        void shouldThrowWhenCancellingRejectedInvitation() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();
            group.rejectInvitation(invitationId, OTHER_MEMBER, null);

            assertThatThrownBy(() -> group.cancelInvitation(invitationId, CREATOR, null))
                    .isInstanceOf(InvitationNotCancellableException.class);
        }

        @Test
        @DisplayName("should throw InvitationNotCancellableException when cancelling an already CANCELLED invitation")
        void shouldThrowWhenCancellingAlreadyCancelledInvitation() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();
            group.cancelInvitation(invitationId, CREATOR, null);

            assertThatThrownBy(() -> group.cancelInvitation(invitationId, CREATOR, null))
                    .isInstanceOf(InvitationNotCancellableException.class);
        }

        @Test
        @DisplayName("should let a member who sent the invitation cancel it")
        void shouldLetInviterCancelOwnInvitation() {
            FreeGroup group = groupWithMemberInviting();
            group.invite(OTHER_MEMBER, Set.of(ANOTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();

            group.cancelInvitation(invitationId, OTHER_MEMBER, null);

            assertThat(group.getPendingInvitations()).isEmpty();
        }

        @Test
        @DisplayName("should not let a member cancel an invitation sent by the owner")
        void shouldNotLetMemberCancelOwnersInvitation() {
            FreeGroup group = groupWithMemberInviting();
            group.invite(CREATOR, Set.of(ANOTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();

            assertThatThrownBy(() -> group.cancelInvitation(invitationId, OTHER_MEMBER, null))
                    .isInstanceOf(InsufficientAuthorityException.class);
            assertThat(group.getPendingInvitations()).hasSize(1);
        }

        @Test
        @DisplayName("should not let a member cancel an invitation sent by another member")
        void shouldNotLetMemberCancelAnotherMembersInvitation() {
            FreeGroup group = groupWithMemberInviting();
            addMemberViaInvitation(group, ANOTHER_MEMBER);
            group.invite(ANOTHER_MEMBER, Set.of(new MemberId(UUID.randomUUID())));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();

            assertThatThrownBy(() -> group.cancelInvitation(invitationId, OTHER_MEMBER, null))
                    .isInstanceOf(InsufficientAuthorityException.class);
        }

        @Test
        @DisplayName("should let an owner cancel an invitation sent by a member")
        void shouldLetOwnerCancelMembersInvitation() {
            FreeGroup group = groupWithMemberInviting();
            group.invite(OTHER_MEMBER, Set.of(ANOTHER_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();

            group.cancelInvitation(invitationId, CREATOR, null);

            assertThat(group.getPendingInvitations()).isEmpty();
        }

        private FreeGroup groupWithMemberInviting() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup(
                    "Open", CREATOR, Set.of(Authority.GROUPS_INVITATIONS)));
            addMemberViaInvitation(group, OTHER_MEMBER);
            return group;
        }

        @Test
        @DisplayName("should allow re-inviting a member after their previous invitation was cancelled")
        void shouldAllowReInviteAfterCancellation() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(OTHER_MEMBER));
            InvitationId firstId = group.getPendingInvitations().get(0).getId();
            group.cancelInvitation(firstId, CREATOR, null);

            group.invite(CREATOR, Set.of(OTHER_MEMBER));

            List<Invitation> pending = group.getPendingInvitations();
            assertThat(pending).hasSize(1);
            assertThat(pending.get(0).getInvitedMember()).isEqualTo(OTHER_MEMBER);
        }
    }

    @Nested
    @DisplayName("pendingInvitationsVisibleTo()")
    class PendingInvitationsVisibleToMethod {

        private final MemberId invitee1 = new MemberId(UUID.randomUUID());
        private final MemberId invitee2 = new MemberId(UUID.randomUUID());

        private FreeGroup groupWithInvitationsFromOwnerAndMember() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup(
                    "Open", CREATOR, Set.of(Authority.GROUPS_INVITATIONS)));
            addMemberViaInvitation(group, OTHER_MEMBER);
            group.invite(CREATOR, Set.of(invitee1));
            group.invite(OTHER_MEMBER, Set.of(invitee2));
            return group;
        }

        @Test
        @DisplayName("owner sees every pending invitation")
        void ownerSeesAll() {
            FreeGroup group = groupWithInvitationsFromOwnerAndMember();

            assertThat(group.pendingInvitationsVisibleTo(CREATOR))
                    .extracting(Invitation::getInvitedMember).containsExactlyInAnyOrder(invitee1, invitee2);
        }

        @Test
        @DisplayName("member sees only the invitations they sent")
        void memberSeesOwn() {
            FreeGroup group = groupWithInvitationsFromOwnerAndMember();

            assertThat(group.pendingInvitationsVisibleTo(OTHER_MEMBER))
                    .extracting(Invitation::getInvitedMember).containsExactly(invitee2);
        }
    }

    @Nested
    @DisplayName("canRemoveOwner()")
    class CanRemoveOwnerMethod {

        @Test
        @DisplayName("should be false for the only owner")
        void falseForSoleOwner() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Group", CREATOR, Set.of()));

            assertThat(group.canRemoveOwner()).isFalse();
        }

        @Test
        @DisplayName("should be true when there are several owners")
        void trueForMultipleOwners() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Group", CREATOR, Set.of()));
            addMemberViaInvitation(group, OTHER_MEMBER);
            group.addOwner(OTHER_MEMBER, null);

            assertThat(group.canRemoveOwner()).isTrue();
        }
    }

    private static void addMemberViaInvitation(FreeGroup group, MemberId member) {
        group.invite(CREATOR, Set.of(member));
        InvitationId invitationId = group.getPendingInvitations().stream()
                .filter(inv -> inv.getInvitedMember().equals(member))
                .findFirst().orElseThrow().getId();
        group.acceptInvitation(invitationId, member);
    }
}
