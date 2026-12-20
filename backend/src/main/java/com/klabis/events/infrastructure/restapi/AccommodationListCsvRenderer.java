package com.klabis.events.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import org.apache.commons.csv.CSVFormat;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@MvcComponent
class AccommodationListCsvRenderer {

    private static final CSVFormat CSV_FORMAT = CsvDocument.format("Jméno", "Příjmení", "Číslo OP", "Platnost OP", "Datum narození", "Adresa", "Náhradník");

    byte[] renderToBytes(List<AccommodationListItemDto> items) {
        return CsvDocument.render(CSV_FORMAT, items, (item, sink) -> {
            sink.row(
                    item.firstName(),
                    item.lastName(),
                    item.identityCardNumber(),
                    Objects.toString(item.identityCardValidityDate(), null),
                    Objects.toString(item.dateOfBirth(), null),
                    formatAddress(item),
                    Boolean.TRUE.equals(item.substitute()) ? "Ano" : "Ne"
            );
        });
    }

    private static String formatAddress(AccommodationListItemDto item) {
        List<String> parts = new ArrayList<>();
        if (item.addressStreet() != null) {
            parts.add(item.addressStreet());
        }
        String cityLine = buildCityLine(item.addressPostalCode(), item.addressCity());
        if (cityLine != null) {
            parts.add(cityLine);
        }
        if (item.addressCountry() != null) {
            parts.add(item.addressCountry());
        }
        return parts.isEmpty() ? null : String.join(", ", parts);
    }

    private static String buildCityLine(String postalCode, String city) {
        if (postalCode != null && city != null) {
            return postalCode + " " + city;
        }
        if (postalCode != null) {
            return postalCode;
        }
        return city;
    }
}
