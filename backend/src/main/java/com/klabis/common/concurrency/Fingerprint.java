package com.klabis.common.concurrency;

import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Short value computed from the values of an edit form, which differs when they differ. Used instead of the version
 * when the version changes also with data outside the form.
 * <p>
 * Every component of the given record takes part, so a value added to the record cannot be forgotten.
 */
public final class Fingerprint {

    private Fingerprint() {
    }

    /**
     * @return SHA-256 in hex of the names and values of the record components; the same on every run
     * @throws IllegalArgumentException for a component which is not a string, number, boolean, UUID or enum: the text
     *                                  of other types may be incomplete or unstable
     */
    public static String of(Record values) {
        var text = new StringBuilder();
        for (RecordComponent component : values.getClass().getRecordComponents()) {
            text.append(component.getName()).append('=');
            Object value = valueOf(component, values);
            if (value == null) {
                text.append('-');
            } else {
                // The length keeps a value containing the separators from passing for other values
                String written = value instanceof Enum<?> constant ? constant.name() : value.toString();
                text.append(written.length()).append(':').append(written);
            }
            text.append(';');
        }
        return sha256(text.toString());
    }

    private static Object valueOf(RecordComponent component, Record values) {
        try {
            var accessor = component.getAccessor();
            accessor.setAccessible(true);
            Object value = accessor.invoke(values);
            if (value == null || value instanceof String || value instanceof Number || value instanceof Boolean
                    || value instanceof UUID || value instanceof Enum<?>) {
                return value;
            }
            throw new IllegalArgumentException("Cannot take a fingerprint of the component " + component.getName()
                    + " of type " + value.getClass().getName());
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
