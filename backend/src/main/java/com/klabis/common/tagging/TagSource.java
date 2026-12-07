package com.klabis.common.tagging;

import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.util.Assert;

import java.util.UUID;

/**
 * Identifies who defined a tag. A source has at most one tag.
 */
@ValueObject
public record TagSource(String kind, UUID id) {

    public TagSource {
        Assert.hasText(kind, "Tag source kind is required");
        Assert.notNull(id, "Tag source id is required");
    }
}
