package com.klabis.events.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@MvcComponent
class RegisteredListCsvRenderer {

    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private static final CSVFormat CSV_FORMAT = CSVFormat.DEFAULT.builder()
            .setDelimiter(';')
            .setHeader("Jméno", "Příjmení", "Registrační číslo", "Kategorie", "Číslo čipu", "Stav účasti",
                    "Důvod omluvy", "Poznámka")
            .build();

    byte[] renderToBytes(List<RegisteredListItemDto> items) {
        var out = new ByteArrayOutputStream();
        out.writeBytes(UTF8_BOM);
        try (var writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
             var printer = new CSVPrinter(writer, CSV_FORMAT)) {
            for (RegisteredListItemDto item : items) {
                printer.printRecord(
                        item.firstName(),
                        item.lastName(),
                        item.registrationNumber(),
                        item.category(),
                        siCardOrRental(item),
                        participationLabel(item.participationState()),
                        item.excuseReason(),
                        item.internalNote()
                );
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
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
