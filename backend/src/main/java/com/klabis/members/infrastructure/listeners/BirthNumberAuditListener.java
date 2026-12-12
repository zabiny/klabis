package com.klabis.members.infrastructure.listeners;

import com.klabis.members.BirthNumberAccessedEvent;
import com.klabis.members.application.BirthNumberAuditPort;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Handles GDPR audit logging for birth number access and modification.
 *
 * <p>Runs in a separate transaction after the originating transaction commits,
 * so audit log failures never affect the primary operation.
 */
@Component
class BirthNumberAuditListener {

    private final BirthNumberAuditPort auditPort;

    BirthNumberAuditListener(BirthNumberAuditPort auditPort) {
        this.auditPort = auditPort;
    }

    @ApplicationModuleListener
    void onBirthNumberAccessed(BirthNumberAccessedEvent event) {
        auditPort.recordAccess(event);
    }
}
