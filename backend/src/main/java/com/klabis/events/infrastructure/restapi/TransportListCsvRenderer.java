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
class TransportListCsvRenderer {

    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private static final CSVFormat CSV_FORMAT = CSVFormat.DEFAULT.builder()
            .setDelimiter(';')
            .setHeader("Jméno", "Příjmení", "Telefon")
            .build();

    byte[] renderToBytes(List<TransportListRowDto> rows) {
        var out = new ByteArrayOutputStream();
        out.writeBytes(UTF8_BOM);
        try (var writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
             var printer = new CSVPrinter(writer, CSV_FORMAT)) {
            for (TransportListRowDto row : rows) {
                printer.printRecord(row.firstName(), row.lastName(), row.telephone());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }
}
