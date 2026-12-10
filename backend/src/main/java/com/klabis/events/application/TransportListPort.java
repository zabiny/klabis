package com.klabis.events.application;

import com.klabis.events.EventId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.NonNull;

@PrimaryPort
public interface TransportListPort {

    TransportList getTransportList(@NonNull EventId eventId);
}
