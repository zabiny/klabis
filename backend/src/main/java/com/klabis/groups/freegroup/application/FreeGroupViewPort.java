package com.klabis.groups.freegroup.application;

import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import java.util.List;
import org.jspecify.annotations.Nullable;

@PrimaryPort
public interface FreeGroupViewPort {

    /**
     * Group detail as seen by the viewer: open to the owners and members of the group and to
     * {@code MEMBERS:MANAGE}. Pending invitations are listed only to a holder of {@code GROUPS:INVITATIONS} over
     * the group, and only the ones they may manage.
     *
     * <p>{@code viewerMember} must be the acting (authenticated) user's member profile: the authority checks read
     * the SecurityContext, while the membership check and the invitation visibility trust the identity passed in.
     *
     * @param viewerMember the acting user's member profile, {@code null} when they have none
     * @throws com.klabis.common.groups.domain.GroupNotFoundException      when the group does not exist
     * @throws com.klabis.common.exceptions.InsufficientAuthorityException when the viewer may not see the group
     */
    FreeGroupDetail getGroupDetail(FreeGroupId id, @Nullable MemberId viewerMember);

    /**
     * Members who can be invited to the group, as select options. Authorization of the caller is left to the caller.
     *
     * @throws com.klabis.common.groups.domain.GroupNotFoundException when the group does not exist
     */
    List<Members.MemberOption> listInvitationCandidates(FreeGroupId id);
}
