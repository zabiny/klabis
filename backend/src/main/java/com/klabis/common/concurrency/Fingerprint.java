package com.klabis.common.concurrency;

import com.klabis.common.domain.Money;

import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Short value computed from the values of an edit form, which differs when they differ. Used instead of the version
 * when the version changes also with data outside the form.
 * <p>
 * Every component of the given record, and of the records within it, takes part, so a value added to a record cannot
 * be forgotten.
 */
public final class Fingerprint {

    private Fingerprint() {
    }

    /**
     * @return SHA-256 in hex of the names and values of the record components; the same on every run. The order of a
     * {@link Set} is ignored, the order of a {@link List} is not.
     * @throws IllegalArgumentException for a value which is not a string, number, boolean, UUID, enum, date, amount of
     *                                  money, record, optional, set or list: the text of other types may be incomplete
     *                                  or unstable
     */
    public static String of(Record values) {
        return sha256(componentsOf(values));
    }

    private static String componentsOf(Record values) {
        var text = new StringBuilder();
        for (RecordComponent component : values.getClass().getRecordComponents()) {
            text.append(component.getName()).append('=')
                    .append(textOf(valueOf(component, values), component))
                    .append(';');
        }
        return text.toString();
    }

    private static String textOf(Object value, RecordComponent component) {
        return switch (value) {
            case null -> "-";
            case Optional<?> optional -> textOf(optional.orElse(null), component);
            case String string -> scalar(string);
            case Enum<?> constant -> scalar(constant.name());
            case Number number -> scalar(number.toString());
            case Boolean bool -> scalar(bool.toString());
            case UUID uuid -> scalar(uuid.toString());
            case LocalDate date -> scalar(date.toString());
            case Money money -> scalar(money.format());
            // The type tells apart the variants of a sealed interface
            case Record record -> record.getClass().getSimpleName() + '{' + componentsOf(record) + '}';
            case Set<?> set -> elements(set.size(), set.stream().map(e -> textOf(e, component)).sorted().toList());
            case List<?> list -> elements(list.size(), list.stream().map(e -> textOf(e, component)).toList());
            default -> throw new IllegalArgumentException("Cannot take a fingerprint of the component "
                    + component.getName() + " of type " + value.getClass().getName());
        };
    }

    // The length keeps a value containing the separators from passing for other values
    private static String scalar(String written) {
        return written.length() + ":" + written;
    }

    private static String elements(int count, Collection<String> texts) {
        return count + "[" + String.join(",", texts) + "]";
    }

    private static Object valueOf(RecordComponent component, Record values) {
        try {
            var accessor = component.getAccessor();
            accessor.setAccessible(true);
            return accessor.invoke(values);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot read the component " + component.getName(), e);
        }
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
