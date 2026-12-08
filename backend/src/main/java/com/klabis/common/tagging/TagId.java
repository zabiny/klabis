package com.klabis.common.tagging;

import org.jmolecules.ddd.annotation.ValueObject;
import org.jmolecules.ddd.types.Identifier;
import org.springframework.util.Assert;

import java.util.UUID;

@ValueObject
public record TagId(UUID value) implements Identifier {

    public TagId {
        Assert.notNull(value, "Tag id is required");
    }

    public static TagId generate() {
        return new TagId(UUID.randomUUID());
    }

    public UUID uuid() {
        return value;
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
