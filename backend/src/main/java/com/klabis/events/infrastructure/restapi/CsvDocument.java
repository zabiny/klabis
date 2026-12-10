package com.klabis.events.infrastructure.restapi;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;

final class CsvDocument {

    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private static final Pattern PHONE_NUMBER = Pattern.compile("^\\+[\\d ]+$");

    private CsvDocument() {
    }

    static CSVFormat format(String... header) {
        return CSVFormat.DEFAULT.builder()
                .setDelimiter(';')
                .setHeader(header)
                .build();
    }

    static <T> byte[] render(CSVFormat format, List<T> items, BiConsumer<T, RowSink> rowWriter) {
        var out = new ByteArrayOutputStream();
        out.writeBytes(UTF8_BOM);
        try (var writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
             var printer = new CSVPrinter(writer, format)) {
            RowSink sink = cells -> {
                Object[] safe = new Object[cells.length];
                for (int i = 0; i < cells.length; i++) {
                    safe[i] = neutralizeFormula(cells[i]);
                }
                try {
                    printer.printRecord(safe);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            };
            for (T item : items) {
                rowWriter.accept(item, sink);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    // Spreadsheet applications evaluate cells starting with these characters as formulas; phone numbers are exempt.
    private static Object neutralizeFormula(Object cell) {
        if (cell instanceof String text && !text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0
                && !PHONE_NUMBER.matcher(text).matches()) {
            return "'" + text;
        }
        return cell;
    }

    @FunctionalInterface
    interface RowSink {
        void row(Object... cells);
    }
}
