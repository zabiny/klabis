package com.klabis.groups.freegroup.application;

import org.jspecify.annotations.Nullable;
import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.groups.domain.GroupNotFoundException;
import com.klabis.common.users.Authority;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.freegroup.domain.FreeGroupFilter;
import com.klabis.groups.freegroup.domain.FreeGroupRepository;
import com.klabis.groups.freegroup.domain.InvitationId;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
class FreeGroupManagementService implements FreeGroupManagementPort {

    private final FreeGroupRepository freeGroupRepository;
    private final AuthorizationEvaluator authorizationEvaluator;

    FreeGroupManagementService(FreeGroupRepository freeGroupRepository,
                               AuthorizationEvaluator authorizationEvaluator) {
        this.freeGroupRepository = freeGroupRepository;
        this.authorizationEvaluator = authorizationEvaluator;
    }

    @Transactional
    @Override
    public FreeGroup createGroup(String name, MemberId creatorMemberId, Set<Authority> delegatedAuthorities,
                                 boolean membersMayInvite) {
        FreeGroup group = FreeGroup.create(
                new FreeGroup.CreateFreeGroup(name, creatorMemberId, delegatedAuthorities, membersMayInvite));
        return freeGroupRepository.save(group);
    }

    @Transactional(readOnly = true)
    @Override
    public FreeGroup getGroup(FreeGroupId id) {
        return loadGroup(id);
    }

    @Transactional(readOnly = true)
    @Override
    public List<FreeGroup> listGroupsForMember(MemberId memberId) {
        return freeGroupRepository.findAll(FreeGroupFilter.all().withOwnerOrMemberIs(memberId));
    }

    @Transactional
    @Override
    public FreeGroup renameGroup(FreeGroupId id, String newName) {
        FreeGroup group = loadGroup(id);
        group.rename(newName);
        return freeGroupRepository.save(group);
    }

    @Transactional
    @Override
    public void deleteGroup(FreeGroupId id, @Nullable MemberId actingMember) {
        FreeGroup group = loadGroup(id);
        group.markDeleted(actingMember);
        freeGroupRepository.delete(group);
    }

    @Transactional
    @Override
    public void addOwner(FreeGroupId id, MemberId memberId, @Nullable MemberId actingMember) {
        FreeGroup group = loadGroup(id);
        group.addOwner(memberId, actingMember);
        freeGroupRepository.save(group);
    }

    @Transactional
    @Override
    public void returnOwnerToMembers(FreeGroupId id, MemberId memberId, MemberId actingMember) {
        FreeGroup group = loadGroup(id);
        group.returnOwnerToMembers(memberId, actingMember);
        freeGroupRepository.save(group);
    }

    @Transactional
    @Override
    public void removeMember(FreeGroupId id, MemberId memberId, MemberId actingMember, @Nullable String reason) {
        FreeGroup group = loadGroup(id);
        // Not declarative: the self rule needs a MEMBER target, and an operation has a single target parameter.
        if (!memberId.equals(actingMember)
                && !authorizationEvaluator.has(Authority.GROUPS_OWNER, TargetRef.group(id.uuid()))) {
            throw new InsufficientAuthorityException("Group ownership required to remove another member");
        }
        group.removeMember(memberId, actingMember, reason);
        freeGroupRepository.save(group);
    }

    @Transactional
    @Override
    public void inviteMembers(FreeGroupId id, MemberId invitedBy, Set<MemberId> targets) {
        FreeGroup group = loadGroup(id);
        // Not declarative: a member holds no authority over the group, so the rule depends on the group's setting.
        if (!group.mayInvite(invitedBy)) {
            throw new InsufficientAuthorityException("Only owners, or members of a group that allows it, may invite");
        }
        group.invite(invitedBy, targets);
        freeGroupRepository.save(group);
    }

    @Transactional
    @Override
    public void acceptInvitation(FreeGroupId id, InvitationId invitationId, MemberId acceptingMember) {
        FreeGroup group = loadGroup(id);
        group.acceptInvitation(invitationId, acceptingMember);
        freeGroupRepository.save(group);
    }

    @Transactional
    @Override
    public void rejectInvitation(FreeGroupId id, InvitationId invitationId, MemberId rejectingMember,
                                 @Nullable String reason) {
        FreeGroup group = loadGroup(id);
        group.rejectInvitation(invitationId, rejectingMember, reason);
        freeGroupRepository.save(group);
    }

    @Transactional
    @Override
    public void cancelInvitation(FreeGroupId groupId, InvitationId invitationId, MemberId actor, String reason) {
        FreeGroup group = loadGroup(groupId);
        group.cancelInvitation(invitationId, actor, reason);
        freeGroupRepository.save(group);
    }

    private FreeGroup loadGroup(FreeGroupId id) {
        return freeGroupRepository.findById(id)
                .orElseThrow(() -> new GroupNotFoundException("Members", id));
    }

    @Transactional(readOnly = true)
    @Override
    public List<FreeGroup> getGroupsWithPendingInvitations(MemberId memberId) {
        return freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(memberId));
    }

    @Transactional(readOnly = true)
    @Override
    public List<PendingInvitationView> getPendingInvitationsForMember(MemberId memberId) {
        return freeGroupRepository.findAll(FreeGroupFilter.all().withPendingInvitationFor(memberId)).stream()
                .flatMap(group -> group.getPendingInvitations().stream()
                        .filter(inv -> inv.isForMember(memberId))
                        .map(inv -> new PendingInvitationView(group.getId(), group.getName(), inv,
                                group.delegatedAuthorities(), group.getOwners())))
                .toList();
    }
}
