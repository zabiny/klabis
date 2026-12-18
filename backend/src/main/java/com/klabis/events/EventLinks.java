package com.klabis.events;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.hateoas.Link;

import java.util.Optional;
import java.util.UUID;

/**
 * Exposes the HAL link to an event resource to other modules' response models, so they do not have to
 * reference this module's REST controller. The link is only present when the caller may invoke
 * {@code GET /api/events/{id}}.
 */
@PrimaryPort
public interface EventLinks {

    Optional<Link> eventItem(UUID eventId);
}
