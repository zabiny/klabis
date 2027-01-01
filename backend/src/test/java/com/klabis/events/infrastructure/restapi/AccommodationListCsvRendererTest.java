package com.klabis.events.infrastructure.restapi;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AccommodationListCsvRendererTest {

    private AccommodationListCsvRenderer renderer;

    @BeforeEach
    void setUp() {
        renderer = new AccommodationListCsvRenderer();
    }

    @Test
    void shouldStartWithUtf8Bom() {
        byte[] bytes = renderer.renderToBytes(List.of());

        assertThat(bytes).startsWith((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
        assertThat(render(List.of())).startsWith("\uFEFF");
    }

    @Test
    void shouldRenderCzechHeaderRow() {
        String csv = render(List.of());

        assertThat(firstLine(csv)).isEqualTo("Jméno;Příjmení;Číslo OP;Platnost OP;Datum narození;Adresa;Náhradník");
    }

    @Test
    void shouldRenderOneFullRowPerMember() {
        List<String> rows = lines(render(List.of(itemWithFullAddress(), itemWithFullAddress())));

        String expectedRow = "Jan;Novák;AB123456;2028-12-31;1985-03-20;Náměstí 5, 60200 Brno, CZ;Ne";
        assertThat(rows).hasSize(3);
        assertThat(rows.subList(1, 3)).containsExactly(expectedRow, expectedRow);
    }

    @Test
    void shouldOmitAddressPartsWhenNull() {
        var item = AccommodationListItemDtoBuilder.builder(itemWithFullAddress())
                .addressStreet(null).addressCountry(null)
                .build();

        String csv = render(List.of(item));

        assertThat(lines(csv).get(1)).endsWith(";60200 Brno;Ne");
    }

    @Test
    void shouldRenderEmptyCellsForMissingValues() {
        var item = AccommodationListItemDtoBuilder.builder(itemWithFullAddress())
                .identityCardNumber(null).identityCardValidityDate(null)
                .dateOfBirth(null)
                .build();

        String csv = render(List.of(item));

        assertThat(lines(csv).get(1)).isEqualTo("Jan;Novák;;;;Náměstí 5, 60200 Brno, CZ;Ne");
        assertThat(csv).doesNotContain("neuvedeno");
    }

    @Test
    void shouldMarkSubstitutesInLastColumn() {
        var bed = AccommodationListItemDtoBuilder.builder(itemWithFullAddress()).substitute(false).build();
        var substitute = AccommodationListItemDtoBuilder.builder(itemWithFullAddress()).substitute(true).build();

        List<String> rows = lines(render(List.of(bed, substitute)));

        assertThat(rows.get(1)).endsWith(";Ne");
        assertThat(rows.get(2)).endsWith(";Ano");
    }

    // --- helpers ---

    private String render(List<AccommodationListItemDto> items) {
        return new String(renderer.renderToBytes(items), java.nio.charset.StandardCharsets.UTF_8);
    }

    private String firstLine(String csv) {
        // skip BOM if present
        String content = csv.startsWith("\uFEFF") ? csv.substring(1) : csv;
        return content.lines().findFirst().orElse("");
    }

    private List<String> lines(String csv) {
        String content = csv.startsWith("\uFEFF") ? csv.substring(1) : csv;
        return content.lines()
                .filter(line -> !line.isBlank())
                .toList();
    }

    private AccommodationListItemDto itemWithFullAddress() {
        return AccommodationListItemDtoBuilder.builder()
                .firstName("Jan").lastName("Novák")
                .identityCardNumber("AB123456").identityCardValidityDate(LocalDate.of(2028, 12, 31))
                .dateOfBirth(LocalDate.of(1985, 3, 20))
                .addressStreet("Náměstí 5").addressCity("Brno").addressPostalCode("60200").addressCountry("CZ")
                .build();
    }
}
