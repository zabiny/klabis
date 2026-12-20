package com.klabis.events.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import org.apache.commons.csv.CSVFormat;

import java.util.List;

@MvcComponent
class TransportListCsvRenderer {

    private static final CSVFormat CSV_FORMAT = CsvDocument.format("Jméno", "Příjmení", "Telefon", "Doprava", "Náhradník");

    byte[] renderToBytes(List<TransportListRowDto> rows) {
        return CsvDocument.render(CSV_FORMAT, rows, (row, sink) -> {
            sink.row(row.firstName(), row.lastName(), row.telephone(), vehicle(row), row.substitute() ? "Ano" : "Ne");
        });
    }

    private static String vehicle(TransportListRowDto row) {
        return switch (row.group()) {
            case CAR -> "Auto: " + row.driverName();
            case BUS -> "Autobus";
            case NOT_SEATED -> "";
        };
    }
}
