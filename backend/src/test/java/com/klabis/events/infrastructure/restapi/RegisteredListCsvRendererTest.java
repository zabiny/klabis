package com.klabis.events.infrastructure.restapi;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RegisteredListCsvRendererTest {

    private final RegisteredListCsvRenderer renderer = new RegisteredListCsvRenderer();

    @Test
    void shouldPrefixCellsThatSpreadsheetsWouldEvaluateAsFormulas() {
        var item = new RegisteredListItemDto("=SUM(A1)", "+Novák", "ZBM0001", "-M21", "@8000123", false,
                RegisteredListItemDtoParticipationState.EXCUSED, "=HYPERLINK(\"http://evil\")", "\tpoznámka");

        String csv = new String(renderer.renderToBytes(List.of(item)), StandardCharsets.UTF_8);

        String dataRow = csv.lines().skip(1).findFirst().orElseThrow();
        assertThat(dataRow).startsWith("'=SUM(A1);'+Novák;ZBM0001;'-M21;'@8000123;omluven;");
        assertThat(dataRow).contains("'=HYPERLINK(");
        assertThat(dataRow).endsWith("'\tpoznámka");
    }
}
