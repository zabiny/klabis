package com.klabis.notifications.application;

import com.klabis.events.MemberRegisteredForEventEvent;
import com.klabis.events.MemberUnregisteredFromEventEvent;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface RegistrationsByOthersPort {

    void onRegistered(MemberRegisteredForEventEvent event);

    void onUnregistered(MemberUnregisteredFromEventEvent event);
}
