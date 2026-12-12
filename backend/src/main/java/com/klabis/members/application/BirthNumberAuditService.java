package com.klabis.members.application;

import com.klabis.members.BirthNumberAccessedEvent;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
class BirthNumberAuditService implements BirthNumberAuditPort {

    private static final Logger log = LoggerFactory.getLogger(BirthNumberAuditService.class);

    private final BirthNumberAuditLog auditLog;

    BirthNumberAuditService(BirthNumberAuditLog auditLog) {
        this.auditLog = auditLog;
    }

    @Override
    public void recordAccess(BirthNumberAccessedEvent event) {
        log.debug("Recording birth number audit: action={}, memberId={}, userId={}",
                event.action(), event.memberId(), event.actingUserId());

        auditLog.append(event.actingUserId(), event.memberId(), event.action(), event.occurredAt());

        log.info("Birth number audit recorded: action={}, memberId={}", event.action(), event.memberId());
    }
}
