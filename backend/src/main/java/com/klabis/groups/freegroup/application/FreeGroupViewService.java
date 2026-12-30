package com.klabis.groups.freegroup.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.groups.domain.GroupNotFoundException;
import com.klabis.common.users.Authority;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.freegroup.domain.FreeGroupRepository;
import com.klabis.groups.freegroup.domain.Invitation;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
class FreeGroupViewService implements FreeGroupViewPort {

    private final FreeGroupRepository freeGroupRepository;
    private final AuthorizationEvaluator authorizationEvaluator;
    private final Members members;

    FreeGroupViewService(FreeGroupRepository freeGroupRepository, AuthorizationEvaluator authorizationEvaluator,
                         Members members) {
        this.freeGroupRepository = freeGroupRepository;
        this.authorizationEvaluator = authorizationEvaluator;
        this.members = members;
    }

    @Transactional(readOnly = true)
    @Override
    public FreeGroupDetail getGroupDetail(FreeGroupId id, @Nullable MemberId viewerMember) {
        FreeGroup group = freeGroupRepository.findById(id)
                .orElseThrow(() -> new GroupNotFoundException("Members", id));

        boolean isOwner = authorizationEvaluator.has(Authority.GROUPS_OWNER, TargetRef.group(id.uuid()));
        boolean isMember = viewerMember != null && group.hasMember(viewerMember);
        if (!isOwner && !isMember && !authorizationEvaluator.has(Authority.MEMBERS_MANAGE)) {
            throw new InsufficientAuthorityException(
                    "Free group ownership or membership, or MEMBERS:MANAGE permission required");
        }

        return new FreeGroupDetail(group, isOwner, pendingInvitationsVisibleTo(group, viewerMember));
    }

    @Transactional(readOnly = true)
    @Override
    public List<Members.MemberOption> listInvitationCandidates(FreeGroupId id) {
        FreeGroup group = freeGroupRepository.findById(id)
                .orElseThrow(() -> new GroupNotFoundException("Members", id));
        return members.activeMemberOptionsExcluding(group.nonInvitable());
    }

    private List<Invitation> pendingInvitationsVisibleTo(FreeGroup group, @Nullable MemberId viewer) {
        if (viewer == null
                || !authorizationEvaluator.has(Authority.GROUPS_INVITATIONS, TargetRef.group(group.getId().uuid()))) {
            return List.of();
        }
        return group.pendingInvitationsVisibleTo(viewer);
    }
}
