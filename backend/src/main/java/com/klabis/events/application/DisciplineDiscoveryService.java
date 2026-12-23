package com.klabis.events.application;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.events.application.sync.OrisDisciplineSource;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.application.SynchronizationPort;
import com.klabis.sync.domain.ExternalReference;
import com.klabis.sync.domain.ExternalSystem;
import com.klabis.sync.domain.SyncEntityType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Discovers ORIS disciplines Klabis has never seen and enrols them for synchronisation. The only mechanism able to
 * bring in a {@code Discipline} nobody has named explicitly: unlike an ORIS event, which is always imported by an
 * admin naming a specific ORIS id, nobody names "ORIS discipline 7" - the engine has no built-in "list the external
 * system and enrol anything new" primitive, so this service supplies it for disciplines specifically.
 * <p>
 * An already-discovered (paired) discipline is kept current by the engine's own scan regardless - this service only
 * ever handles ids it has never paired before.
 */
@Service
@OrisIntegrationComponent
class DisciplineDiscoveryService implements DisciplineDiscoveryPort {

    private static final Logger log = LoggerFactory.getLogger(DisciplineDiscoveryService.class);

    private final OrisDisciplineSource orisDisciplineSource;
    private final SynchronizationPort synchronizationPort;
    private final SyncPairingLookup pairingLookup;

    DisciplineDiscoveryService(OrisDisciplineSource orisDisciplineSource, SynchronizationPort synchronizationPort,
                               SyncPairingLookup pairingLookup) {
        this.orisDisciplineSource = orisDisciplineSource;
        this.synchronizationPort = synchronizationPort;
        this.pairingLookup = pairingLookup;
    }

    @Override
    public void discoverNewDisciplines() {
        log.info("Starting ORIS discipline discovery");

        List<String> allExternalIds = orisDisciplineSource.listDisciplineIds();
        if (allExternalIds.isEmpty()) {
            log.info("ORIS discipline discovery completed: ORIS reported no disciplines");
            return;
        }

        Set<String> alreadyPaired = pairingLookup
                .findByExternalReferences(SyncEntityType.DISCIPLINE, ExternalSystem.ORIS, allExternalIds)
                .stream()
                .map(reference -> reference.externalReference().externalId())
                .collect(Collectors.toSet());

        int discovered = 0;
        for (String externalId : allExternalIds) {
            if (alreadyPaired.contains(externalId)) {
                continue;
            }
            try {
                synchronizationPort.pullAndEnroll(
                        SyncEntityType.DISCIPLINE, new ExternalReference(ExternalSystem.ORIS, externalId), null);
                discovered++;
            } catch (RuntimeException e) {
                log.error("Failed to discover ORIS discipline {}: {}", externalId, e.getMessage(), e);
            }
        }

        log.info("ORIS discipline discovery completed: {} new discipline(s) discovered", discovered);
    }
}
