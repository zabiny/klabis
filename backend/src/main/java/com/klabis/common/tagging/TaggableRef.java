package com.klabis.common.tagging;

import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.util.Assert;

import java.util.UUID;

/**
 * Opaque reference to a tagged object; the tagging component never loads the object.
 */
@ValueObject
public record TaggableRef(TaggableType type, UUID id) {

    public TaggableRef {
        Assert.notNull(type, "Taggable type is required");
        Assert.notNull(id, "Taggable id is required");
    }
}
