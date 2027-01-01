package com.klabis.events.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TransportMode")
class TransportModeTest {

    @ParameterizedTest(name = "{0}: bus={1}, cars={2}")
    @CsvSource({
            "NONE, false, false",
            "CLUB_BUS, true, false",
            "CARPOOL, false, true",
            "COMBINED, true, true"
    })
    @DisplayName("offers the bus and cars according to the mode")
    void offersBusAndCars(TransportMode mode, boolean bus, boolean cars) {
        assertThat(mode.hasBus()).isEqualTo(bus);
        assertThat(mode.allowsCars()).isEqualTo(cars);
    }
}
