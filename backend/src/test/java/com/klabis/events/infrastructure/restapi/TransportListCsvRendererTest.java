package com.klabis.events.infrastructure.restapi;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TransportListCsvRendererTest {

    private final TransportListCsvRenderer renderer = new TransportListCsvRenderer();

    @Test
    void shouldKeepPhoneNumbersUnescaped() {
        var rows = List.of(
                new TransportListRowDto("Jan", "Novák", "+420777888999", false, TransportListGroup.BUS, null),
                new TransportListRowDto("Eva", "Svobodová", "+420 777 888 999", true, TransportListGroup.BUS, null));

        String csv = new String(renderer.renderToBytes(rows), StandardCharsets.UTF_8);

        assertThat(csv.lines().toList()).contains("Jan;Novák;+420777888999;Autobus;Ne", "Eva;Svobodová;+420 777 888 999;Autobus;Ano");
    }

    @Test
    void shouldStillEscapeFormulaLookingTelephone() {
        var rows = List.of(new TransportListRowDto("Jan", "Novák", "+1+1", false, TransportListGroup.BUS, null));

        String csv = new String(renderer.renderToBytes(rows), StandardCharsets.UTF_8);

        assertThat(csv.lines().toList()).contains("Jan;Novák;'+1+1;Autobus;Ne");
    }

    @Test
    void shouldNameTheCarByItsDriverAndLeaveNotSeatedMembersWithoutVehicle() {
        var rows = List.of(
                new TransportListRowDto("Petr", "Novák", null, false, TransportListGroup.CAR, "Petr Novák"),
                new TransportListRowDto("Karel", "Zeman", null, false, TransportListGroup.NOT_SEATED, null));

        String csv = new String(renderer.renderToBytes(rows), StandardCharsets.UTF_8);

        assertThat(csv.lines().toList()).contains("Petr;Novák;;Auto: Petr Novák;Ne", "Karel;Zeman;;;Ne");
    }
}
