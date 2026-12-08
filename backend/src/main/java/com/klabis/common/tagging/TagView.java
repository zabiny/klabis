package com.klabis.common.tagging;

import org.jmolecules.ddd.annotation.ValueObject;

@ValueObject
public record TagView(TagId id, String name) {
}
