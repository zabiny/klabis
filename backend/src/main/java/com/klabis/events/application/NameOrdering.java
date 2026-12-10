package com.klabis.events.application;

import java.util.Comparator;
import java.util.function.Function;

final class NameOrdering {

    private NameOrdering() {
    }

    static <T> Comparator<T> byName(Function<T, String> lastName, Function<T, String> firstName) {
        return Comparator.comparing(lastName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(firstName, String.CASE_INSENSITIVE_ORDER);
    }
}
