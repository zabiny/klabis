package com.klabis.sync.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.sync.SyncLinks;
import com.klabis.sync.domain.SyncPairing;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.domain.SyncTarget;
import org.springframework.hateoas.RepresentationModel;

import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@MvcComponent
class SyncLinksAdapter implements SyncLinks {

    private final SyncPairingLookup pairingLookup;

    SyncLinksAdapter(SyncPairingLookup pairingLookup) {
        this.pairingLookup = pairingLookup;
    }

    @Override
    public void addTo(RepresentationModel<?> model, SyncTarget target) {
        if (pairingLookup.pairingOf(target) == SyncPairing.NONE) {
            return;
        }
        SyncEntityTypeParam entityType = SyncEntityTypeResolver.toParam(target.entityType());
        klabisLinkTo(methodOn(SyncApi.class).getSyncState(entityType, target.entityId()))
                .ifPresent(link -> model.add(link.withRel("sync")));
    }
}
