package com.klabis.notifications.infrastructure.types;

import com.klabis.events.MemberRegisteredForEventEvent;
import com.klabis.events.MemberUnregisteredFromEventEvent;
import com.klabis.notifications.application.RegistrationsByOthersPort;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@PrimaryAdapter
@Component
class RegistrationsByOthersListener {

    private final RegistrationsByOthersPort registrationsByOthersPort;

    RegistrationsByOthersListener(RegistrationsByOthersPort registrationsByOthersPort) {
        this.registrationsByOthersPort = registrationsByOthersPort;
    }

    @ApplicationModuleListener
    void on(MemberRegisteredForEventEvent event) {
        registrationsByOthersPort.onRegistered(event);
    }

    @ApplicationModuleListener
    void on(MemberUnregisteredFromEventEvent event) {
        registrationsByOthersPort.onUnregistered(event);
    }
}
