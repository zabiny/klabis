package com.klabis.common.settings;

import org.springframework.util.Assert;

import java.util.function.Function;

public record SettingKey<T>(String name, Class<T> valueType, boolean encrypted,
                            Function<T, String> toText, Function<String, T> fromText) {

    public SettingKey {
        Assert.hasText(name, "Setting name must not be blank");
        Assert.notNull(valueType, "Value type must not be null");
        Assert.notNull(toText, "Text serializer must not be null");
        Assert.notNull(fromText, "Text parser must not be null");
    }

    public static SettingKey<String> string(String name, boolean encrypted) {
        return new SettingKey<>(name, String.class, encrypted, Function.identity(), Function.identity());
    }

    public static SettingKey<Integer> integer(String name, boolean encrypted) {
        return new SettingKey<>(name, Integer.class, encrypted, String::valueOf, text -> {
            try {
                return Integer.valueOf(text);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Setting '" + name + "' has a non-integer value: '" + text + "'", e);
            }
        });
    }
}
