package com.klabis.members;

import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.springframework.hateoas.Link;

import java.util.List;

/**
 * Lets other modules add their HAL links to member resources without referencing this module's response models.
 * Implemented by the module that owns the linked resource and decides, based on the current user, whether the
 * link is offered. Contributors are applied to every member detail and member list row.
 */
@SecondaryPort
public interface MemberLinkContributor {

    default List<Link> detailLinks(MemberId memberId) {
        return List.of();
    }

    default List<Link> summaryLinks(MemberId memberId) {
        return List.of();
    }
}
