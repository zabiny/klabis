package com.klabis.groups.freegroup.application;

import org.jspecify.annotations.Nullable;
import com.klabis.common.users.Authority;
import com.klabis.groups.freegroup.domain.InvitationId;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;
import java.util.Set;

@PrimaryPort
public interface FreeGroupManagementPort {

    FreeGroup createGroup(String name, MemberId creatorMemberId, Set<Authority> delegatedAuthorities);

    FreeGroup getGroup(FreeGroupId id);

    List<FreeGroup> listGroupsForMember(MemberId memberId);

    FreeGroup renameGroup(FreeGroupId id, String newName);

    void deleteGroup(FreeGroupId id, @Nullable MemberId actingMember);

    void addOwner(FreeGroupId id, MemberId memberId, @Nullable MemberId actingMember);

    void returnOwnerToMembers(FreeGroupId id, MemberId memberId, MemberId actingMember);

    void removeMember(FreeGroupId id, MemberId memberId, MemberId actingMember, @Nullable String reason);

    void inviteMembers(FreeGroupId id, MemberId invitedBy, Set<MemberId> targets);

    void acceptInvitation(FreeGroupId id, InvitationId invitationId, MemberId acceptingMember);

    void rejectInvitation(FreeGroupId id, InvitationId invitationId, MemberId rejectingMember,
                          @Nullable String reason);

    void cancelInvitation(FreeGroupId groupId, InvitationId invitationId, MemberId actor, String reason);

    List<FreeGroup> getGroupsWithPendingInvitations(MemberId memberId);

    List<PendingInvitationView> getPendingInvitationsForMember(MemberId memberId);

    /**
     * Cancels every pending invitation of the member in every group, on behalf of the system. A group that fails
     * to save is logged and skipped so the remaining groups are still processed.
     */
    void cancelInvitationsOf(MemberId memberId);
}
