package com.klabis.events.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import org.apache.commons.csv.CSVFormat;

import java.util.List;

@MvcComponent
class RegisteredListCsvRenderer {

    private static final CSVFormat CSV_FORMAT = CsvDocument.format("Jméno", "Příjmení", "Registrační číslo", "Kategorie", "Číslo čipu", "Stav účasti",
                    "Důvod omluvy", "Poznámka");

    byte[] renderToBytes(List<RegisteredListItemDto> items) {
        return CsvDocument.render(CSV_FORMAT, items, (item, sink) -> {
            sink.row(
                    item.firstName(),
                    item.lastName(),
                    item.registrationNumber(),
                    item.category(),
                    siCardOrRental(item),
                    participationLabel(item.participationState()),
                    item.excuseReason(),
                    item.internalNote()
            );
        });
    }

    static String siCardOrRental(RegisteredListItemDto item) {
        return Boolean.TRUE.equals(item.wantsToRentSi()) ? "půjčit" : item.siCardNumber();
    }

    private static String participationLabel(RegisteredListItemDtoParticipationState state) {
        if (state == null) {
            return null;
        }
        return switch (state) {
            case EXCUSED -> "omluven";
            case PRESENT -> "přítomen";
            case ABSENT -> "nepřítomen";
            case ATTENDED_UNRECORDED -> "zúčastnil se";
        };
    }
}
