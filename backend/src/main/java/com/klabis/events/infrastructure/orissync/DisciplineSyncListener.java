package com.klabis.events.infrastructure.orissync;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.events.DisciplineArchivedEvent;
import com.klabis.events.DisciplineId;
import com.klabis.sync.application.SynchronizationPort;
import com.klabis.sync.domain.SyncEntityType;
import com.klabis.sync.domain.SyncRecord;
import com.klabis.sync.domain.SyncTarget;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.modulith.events.ApplicationModuleListener;

/**
 * Retires the {@code Discipline}'s {@code SyncRecord} once it is archived
 * ({@link DisciplineArchivedEvent}) — a no-op if the discipline was never paired to ORIS
 * ({@link SynchronizationPort#findByTarget} then returns empty). Restoring is handled by
 * {@code DisciplineManagementService#restore}.
 */
@OrisIntegrationComponent
@PrimaryAdapter
class DisciplineSyncListener {

    private final SynchronizationPort synchronizationPort;

    DisciplineSyncListener(SynchronizationPort synchronizationPort) {
        this.synchronizationPort = synchronizationPort;
    }

    @ApplicationModuleListener
    void handle(DisciplineArchivedEvent event) {
        synchronizationPort.findByTarget(targetFor(event.disciplineId()))
                .map(SyncRecord::getId)
                .ifPresent(synchronizationPort::retire);
    }

    private static SyncTarget targetFor(DisciplineId disciplineId) {
        return new SyncTarget(SyncEntityType.DISCIPLINE, disciplineId.value().toString());
    }
}
