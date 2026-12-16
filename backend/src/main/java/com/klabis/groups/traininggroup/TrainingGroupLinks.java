package com.klabis.groups.traininggroup;

import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.hateoas.Link;

import java.util.Optional;
import java.util.UUID;

/**
 * Exposes the HAL link to a training group resource to other modules' response models, so they do not
 * have to reference this module's REST controller. The link is only present when the caller may invoke
 * {@code GET /api/training-groups/{id}}.
 */
@PrimaryPort
public interface TrainingGroupLinks {

    Optional<Link> trainingGroupItem(UUID groupId);
}
