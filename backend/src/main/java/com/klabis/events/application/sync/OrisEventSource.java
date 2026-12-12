package com.klabis.events.application.sync;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

@SecondaryPort
public interface OrisEventSource {

    /**
     * @throws com.klabis.events.application.EventNotFoundException when ORIS knows no event with the id
     */
    OrisEventData read(int orisId);
}
