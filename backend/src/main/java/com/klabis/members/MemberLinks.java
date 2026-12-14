package com.klabis.members;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.hateoas.Link;

import java.util.Optional;
import java.util.UUID;

/**
 * Exposes the HAL link to a member resource to other modules' response models, so they do not have to
 * reference this module's REST controller. The link is only present when the caller may invoke
 * {@code GET /api/members/{id}}.
 */
@PrimaryPort
public interface MemberLinks {

    Optional<Link> memberItem(UUID memberId);
}
