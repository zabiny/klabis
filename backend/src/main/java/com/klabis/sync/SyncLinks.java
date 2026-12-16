package com.klabis.sync;

import com.klabis.sync.domain.SyncTarget;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.hateoas.RepresentationModel;

/**
 * Adds the {@code sync} HAL link to the response model of an entity that is paired with an external system,
 * so other modules do not have to reference this module's REST controller.
 */
@PrimaryPort
public interface SyncLinks {

    void addTo(RepresentationModel<?> model, SyncTarget target);
}
