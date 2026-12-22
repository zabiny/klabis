package com.klabis.members.application;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.members.application.sync.OrisClubMembership;
import com.klabis.members.application.sync.OrisMemberSource;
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
 * Discovers ORIS club members Klabis has never seen and enrols them for synchronisation, mirroring
 * {@code DisciplineDiscoveryService}: read the whole club once, subtract already-paired external ids via
 * {@link SyncPairingLookup#findByExternalReferences}, call {@code pullAndEnroll} per new id, catching
 * per-member failures so one bad record cannot stop the run.
 * <p>
 * Two differences from the discipline discovery:
 * <ul>
 *     <li>It filters candidates on a valid ORIS club membership before enrolling
 *     — an already-paired member's validity is never even looked at,
 *     since the engine keeps it current regardless of ORIS membership lapsing.</li>
 *     <li>It does nothing at all, logging rather than surfacing a failure, when no
 *     club key is held — {@link OrisMemberSource#listMemberships()}
 *     throws {@link ClubKeyNotSetException} before ORIS is ever contacted.</li>
 * </ul>
 * Runs on its own {@code klabis.members.oris-discovery-cron} schedule, independent of the sync engine's own
 * {@code klabis.sync.scan-cron}/{@code due-scan-interval}.
 */
@Service
@OrisIntegrationComponent
class MemberDiscoveryService implements MemberDiscoveryPort {

    private static final Logger log = LoggerFactory.getLogger(MemberDiscoveryService.class);

    private final OrisMemberSource orisMemberSource;
    private final SynchronizationPort synchronizationPort;
    private final SyncPairingLookup pairingLookup;

    MemberDiscoveryService(OrisMemberSource orisMemberSource, SynchronizationPort synchronizationPort,
                           SyncPairingLookup pairingLookup) {
        this.orisMemberSource = orisMemberSource;
        this.synchronizationPort = synchronizationPort;
        this.pairingLookup = pairingLookup;
    }

    @Override
    public void discoverNewMembers() {
        log.info("Starting ORIS member discovery");

        List<OrisClubMembership> memberships;
        try {
            memberships = orisMemberSource.listMemberships();
        } catch (ClubKeyNotSetException e) {
            log.info("ORIS member discovery skipped: no ORIS club key is held");
            return;
        }

        List<String> validExternalIds = memberships.stream()
                .filter(OrisClubMembership::valid)
                .map(OrisClubMembership::externalId)
                .toList();
        if (validExternalIds.isEmpty()) {
            log.info("ORIS member discovery completed: ORIS reported no members with active club membership");
            return;
        }

        Set<String> alreadyPaired = pairingLookup
                .findByExternalReferences(SyncEntityType.MEMBER, ExternalSystem.ORIS, validExternalIds)
                .stream()
                .map(reference -> reference.externalReference().externalId())
                .collect(Collectors.toSet());

        int discovered = 0;
        for (String externalId : validExternalIds) {
            if (alreadyPaired.contains(externalId)) {
                continue;
            }
            try {
                synchronizationPort.pullAndEnroll(
                        SyncEntityType.MEMBER, new ExternalReference(ExternalSystem.ORIS, externalId), null);
                discovered++;
            } catch (RuntimeException e) {
                log.error("Failed to discover ORIS member {}: {}", externalId, e.getMessage(), e);
            }
        }

        log.info("ORIS member discovery completed: {} new member(s) discovered", discovered);
    }
}
