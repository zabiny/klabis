package com.klabis.events.infrastructure.restapi;

import org.jspecify.annotations.Nullable;

import java.util.Optional;

record SortParam(String field, boolean descending) {

    static Optional<SortParam> parse(@Nullable String sort) {
        if (sort == null || sort.isBlank()) {
            return Optional.empty();
        }
        String[] parts = sort.split(",", 2);
        return Optional.of(new SortParam(parts[0].trim(), parts.length > 1 && "desc".equalsIgnoreCase(parts[1].trim())));
    }
}
