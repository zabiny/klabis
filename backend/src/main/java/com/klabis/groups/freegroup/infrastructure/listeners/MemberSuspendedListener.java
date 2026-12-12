package com.klabis.groups.freegroup.infrastructure.listeners;

import com.klabis.groups.freegroup.application.FreeGroupManagementPort;
import com.klabis.members.MemberSuspendedEvent;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@PrimaryAdapter
@Component
class MemberSuspendedListener {

    private final FreeGroupManagementPort freeGroups;

    MemberSuspendedListener(FreeGroupManagementPort freeGroups) {
        this.freeGroups = freeGroups;
    }

    @ApplicationModuleListener
    void on(MemberSuspendedEvent event) {
        freeGroups.cancelInvitationsOf(event.memberId());
    }
}
