package com.klabis.events.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TransportMode")
class TransportModeTest {

    @Test
    @DisplayName("NONE offers neither bus nor cars")
    void noneOffersNothing() {
        assertThat(TransportMode.NONE.hasBus()).isFalse();
        assertThat(TransportMode.NONE.allowsCars()).isFalse();
    }

    @Test
    @DisplayName("CLUB_BUS offers the bus and no cars")
    void clubBusOffersBus() {
        assertThat(TransportMode.CLUB_BUS.hasBus()).isTrue();
        assertThat(TransportMode.CLUB_BUS.allowsCars()).isFalse();
    }

    @Test
    @DisplayName("CARPOOL allows cars and has no bus")
    void carpoolAllowsCarsOnly() {
        assertThat(TransportMode.CARPOOL.hasBus()).isFalse();
        assertThat(TransportMode.CARPOOL.allowsCars()).isTrue();
    }

    @Test
    @DisplayName("COMBINED offers both the bus and cars")
    void combinedOffersBusAndCars() {
        assertThat(TransportMode.COMBINED.hasBus()).isTrue();
        assertThat(TransportMode.COMBINED.allowsCars()).isTrue();
    }
}
