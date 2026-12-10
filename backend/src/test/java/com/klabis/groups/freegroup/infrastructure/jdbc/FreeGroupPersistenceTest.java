package com.klabis.groups.freegroup.infrastructure.jdbc;

import com.klabis.CleanupTestData;
import com.klabis.common.users.Authority;
import com.klabis.groups.freegroup.FreeGroupDeletedEvent;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.domain.*;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.Repository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.context.jdbc.Sql;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("FreeGroup JDBC Persistence Tests")
@DataJdbcTest(includeFilters = @ComponentScan.Filter(
        type = FilterType.ANNOTATION,
        value = {Repository.class}))
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@RecordApplicationEvents
@CleanupTestData
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = {
        "INSERT INTO members.members (id, registration_number, first_name, last_name, date_of_birth, nationality, gender, email, phone, street, city, postal_code, country, is_active, created_at, created_by, modified_at, modified_by, version) VALUES ('11111111-1111-1111-1111-111111111111', 'TEST001', 'Owner', 'One', '1985-01-01', 'CZ', 'FEMALE', 'owner1@example.com', '+420111111111', 'Street 1', 'City', '11000', 'CZ', true, CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, 'test', 0)",
        "INSERT INTO members.members (id, registration_number, first_name, last_name, date_of_birth, nationality, gender, email, phone, street, city, postal_code, country, is_active, created_at, created_by, modified_at, modified_by, version) VALUES ('22222222-2222-2222-2222-222222222222', 'TEST002', 'Member', 'Two', '1990-06-15', 'CZ', 'MALE', 'member2@example.com', '+420222222222', 'Street 2', 'City', '11000', 'CZ', true, CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, 'test', 0)",
        "INSERT INTO members.members (id, registration_number, first_name, last_name, date_of_birth, nationality, gender, email, phone, street, city, postal_code, country, is_active, created_at, created_by, modified_at, modified_by, version) VALUES ('33333333-3333-3333-3333-333333333333', 'TEST003', 'Invited', 'Three', '1995-03-20', 'CZ', 'MALE', 'invited3@example.com', '+420333333333', 'Street 3', 'City', '11000', 'CZ', true, CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, 'test', 0)"
})
class FreeGroupPersistenceTest {

    @Autowired
    private FreeGroupRepository freeGroupRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ApplicationEvents applicationEvents;

    private static final MemberId CREATOR = new MemberId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final MemberId MEMBER_A = new MemberId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final MemberId INVITED_MEMBER = new MemberId(UUID.fromString("33333333-3333-3333-3333-333333333333"));

    @Nested
    @DisplayName("save() and findById() — round-trip")
    class SaveAndFindById {

        @Test
        @DisplayName("should save and retrieve basic group")
        void shouldSaveAndRetrieveGroup() {
            FreeGroup group = FreeGroup.create(
                    new FreeGroup.CreateFreeGroup("Orienteering Friends", CREATOR, Set.of()));

            FreeGroup saved = freeGroupRepository.save(group);
            Optional<FreeGroup> found = freeGroupRepository.findById(saved.getId());

            assertThat(found).isPresent();
            FreeGroup retrieved = found.get();
            assertThat(retrieved.getId()).isEqualTo(saved.getId());
            assertThat(retrieved.getName()).isEqualTo("Orienteering Friends");
            assertThat(retrieved.getOwners()).containsExactly(CREATOR);
            assertThat(retrieved.hasMember(CREATOR)).isFalse();
            assertThat(retrieved.isOwner(CREATOR)).isTrue();
            assertThat(retrieved.getAuditMetadata()).isNotNull();
        }

        @Test
        @DisplayName("should return empty when group not found")
        void shouldReturnEmptyWhenGroupNotFound() {
            Optional<FreeGroup> found = freeGroupRepository.findById(new FreeGroupId(UUID.randomUUID()));

            assertThat(found).isEmpty();
        }

        @Test
        @DisplayName("should persist audit metadata after save")
        void shouldPersistAuditMetadataAfterSave() {
            FreeGroup group = FreeGroup.create(
                    new FreeGroup.CreateFreeGroup("Audit Test", CREATOR, Set.of()));

            FreeGroup saved = freeGroupRepository.save(group);

            assertThat(saved.getAuditMetadata()).isNotNull();
            assertThat(saved.getCreatedAt()).isNotNull();
        }
    }

    @Nested
    @DisplayName("findAll() / findOne() with owner filter")
    class OwnerFilter {

        @Test
        @DisplayName("should find only groups the member owns, not groups they merely belong to")
        void shouldFindOnlyOwnedGroups() {
            freeGroupRepository.save(FreeGroup.create(new FreeGroup.CreateFreeGroup("Owned", MEMBER_A, Set.of())));
            FreeGroup joined = FreeGroup.create(new FreeGroup.CreateFreeGroup("Joined", CREATOR, Set.of()));
            joined.invite(CREATOR, Set.of(MEMBER_A));
            joined.acceptInvitation(joined.getPendingInvitations().get(0).getId(), MEMBER_A);
            freeGroupRepository.save(joined);

            List<FreeGroup> result = freeGroupRepository.findAll(FreeGroupFilter.all().withOwnerIs(MEMBER_A));

            assertThat(result).extracting(FreeGroup::getName).containsExactly("Owned");
        }

        @Test
        @DisplayName("should return empty when the member owns no group")
        void shouldReturnEmptyWhenNoOwnedGroup() {
            freeGroupRepository.save(FreeGroup.create(new FreeGroup.CreateFreeGroup("Other", CREATOR, Set.of())));

            assertThat(freeGroupRepository.findAll(FreeGroupFilter.all().withOwnerIs(INVITED_MEMBER))).isEmpty();
            assertThat(freeGroupRepository.findOne(FreeGroupFilter.all().withOwnerIs(INVITED_MEMBER))).isEmpty();
            assertThat(freeGroupRepository.exists(FreeGroupFilter.all().withOwnerIs(CREATOR))).isTrue();
        }

        @Test
        @DisplayName("should reject combining the owner filter with another participant filter")
        void shouldRejectCombinedFilters() {
            FreeGroupFilter combined = FreeGroupFilter.all().withOwnerIs(CREATOR).withOwnerOrMemberIs(CREATOR);

            assertThatThrownBy(() -> freeGroupRepository.findAll(combined))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("save() with delegated authorities — round-trip")
    class DelegatedAuthoritiesRoundTrip {

        @Test
        @DisplayName("should persist and retrieve delegated authorities")
        void shouldPersistDelegatedAuthorities() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup(
                    "Delegating", CREATOR, Set.of(Authority.MEMBERS_EDIT_PROFILE)));

            freeGroupRepository.save(group);
            FreeGroup retrieved = freeGroupRepository.findById(group.getId()).orElseThrow();

            assertThat(retrieved.delegatedAuthorities()).containsExactly(Authority.MEMBERS_EDIT_PROFILE);
        }

        @Test
        @DisplayName("should retrieve an empty set for a group that delegates nothing")
        void shouldRetrieveEmptySet() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Plain", CREATOR, Set.of()));

            freeGroupRepository.save(group);
            FreeGroup retrieved = freeGroupRepository.findById(group.getId()).orElseThrow();

            assertThat(retrieved.delegatedAuthorities()).isEmpty();
        }

        @Test
        @DisplayName("should keep delegated authorities when the group is saved again")
        void shouldKeepDelegatedAuthoritiesOnResave() {
            FreeGroup group = freeGroupRepository.save(FreeGroup.create(new FreeGroup.CreateFreeGroup(
                    "Delegating", CREATOR, Set.of(Authority.MEMBERS_EDIT_PROFILE))));
            group.rename("Renamed");

            freeGroupRepository.save(group);
            FreeGroup retrieved = freeGroupRepository.findById(group.getId()).orElseThrow();

            assertThat(retrieved.getName()).isEqualTo("Renamed");
            assertThat(retrieved.delegatedAuthorities()).containsExactly(Authority.MEMBERS_EDIT_PROFILE);
        }
    }

    @Nested
    @DisplayName("save() with membersMayInvite — round-trip")
    class MembersMayInviteRoundTrip {

        @Test
        @DisplayName("should persist and retrieve that members may invite")
        void shouldPersistMembersMayInvite() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Open", CREATOR, Set.of(), true));

            freeGroupRepository.save(group);

            assertThat(freeGroupRepository.findById(group.getId()).orElseThrow().membersMayInvite()).isTrue();
        }

        @Test
        @DisplayName("should retrieve that members may not invite by default")
        void shouldRetrieveDefault() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Closed", CREATOR, Set.of()));

            freeGroupRepository.save(group);

            assertThat(freeGroupRepository.findById(group.getId()).orElseThrow().membersMayInvite()).isFalse();
        }

        @Test
        @DisplayName("should keep the setting when the group is saved again")
        void shouldKeepSettingOnResave() {
            FreeGroup group = freeGroupRepository.save(
                    FreeGroup.create(new FreeGroup.CreateFreeGroup("Open", CREATOR, Set.of(), true)));
            group.rename("Renamed");

            freeGroupRepository.save(group);

            FreeGroup retrieved = freeGroupRepository.findById(group.getId()).orElseThrow();
            assertThat(retrieved.getName()).isEqualTo("Renamed");
            assertThat(retrieved.membersMayInvite()).isTrue();
        }
    }

    @Nested
    @DisplayName("save() with invitations — round-trip")
    class InvitationRoundTrip {

        @Test
        @DisplayName("should persist and retrieve pending invitation")
        void shouldPersistAndRetrievePendingInvitation() {
            FreeGroup group = FreeGroup.create(
                    new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(INVITED_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();

            freeGroupRepository.save(group);
            FreeGroup retrieved = freeGroupRepository.findById(group.getId()).orElseThrow();

            assertThat(retrieved.getPendingInvitations()).hasSize(1);
            assertThat(retrieved.isInvitedMember(INVITED_MEMBER, invitationId)).isTrue();
            Invitation invitation = retrieved.getPendingInvitations().get(0);
            assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.PENDING);
            assertThat(invitation.getInvitedMember()).isEqualTo(INVITED_MEMBER);
            assertThat(invitation.getInvitedBy()).isEqualTo(CREATOR);
        }

        @Test
        @DisplayName("should persist accepted invitation and new member")
        void shouldPersistAcceptedInvitationAndNewMember() {
            FreeGroup group = FreeGroup.create(
                    new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(INVITED_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();
            group.acceptInvitation(invitationId, INVITED_MEMBER);
            freeGroupRepository.save(group);

            FreeGroup retrieved = freeGroupRepository.findById(group.getId()).orElseThrow();

            assertThat(retrieved.hasMember(INVITED_MEMBER)).isTrue();
            assertThat(retrieved.getPendingInvitations()).isEmpty();
            Invitation accepted = retrieved.getInvitations().stream()
                    .filter(inv -> inv.getId().equals(invitationId))
                    .findFirst().orElseThrow();
            assertThat(accepted.getStatus()).isEqualTo(InvitationStatus.ACCEPTED);
        }

        @Test
        @DisplayName("should persist rejected invitation without adding member")
        void shouldPersistRejectedInvitationWithoutAddingMember() {
            FreeGroup group = FreeGroup.create(
                    new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(INVITED_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();
            group.rejectInvitation(invitationId, INVITED_MEMBER, null);
            freeGroupRepository.save(group);

            FreeGroup retrieved = freeGroupRepository.findById(group.getId()).orElseThrow();

            assertThat(retrieved.hasMember(INVITED_MEMBER)).isFalse();
            assertThat(retrieved.getPendingInvitations()).isEmpty();
            Invitation rejected = retrieved.getInvitations().stream()
                    .filter(inv -> inv.getId().equals(invitationId))
                    .findFirst().orElseThrow();
            assertThat(rejected.getStatus()).isEqualTo(InvitationStatus.REJECTED);
        }

        @Test
        @DisplayName("should persist and restore cancelled invitation")
        void shouldPersistAndRestoreCancelledInvitation() {
            FreeGroup group = FreeGroup.create(
                    new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(INVITED_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();
            group.cancelInvitation(invitationId, CREATOR, "No longer needed");
            freeGroupRepository.save(group);

            FreeGroup retrieved = freeGroupRepository.findById(group.getId()).orElseThrow();

            assertThat(retrieved.hasMember(INVITED_MEMBER)).isFalse();
            assertThat(retrieved.getPendingInvitations()).isEmpty();
            Invitation cancelled = retrieved.getInvitations().stream()
                    .filter(inv -> inv.getId().equals(invitationId))
                    .findFirst().orElseThrow();
            assertThat(cancelled.getStatus()).isEqualTo(InvitationStatus.CANCELLED);
            assertThat(cancelled.getCancelledAt()).isPresent();
            assertThat(cancelled.getCancelledBy()).contains(CREATOR);
            assertThat(cancelled.getCancellationReason()).contains("No longer needed");
        }

        @Test
        @DisplayName("should persist cancelled invitation without actor")
        void shouldPersistCancelledInvitationWithSystemActor() {
            FreeGroup group = FreeGroup.create(
                    new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(INVITED_MEMBER));
            InvitationId invitationId = group.getPendingInvitations().get(0).getId();
            group.cancelInvitation(invitationId, null, "Member deactivated");
            freeGroupRepository.save(group);

            FreeGroup retrieved = freeGroupRepository.findById(group.getId()).orElseThrow();

            Invitation cancelled = retrieved.getInvitations().stream()
                    .filter(inv -> inv.getId().equals(invitationId))
                    .findFirst().orElseThrow();
            assertThat(cancelled.getStatus()).isEqualTo(InvitationStatus.CANCELLED);
            assertThat(cancelled.getCancelledBy()).isEmpty();
            assertThat(cancelled.getCancellationReason()).contains("Member deactivated");
        }
    }

    @Nested
    @DisplayName("update — owner and member management")
    class UpdateOwnerAndMember {

        @Test
        @DisplayName("should persist added owner and delete their member row after save")
        void shouldPersistAddedOwner() {
            FreeGroup group = freeGroupRepository.save(
                    FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of())));
            group.invite(CREATOR, Set.of(MEMBER_A));
            group.acceptInvitation(group.getPendingInvitations().get(0).getId(), MEMBER_A);
            group.addOwner(MEMBER_A, null);
            freeGroupRepository.save(group);

            FreeGroup retrieved = freeGroupRepository.findById(group.getId()).orElseThrow();
            assertThat(retrieved.isOwner(MEMBER_A)).isTrue();
            assertThat(retrieved.hasMember(MEMBER_A)).isFalse();
            // The member row must actually be gone, not just filtered out when the aggregate is rebuilt.
            Integer memberRows = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM groups.user_group_members WHERE user_group_id = ? AND member_id = ?",
                    Integer.class, group.getId().uuid().toString(), MEMBER_A.uuid().toString());
            assertThat(memberRows).isZero();
        }

        @Test
        @DisplayName("should persist an owner returned to the members as a member after save")
        void shouldPersistOwnerReturnedToMembers() {
            FreeGroup group = FreeGroup.reconstruct(
                    new FreeGroupId(UUID.randomUUID()), "Test Group",
                    Set.of(CREATOR, MEMBER_A),
                    Set.of(),
                    Set.of(), Set.of(), null);
            group = freeGroupRepository.save(group);
            group.returnOwnerToMembers(MEMBER_A, CREATOR);
            freeGroupRepository.save(group);

            FreeGroup retrieved = freeGroupRepository.findById(group.getId()).orElseThrow();
            assertThat(retrieved.isOwner(MEMBER_A)).isFalse();
            assertThat(retrieved.hasMember(MEMBER_A)).isTrue();
        }

        @Test
        @DisplayName("should persist removed member after save")
        void shouldPersistRemovedMember() {
            FreeGroup group = freeGroupRepository.save(
                    FreeGroup.create(new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of())));
            group.invite(CREATOR, Set.of(MEMBER_A));
            group.acceptInvitation(group.getPendingInvitations().get(0).getId(), MEMBER_A);
            group = freeGroupRepository.save(group);
            group.removeMember(MEMBER_A, null, null);
            freeGroupRepository.save(group);

            FreeGroup retrieved = freeGroupRepository.findById(group.getId()).orElseThrow();
            assertThat(retrieved.hasMember(MEMBER_A)).isFalse();
        }
    }

    @Nested
    @DisplayName("delete()")
    class DeleteMethod {

        @Test
        @DisplayName("should delete group so it can no longer be found")
        void shouldDeleteGroup() {
            FreeGroup group = freeGroupRepository.save(
                    FreeGroup.create(new FreeGroup.CreateFreeGroup("To Be Deleted", CREATOR, Set.of())));
            FreeGroupId id = group.getId();

            freeGroupRepository.delete(group);

            assertThat(freeGroupRepository.findById(id)).isEmpty();
        }

        @Test
        @DisplayName("should publish the events registered by markDeleted and remove the group")
        void shouldPublishRegisteredEventsAndDeleteGroup() {
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("To Be Deleted", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(INVITED_MEMBER));
            FreeGroup saved = freeGroupRepository.save(group);
            saved.markDeleted(null);

            freeGroupRepository.delete(saved);

            assertThat(freeGroupRepository.findById(saved.getId())).isEmpty();
            assertThat(applicationEvents.stream(FreeGroupDeletedEvent.class)).singleElement().satisfies(event -> {
                assertThat(event.group()).isEqualTo(saved.getId());
                assertThat(event.groupName()).isEqualTo("To Be Deleted");
                assertThat(event.owners()).containsExactly(CREATOR);
                assertThat(event.pendingInvitees()).containsExactly(INVITED_MEMBER);
            });
            assertThat(saved.getDomainEvents()).isEmpty();
        }
    }

    @Nested
    @DisplayName("findAll(FreeGroupFilter) — owner or member filter")
    class FindAllWithOwnerOrMemberFilter {

        @Test
        @DisplayName("should find groups where member is owner")
        void shouldFindGroupsWhereOwner() {
            freeGroupRepository.save(
                    FreeGroup.create(new FreeGroup.CreateFreeGroup("Creator's Group", CREATOR, Set.of())));

            List<FreeGroup> result = freeGroupRepository.findAll(
                    FreeGroupFilter.all().withOwnerOrMemberIs(CREATOR));

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getName()).isEqualTo("Creator's Group");
        }

        @Test
        @DisplayName("should find groups where member joined via invitation")
        void shouldFindGroupsWhereMemberJoinedViaInvitation() {
            FreeGroup group = FreeGroup.create(
                    new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(MEMBER_A));
            group.acceptInvitation(group.getPendingInvitations().get(0).getId(), MEMBER_A);
            freeGroupRepository.save(group);

            List<FreeGroup> result = freeGroupRepository.findAll(
                    FreeGroupFilter.all().withOwnerOrMemberIs(MEMBER_A));

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getName()).isEqualTo("Test Group");
        }

        @Test
        @DisplayName("should return empty list when member is not in any group")
        void shouldReturnEmptyWhenMemberNotInAnyGroup() {
            List<FreeGroup> result = freeGroupRepository.findAll(
                    FreeGroupFilter.all().withOwnerOrMemberIs(INVITED_MEMBER));

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("findAll(FreeGroupFilter) — pending invitation filter")
    class FindAllWithPendingInvitationFilter {

        @Test
        @DisplayName("should find groups with pending invitations for member")
        void shouldFindGroupsWithPendingInvitationsForMember() {
            FreeGroup group = FreeGroup.create(
                    new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(INVITED_MEMBER));
            freeGroupRepository.save(group);

            List<FreeGroup> result = freeGroupRepository.findAll(
                    FreeGroupFilter.all().withPendingInvitationFor(INVITED_MEMBER));

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getName()).isEqualTo("Test Group");
        }

        @Test
        @DisplayName("should not return group when invitation was accepted")
        void shouldNotReturnGroupWhenInvitationAccepted() {
            FreeGroup group = FreeGroup.create(
                    new FreeGroup.CreateFreeGroup("Test Group", CREATOR, Set.of()));
            group.invite(CREATOR, Set.of(INVITED_MEMBER));
            group.acceptInvitation(group.getPendingInvitations().get(0).getId(), INVITED_MEMBER);
            freeGroupRepository.save(group);

            List<FreeGroup> result = freeGroupRepository.findAll(
                    FreeGroupFilter.all().withPendingInvitationFor(INVITED_MEMBER));

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("should return empty list when no pending invitations for member")
        void shouldReturnEmptyWhenNoPendingInvitations() {
            List<FreeGroup> result = freeGroupRepository.findAll(
                    FreeGroupFilter.all().withPendingInvitationFor(MEMBER_A));

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("findOne(FreeGroupFilter) — contract")
    class FindOneContract {

        @Test
        @DisplayName("should return empty when no groups match filter")
        void shouldReturnEmptyWhenNoMatch() {
            Optional<FreeGroup> result = freeGroupRepository.findOne(
                    FreeGroupFilter.all().withOwnerOrMemberIs(INVITED_MEMBER));

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("should return single group when exactly one matches filter")
        void shouldReturnGroupWhenExactlyOneMatch() {
            freeGroupRepository.save(
                    FreeGroup.create(new FreeGroup.CreateFreeGroup("Solo Group", CREATOR, Set.of())));

            Optional<FreeGroup> result = freeGroupRepository.findOne(
                    FreeGroupFilter.all().withOwnerOrMemberIs(CREATOR));

            assertThat(result).isPresent();
            assertThat(result.get().getName()).isEqualTo("Solo Group");
        }

        @Test
        @DisplayName("should throw IllegalStateException when filter matches more than one group")
        void shouldThrowWhenFilterMatchesMultipleGroups() {
            freeGroupRepository.save(
                    FreeGroup.create(new FreeGroup.CreateFreeGroup("Group One", CREATOR, Set.of())));
            freeGroupRepository.save(
                    FreeGroup.create(new FreeGroup.CreateFreeGroup("Group Two", CREATOR, Set.of())));

            assertThatThrownBy(() -> freeGroupRepository.findOne(
                    FreeGroupFilter.all().withOwnerOrMemberIs(CREATOR)))
                    .isInstanceOf(IllegalStateException.class);
        }
    }
}
