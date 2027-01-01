package com.klabis.authorizationserver;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Optional;
import java.util.stream.Stream;

class SimpleObjectProvider<T> implements ObjectProvider<T> {
    public static <T> ObjectProvider<T> empty() {
        return new SimpleObjectProvider<>(null);
    }

    public static <T> ObjectProvider<T> of(T t) {
        return new SimpleObjectProvider<>(t);
    }

    private final T object;

    private SimpleObjectProvider(@Nullable T object) {
        this.object = object;
    }

    @Override
    public Stream<T> stream() {
        return Optional.ofNullable(object).stream();
    }
}
