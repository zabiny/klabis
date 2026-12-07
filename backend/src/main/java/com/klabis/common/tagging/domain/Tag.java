package com.klabis.common.tagging.domain;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.common.domain.KlabisAggregateRoot;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TagSource;
import com.klabis.common.tagging.TaggableType;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;
import org.springframework.util.Assert;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

@AggregateRoot
public class Tag extends KlabisAggregateRoot<Tag, TagId> {

    private static final int MAX_NAME_LENGTH = 200;

    @Identity
    private final TagId id;
    private String name;
    private final TagSource source;
    private final Set<TaggableType> objectTypes;

    private Tag(TagId id, String name, TagSource source, Set<TaggableType> objectTypes) {
        Assert.notNull(id, "Tag id is required");
        Assert.notNull(source, "Tag source is required");
        validateName(name);
        Assert.notEmpty(objectTypes, "A tag must list at least one object type");
        this.id = id;
        this.name = name;
        this.source = source;
        this.objectTypes = EnumSet.copyOf(objectTypes);
    }

    public static Tag define(TagSource source, String name, Set<TaggableType> objectTypes) {
        return new Tag(TagId.generate(), name, source, objectTypes);
    }

    public static Tag reconstruct(TagId id, String name, TagSource source, Set<TaggableType> objectTypes,
                                  AuditMetadata auditMetadata) {
        Tag tag = new Tag(id, name, source, objectTypes);
        tag.updateAuditMetadata(auditMetadata);
        return tag;
    }

    public void rename(String name) {
        validateName(name);
        this.name = name;
    }

    private static void validateName(String name) {
        Assert.hasText(name, "Tag name is required");
        Assert.isTrue(name.length() <= MAX_NAME_LENGTH, "Tag name must not exceed 200 characters");
    }

    @Override
    public TagId getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public TagSource getSource() {
        return source;
    }

    public Set<TaggableType> getObjectTypes() {
        return Collections.unmodifiableSet(objectTypes);
    }
}
