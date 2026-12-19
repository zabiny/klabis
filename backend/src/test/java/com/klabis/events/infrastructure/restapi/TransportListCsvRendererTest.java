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
                new TransportListRowDto("Jan", "Novák", "+420777888999", false),
                new TransportListRowDto("Eva", "Svobodová", "+420 777 888 999", true));

        String csv = new String(renderer.renderToBytes(rows), StandardCharsets.UTF_8);

        assertThat(csv.lines().toList()).contains("Jan;Novák;+420777888999;Ne", "Eva;Svobodová;+420 777 888 999;Ano");
    }

    @Test
    void shouldStillEscapeFormulaLookingTelephone() {
        var rows = List.of(new TransportListRowDto("Jan", "Novák", "+1+1", false));

        String csv = new String(renderer.renderToBytes(rows), StandardCharsets.UTF_8);

        assertThat(csv.lines().toList()).contains("Jan;Novák;'+1+1;Ne");
    }
}
