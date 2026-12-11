package com.klabis.groups.freegroup.infrastructure;

import com.klabis.common.authorization.AuthorizationSnapshot;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.freegroup.domain.FreeGroupFilter;
import com.klabis.groups.freegroup.domain.FreeGroupRepository;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("FreeGroupRelationshipSource")
class FreeGroupRelationshipSourceTest {

    private static final Set<Authority> EDIT_PROFILE = Set.of(Authority.MEMBERS_EDIT_PROFILE);

    private static final Set<Authority> INVITATIONS = Set.of(Authority.GROUPS_INVITATIONS);

    private final GroupsStub groups = new GroupsStub();
    private final FreeGroupRelationshipSource source = new FreeGroupRelationshipSource(groups);

    private static final MemberId OWNER = memberId();
    private static final MemberId CO_OWNER = memberId();

    private static MemberId memberId() {
        return new MemberId(UUID.randomUUID());
    }

    private static TargetRef target(MemberId member) {
        return TargetRef.member(member.uuid());
    }

    private static UserId user(MemberId member) {
        return member.toUserId();
    }

    private FreeGroup groupWithMembers(MemberId owner, Set<Authority> delegated, MemberId... members) {
        FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Group", owner, delegated));
        for (MemberId member : members) {
            group.invite(owner, Set.of(member));
            group.acceptInvitation(group.getPendingInvitations().getFirst().getId(), member);
        }
        groups.save(group);
        return group;
    }

    @Test
    @DisplayName("grants an owner the delegated authority over each member of the group")
    void shouldGrantOwnerOverEachMember() {
        MemberId first = memberId();
        MemberId second = memberId();
        groupWithMembers(OWNER, EDIT_PROFILE, first, second);

        var grants = source.grantsOf(user(OWNER));

        assertThat(grants).containsOnlyKeys(Authority.MEMBERS_EDIT_PROFILE, Authority.GROUPS_OWNER,
                Authority.GROUPS_INVITATIONS);
        assertThat(grants.get(Authority.MEMBERS_EDIT_PROFILE))
                .containsExactlyInAnyOrder(target(first), target(second));
    }

    @Test
    @DisplayName("grants nothing over co-owners, who are not members")
    void shouldNotGrantOverCoOwners() {
        MemberId member = memberId();
        FreeGroup group = groupWithMembers(OWNER, EDIT_PROFILE, member, CO_OWNER);
        group.addOwner(CO_OWNER, null);

        var grants = source.grantsOf(user(OWNER));

        assertThat(grants.get(Authority.MEMBERS_EDIT_PROFILE)).containsExactly(target(member));
    }

    @Test
    @DisplayName("grants a co-owner the same authority over the members")
    void shouldGrantCoOwner() {
        MemberId member = memberId();
        FreeGroup group = groupWithMembers(OWNER, EDIT_PROFILE, member, CO_OWNER);
        group.addOwner(CO_OWNER, null);

        var grants = source.grantsOf(user(CO_OWNER));

        assertThat(grants.get(Authority.MEMBERS_EDIT_PROFILE)).containsExactly(target(member));
    }

    @Test
    @DisplayName("grants a member nothing over the other members")
    void shouldNotGrantMembers() {
        MemberId member = memberId();
        MemberId other = memberId();
        groupWithMembers(OWNER, EDIT_PROFILE, member, other);

        assertThat(source.grantsOf(user(member))).isEmpty();
    }

    @Test
    @DisplayName("grants nothing over a member who left the group")
    void shouldDropMemberWhoLeft() {
        MemberId staying = memberId();
        MemberId leaving = memberId();
        FreeGroup group = groupWithMembers(OWNER, EDIT_PROFILE, staying, leaving);
        group.removeMember(leaving, null, null);

        var grants = source.grantsOf(user(OWNER));

        assertThat(grants.get(Authority.MEMBERS_EDIT_PROFILE)).containsExactly(target(staying));
    }

    @Test
    @DisplayName("grants nothing over a member removed by an owner")
    void shouldDropMemberRemovedByOwner() {
        MemberId removed = memberId();
        FreeGroup group = groupWithMembers(OWNER, EDIT_PROFILE, removed);
        group.removeMember(removed, null, null);

        assertThat(source.grantsOf(user(OWNER))).doesNotContainKey(Authority.MEMBERS_EDIT_PROFILE);
    }

    @Test
    @DisplayName("grants nothing over an invited member who has not accepted yet")
    void shouldNotGrantOverPendingInvitee() {
        MemberId invitee = memberId();
        FreeGroup group = groupWithMembers(OWNER, EDIT_PROFILE);
        group.invite(OWNER, Set.of(invitee));
        groups.save(group);

        assertThat(source.grantsOf(user(OWNER))).doesNotContainKey(Authority.MEMBERS_EDIT_PROFILE);
    }

    @Test
    @DisplayName("grants a removed owner nothing")
    void shouldGrantNothingToRemovedOwner() {
        MemberId member = memberId();
        FreeGroup group = groupWithMembers(OWNER, EDIT_PROFILE, member, CO_OWNER);
        group.addOwner(CO_OWNER, null);
        group.returnOwnerToMembers(OWNER, CO_OWNER);

        assertThat(source.grantsOf(user(OWNER))).isEmpty();
        assertThat(source.grantsOf(user(CO_OWNER))).isNotEmpty();
    }

    @Test
    @DisplayName("grants nothing when the group delegates nothing")
    void shouldGrantNothingWhenNothingDelegated() {
        groupWithMembers(OWNER, Set.of(), memberId());

        assertThat(source.grantsOf(user(OWNER))).doesNotContainKey(Authority.MEMBERS_EDIT_PROFILE);
    }

    @Test
    @DisplayName("grants nothing for a group without members")
    void shouldGrantNothingForGroupWithoutMembers() {
        groupWithMembers(OWNER, EDIT_PROFILE);

        assertThat(source.grantsOf(user(OWNER))).doesNotContainKey(Authority.MEMBERS_EDIT_PROFILE);
    }

    @Test
    @DisplayName("grants the union over all groups the user owns")
    void shouldUniteGroupsOfOwner() {
        MemberId inFirst = memberId();
        MemberId inBoth = memberId();
        MemberId inSecond = memberId();
        groupWithMembers(OWNER, EDIT_PROFILE, inFirst, inBoth);
        groupWithMembers(OWNER, EDIT_PROFILE, inBoth, inSecond);

        var grants = source.grantsOf(user(OWNER));

        assertThat(grants.get(Authority.MEMBERS_EDIT_PROFILE))
                .containsExactlyInAnyOrder(target(inFirst), target(inBoth), target(inSecond));
    }

    @Test
    @DisplayName("grants only from groups that delegate when the user owns delegating and plain groups")
    void shouldIgnoreGroupsDelegatingNothing() {
        MemberId delegated = memberId();
        MemberId plain = memberId();
        groupWithMembers(OWNER, EDIT_PROFILE, delegated);
        groupWithMembers(OWNER, Set.of(), plain);

        var grants = source.grantsOf(user(OWNER));

        assertThat(grants.get(Authority.MEMBERS_EDIT_PROFILE)).containsExactly(target(delegated));
    }

    @Test
    @DisplayName("grants an owner group ownership over the groups they own and over no other")
    void shouldGrantGroupOwnershipOverOwnedGroupsOnly() {
        FreeGroup owned = groupWithMembers(OWNER, Set.of());
        FreeGroup coOwned = groupWithMembers(CO_OWNER, Set.of(), OWNER);
        FreeGroup foreign = groupWithMembers(CO_OWNER, Set.of());

        var grants = source.grantsOf(user(OWNER));

        assertThat(grants.get(Authority.GROUPS_OWNER)).containsExactly(TargetRef.group(owned.getId().uuid()));
        assertThat(grants.get(Authority.GROUPS_OWNER))
                .doesNotContain(TargetRef.group(coOwned.getId().uuid()), TargetRef.group(foreign.getId().uuid()));
    }

    @Test
    @DisplayName("grants group ownership to a promoted co-owner and takes it from a removed owner")
    void shouldFollowOwnershipChanges() {
        FreeGroup group = groupWithMembers(OWNER, Set.of(), CO_OWNER);
        group.addOwner(CO_OWNER, null);
        TargetRef target = TargetRef.group(group.getId().uuid());

        assertThat(source.grantsOf(user(CO_OWNER)).get(Authority.GROUPS_OWNER)).containsExactly(target);

        group.returnOwnerToMembers(OWNER, CO_OWNER);

        assertThat(source.grantsOf(user(OWNER))).doesNotContainKey(Authority.GROUPS_OWNER);
    }

    @Test
    @DisplayName("grants group ownership neither to members nor to invitees")
    void shouldNotGrantGroupOwnershipToMembersAndInvitees() {
        MemberId member = memberId();
        MemberId invitee = memberId();
        FreeGroup group = groupWithMembers(OWNER, Set.of(), member);
        group.invite(OWNER, Set.of(invitee));
        groups.save(group);

        assertThat(source.grantsOf(user(member))).isEmpty();
        assertThat(source.grantsOf(user(invitee))).isEmpty();
    }

    @Test
    @DisplayName("grants an owner the right to invite over the group even when the group delegates nothing")
    void shouldGrantInvitationsToOwnerAlways() {
        FreeGroup group = groupWithMembers(OWNER, Set.of(), memberId());

        var grants = source.grantsOf(user(OWNER));

        assertThat(grants.get(Authority.GROUPS_INVITATIONS))
                .containsExactly(TargetRef.group(group.getId().uuid()));
    }

    @Test
    @DisplayName("grants no right to invite over members, only over the group, when the group delegates it")
    void shouldGrantInvitationsOverGroupNotOverMembers() {
        MemberId member = memberId();
        FreeGroup group = groupWithMembers(OWNER, INVITATIONS, member);

        var grants = source.grantsOf(user(OWNER));

        assertThat(grants.get(Authority.GROUPS_INVITATIONS))
                .containsExactly(TargetRef.group(group.getId().uuid()));
    }

    @Test
    @DisplayName("grants a member the right to invite over the group when the group delegates it")
    void shouldGrantInvitationsToMemberWhenDelegated() {
        MemberId member = memberId();
        FreeGroup group = groupWithMembers(OWNER, INVITATIONS, member);

        var grants = source.grantsOf(user(member));

        assertThat(grants).containsOnlyKeys(Authority.GROUPS_INVITATIONS);
        assertThat(grants.get(Authority.GROUPS_INVITATIONS))
                .containsExactly(TargetRef.group(group.getId().uuid()));
    }

    @Test
    @DisplayName("grants a member no right to invite when the group does not delegate it")
    void shouldNotGrantInvitationsToMemberWithoutDelegation() {
        MemberId member = memberId();
        groupWithMembers(OWNER, EDIT_PROFILE, member);

        assertThat(source.grantsOf(user(member))).isEmpty();
    }

    @Test
    @DisplayName("grants no right to invite to an invitee or an outsider even when the group delegates it")
    void shouldNotGrantInvitationsToNonMembers() {
        MemberId invitee = memberId();
        FreeGroup group = groupWithMembers(OWNER, INVITATIONS);
        group.invite(OWNER, Set.of(invitee));
        groups.save(group);

        assertThat(source.grantsOf(user(invitee))).isEmpty();
        assertThat(source.grantsOf(new UserId(UUID.randomUUID()))).isEmpty();
    }

    @Test
    @DisplayName("takes the right to invite from a member who left the group")
    void shouldDropInvitationsFromMemberWhoLeft() {
        MemberId member = memberId();
        FreeGroup group = groupWithMembers(OWNER, INVITATIONS, member);
        group.removeMember(member, null, null);

        assertThat(source.grantsOf(user(member))).isEmpty();
    }

    @Test
    @DisplayName("grants nothing to a user who owns no group")
    void shouldGrantNothingToNonOwner() {
        groupWithMembers(OWNER, EDIT_PROFILE, memberId());

        assertThat(source.grantsOf(new UserId(UUID.randomUUID()))).isEmpty();
    }

    @Test
    @DisplayName("unites with grants from another relationship source in the authorization snapshot")
    void shouldUniteWithGrantsOfOtherSources() {
        MemberId groupMember = memberId();
        TargetRef guardedChild = TargetRef.member(UUID.randomUUID());
        groupWithMembers(OWNER, EDIT_PROFILE, groupMember);
        Map<Authority, Set<TargetRef>> guardianGrants = Map.of(Authority.MEMBERS_EDIT_PROFILE, Set.of(guardedChild));

        AuthorizationSnapshot snapshot = AuthorizationSnapshot.fromSources(Set.of(),
                List.of(source.grantsOf(user(OWNER)), guardianGrants));

        assertThat(snapshot.has(Authority.MEMBERS_EDIT_PROFILE, target(groupMember))).isTrue();
        assertThat(snapshot.has(Authority.MEMBERS_EDIT_PROFILE, guardedChild)).isTrue();
    }

    private static class GroupsStub implements FreeGroupRepository {

        private final List<FreeGroup> stored = new ArrayList<>();

        @Override
        public FreeGroup save(FreeGroup group) {
            if (!stored.contains(group)) {
                stored.add(group);
            }
            return group;
        }

        @Override
        public Optional<FreeGroup> findById(FreeGroupId id) {
            return stored.stream().filter(group -> group.getId().equals(id)).findFirst();
        }

        @Override
        public List<FreeGroup> findAll(FreeGroupFilter filter) {
            return stored.stream()
                    .filter(group -> filter.ownerIs() == null || group.isOwner(filter.ownerIs()))
                    .filter(group -> filter.ownerOrMemberIs() == null
                                     || group.isOwner(filter.ownerOrMemberIs())
                                     || group.hasMember(filter.ownerOrMemberIs()))
                    .toList();
        }

        @Override
        public Optional<FreeGroup> findOne(FreeGroupFilter filter) {
            return findAll(filter).stream().findFirst();
        }

        @Override
        public boolean exists(FreeGroupFilter filter) {
            return !findAll(filter).isEmpty();
        }

        @Override
        public boolean existsById(FreeGroupId id) {
            return findById(id).isPresent();
        }

        @Override
        public void delete(FreeGroup group) {
            stored.removeIf(g -> g.getId().equals(group.getId()));
        }
    }
}
