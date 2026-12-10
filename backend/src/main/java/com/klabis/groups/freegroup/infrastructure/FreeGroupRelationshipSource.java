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
import org.springframework.stereotype.Component;

import java.util.EnumMap;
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
class FreeGroupRelationshipSource implements RelationshipSource {

    private final FreeGroupRepository groups;

    FreeGroupRelationshipSource(FreeGroupRepository groups) {
        this.groups = groups;
    }

    @Override
    public Map<Authority, Set<TargetRef>> grantsOf(UserId userId) {
        MemberId owner = MemberId.fromUserId(userId);
        List<FreeGroup> owned = groups.findAll(FreeGroupFilter.all().withOwnerIs(owner));
        Map<Authority, Set<TargetRef>> grants = new EnumMap<>(Authority.class);
        grants.putAll(DelegatedGrants.of(owned, FreeGroupId::uuid, MemberId::uuid));
        Set<TargetRef> invitingGroups = groups.findAll(FreeGroupFilter.all().withOwnerOrMemberIs(owner)).stream()
                .filter(group -> group.isOwner(owner) || group.delegatesInvitations())
                .map(group -> TargetRef.group(group.getId().uuid()))
                .collect(Collectors.toUnmodifiableSet());
        if (!invitingGroups.isEmpty()) {
            grants.put(Authority.GROUPS_INVITATIONS, invitingGroups);
        }
        return grants;
    }
}
