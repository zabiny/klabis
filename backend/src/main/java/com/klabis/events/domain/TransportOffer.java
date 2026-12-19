package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.util.Assert;

/**
 * What transport an event offers. Holds only the mode for now; the bus capacity joins it later.
 */
@ValueObject
public record TransportOffer(TransportMode mode) {

    private static final TransportOffer NONE = new TransportOffer(TransportMode.NONE);

    public TransportOffer {
        Assert.notNull(mode, "Transport mode is required");
    }

    public static TransportOffer none() {
        return NONE;
    }

    public static TransportOffer of(TransportMode mode) {
        return new TransportOffer(mode);
    }

    public boolean hasBus() {
        return mode.hasBus();
    }

    public boolean allowsCars() {
        return mode.allowsCars();
    }
}
