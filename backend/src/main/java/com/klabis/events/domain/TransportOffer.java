package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.util.Assert;

/**
 * What transport an event offers: the mode and the capacity of the club bus. The bus capacity is
 * kept when the mode changes and only applies while the mode {@linkplain #hasBus() has a bus}.
 */
@ValueObject
public record TransportOffer(TransportMode mode, Capacity busCapacity) {

    private static final TransportOffer NONE = new TransportOffer(TransportMode.NONE, Capacity.unlimited());

    public TransportOffer {
        Assert.notNull(mode, "Transport mode is required");
        Assert.notNull(busCapacity, "Bus capacity is required");
    }

    public static TransportOffer none() {
        return NONE;
    }

    public static TransportOffer of(TransportMode mode) {
        return new TransportOffer(mode, Capacity.unlimited());
    }

    public static TransportOffer of(TransportMode mode, Capacity busCapacity) {
        return new TransportOffer(mode, busCapacity);
    }

    public TransportOffer withMode(TransportMode mode) {
        return new TransportOffer(mode, busCapacity);
    }

    public TransportOffer withBusCapacity(Capacity busCapacity) {
        return new TransportOffer(mode, busCapacity);
    }

    public boolean offersTransport() {
        return mode != TransportMode.NONE;
    }

    public boolean hasBus() {
        return mode.hasBus();
    }

    public boolean allowsCars() {
        return mode.allowsCars();
    }
}
