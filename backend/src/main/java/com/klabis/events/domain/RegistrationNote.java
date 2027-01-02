package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

@ValueObject
public record RegistrationNote(String text) {

    public static final int MAX_LENGTH = 255;

    public RegistrationNote {
        Assert.hasText(text, "Registration note must not be blank");
        text = text.trim();
        if (text.codePointCount(0, text.length()) > MAX_LENGTH) {
            throw new IllegalArgumentException("Registration note must be at most " + MAX_LENGTH + " characters");
        }
    }

    /**
     * Blank input means "no note" and yields {@code null}.
     */
    public static @Nullable RegistrationNote ofNullable(@Nullable String text) {
        return text == null || text.isBlank() ? null : new RegistrationNote(text);
    }

    /**
     * For text that is not Klabis input (e.g. taken over from ORIS): never rejects, an over-long text is cut to
     * {@link #MAX_LENGTH} code points.
     */
    public static @Nullable RegistrationNote truncatingOf(@Nullable String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        if (trimmed.codePointCount(0, trimmed.length()) > MAX_LENGTH) {
            trimmed = trimmed.substring(0, trimmed.offsetByCodePoints(0, MAX_LENGTH));
        }
        return ofNullable(trimmed);
    }

    public static @Nullable String textOrNull(@Nullable RegistrationNote note) {
        return note == null ? null : note.text;
    }

    @Override
    public String toString() {
        return "RegistrationNote[***]";
    }
}
