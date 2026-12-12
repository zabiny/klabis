package com.klabis.groups.freegroup.infrastructure;

import com.klabis.common.authorization.DelegatedGrants;
import com.klabis.common.authorization.RelationshipSource;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.freegroup.domain.FreeGroupFilter;
import com.klabis.groups.freegroup.domain.FreeGroupRepository;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Owners of a free group hold what the group delegates over its members, ownership of the group itself and the
 * right to invite into it. Members hold the right to invite only when the group delegates it; invitees gain
 * nothing. The grants follow membership: they disappear with the member leaving
 * or the owner stepping down.
 */
@Component
@SecondaryAdapter
class FreeGroupRelationshipSource implements RelationshipSource {

    private final FreeGroupRepository groups;

    FreeGroupRelationshipSource(FreeGroupRepository groups) {
        this.groups = groups;
    }

    @Override
    public Map<Authority, Set<TargetRef>> grantsOf(UserId userId) {
        MemberId member = MemberId.fromUserId(userId);
        List<FreeGroup> groupsOfMember = groups.findAll(FreeGroupFilter.all().withOwnerOrMemberIs(member));
        List<FreeGroup> owned = groupsOfMember.stream().filter(group -> group.isOwner(member)).toList();
        Map<Authority, Set<TargetRef>> grants = new EnumMap<>(Authority.class);
        grants.putAll(DelegatedGrants.of(owned, FreeGroupId::uuid, MemberId::uuid));
        Set<TargetRef> invitingGroups = groupsOfMember.stream()
                .filter(group -> group.isOwner(member) || group.delegatesInvitations())
                .map(group -> TargetRef.group(group.getId().uuid()))
                .collect(Collectors.toUnmodifiableSet());
        if (!invitingGroups.isEmpty()) {
            grants.merge(Authority.GROUPS_INVITATIONS, invitingGroups, (existing, added) -> {
                Set<TargetRef> union = new HashSet<>(existing);
                union.addAll(added);
                return union;
            });
        }
        return grants;
    }
}
