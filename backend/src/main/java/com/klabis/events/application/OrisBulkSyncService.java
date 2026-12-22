package com.klabis.events.application;

import com.klabis.events.EventId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRepository;
import com.klabis.common.OrisIntegrationComponent;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.application.SynchronizationPort;
import com.klabis.sync.domain.SyncEntityType;
import com.klabis.sync.domain.SyncRecord;
import com.klabis.sync.domain.SyncStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Runs a manual pass over every active event synchronisation record instead of looping over upcoming ORIS
 * events and re-importing each one —
 * the engine, not this service, now owns direction resolution and conflict detection.
 * Records already {@code CONFLICT} or {@code FAILED} are not attempted; they are
 * counted and listed separately, since only a decision on their synchronisation
 * resource — not a retry — can move them again.
 */
@Service
@OrisIntegrationComponent
class OrisBulkSyncService implements OrisBulkSyncPort {

    private static final Logger log = LoggerFactory.getLogger(OrisBulkSyncService.class);

    private final EventRepository eventRepository;
    private final SynchronizationPort synchronizationPort;
    private final SyncPairingLookup pairingLookup;

    OrisBulkSyncService(EventRepository eventRepository, SynchronizationPort synchronizationPort,
                        SyncPairingLookup pairingLookup) {
        this.eventRepository = eventRepository;
        this.synchronizationPort = synchronizationPort;
        this.pairingLookup = pairingLookup;
    }

    @Override
    public BulkSyncResult syncAllUpcoming() {
        List<SyncRecord> activeRecords = pairingLookup.findActiveByEntityType(SyncEntityType.EVENT);

        List<BulkSyncResult.EventSyncEntry> results = new ArrayList<>();
        List<BulkSyncResult.EventSyncEntry> awaitingDecision = new ArrayList<>();
        List<BulkSyncResult.EventSyncEntry> stoppedByFailure = new ArrayList<>();

        for (SyncRecord record : activeRecords) {
            EventId eventId = toEventId(record);
            String eventName = eventName(eventId);

            if (record.getStatus() == SyncStatus.CONFLICT) {
                awaitingDecision.add(BulkSyncResult.EventSyncEntry.notAttempted(eventId, eventName));
                continue;
            }
            if (record.getStatus() == SyncStatus.FAILED) {
                stoppedByFailure.add(BulkSyncResult.EventSyncEntry.notAttempted(eventId, eventName));
                continue;
            }

            try {
                synchronizationPort.synchronizeNow(record.getId(), null);
                results.add(BulkSyncResult.EventSyncEntry.synced(eventId, eventName));
            } catch (Exception e) {
                log.warn("Bulk ORIS sync failed for event {} ({}): {}", eventId, eventName, e.getMessage());
                results.add(BulkSyncResult.EventSyncEntry.failed(eventId, eventName, e.getMessage()));
            }
        }

        return new BulkSyncResult(activeRecords.size(), results, awaitingDecision, stoppedByFailure);
    }

    private EventId toEventId(SyncRecord record) {
        return EventId.of(UUID.fromString(record.getTarget().entityId()));
    }

    private String eventName(EventId eventId) {
        return eventRepository.findById(eventId).map(Event::getName).orElse(null);
    }
}
