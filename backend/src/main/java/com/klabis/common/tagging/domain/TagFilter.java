package com.klabis.common.tagging.domain;

import com.klabis.common.tagging.TagSource;
import org.jmolecules.ddd.annotation.ValueObject;

import java.util.Set;
import java.util.UUID;

/**
 * Filter criteria for querying {@code Tag} aggregates. Null means no restriction on that dimension;
 * non-null criteria are combined with AND. An empty set of source ids matches nothing.
 */
@ValueObject
public record TagFilter(TagSource sourceIs, String sourceKind, Set<UUID> sourceIdIn) {

    public static TagFilter all() {
        return new TagFilter(null, null, null);
    }

    public TagFilter withSourceIs(TagSource source) {
        return new TagFilter(source, this.sourceKind, this.sourceIdIn);
    }

    public TagFilter withSourceIn(String kind, Set<UUID> sourceIds) {
        return new TagFilter(this.sourceIs, kind, sourceIds);
    }
}
