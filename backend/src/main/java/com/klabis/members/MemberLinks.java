package com.klabis.members;

import com.klabis.common.ui.HalFormsOptionsDef;
import com.klabis.members.application.GroupParticipantRole;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.hateoas.Link;

import java.util.Optional;
import java.util.UUID;

/**
 * Exposes the HAL link to a member resource to other modules' response models, so they do not have to
 * reference this module's REST controller. The link is only present when the caller may invoke
 * {@code GET /api/members/{id}}. It also exposes the remote HAL-FORMS options of members.
 */
@PrimaryPort
public interface MemberLinks {

    Optional<Link> memberItem(UUID memberId);

    /**
     * Link to the name of any user (a member or a non-member legal guardian); present for every authenticated caller.
     */
    Optional<Link> userSummary(UUID userId);

    Optional<Link> memberOptionsLink();

    HalFormsOptionsDef.Remote memberOptions();

    HalFormsOptionsDef.Remote groupMemberOptions(UUID groupId, GroupParticipantRole role);
}
