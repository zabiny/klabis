package com.klabis.members.application;

import com.klabis.members.BirthNumberAccessedEvent;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface BirthNumberAuditPort {

    /**
     * Writes the GDPR audit trail entry of a birth number access or modification.
     */
    void recordAccess(BirthNumberAccessedEvent event);
}
