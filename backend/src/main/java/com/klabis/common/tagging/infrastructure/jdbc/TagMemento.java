package com.klabis.common.tagging.infrastructure.jdbc;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TagSource;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.domain.Tag;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Transient;
import org.springframework.data.annotation.Version;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Table(schema = "common", value = "tags")
class TagMemento implements Persistable<UUID> {

    private static final String SEPARATOR = ",";

    @Id
    @Column("id")
    private UUID id;

    @Column("name")
    private String name;

    @Column("source_kind")
    private String sourceKind;

    @Column("source_id")
    private UUID sourceId;

    @Column("object_types")
    private String objectTypes;

    @CreatedDate
    @Column("created_at")
    private Instant createdAt;

    @CreatedBy
    @Column("created_by")
    private String createdBy;

    @LastModifiedDate
    @Column("modified_at")
    private Instant lastModifiedAt;

    @LastModifiedBy
    @Column("modified_by")
    private String lastModifiedBy;

    @Version
    @Column("version")
    private Long version;

    @Transient
    private boolean isNew = true;

    protected TagMemento() {
    }

    static TagMemento from(Tag tag) {
        TagMemento memento = new TagMemento();
        memento.id = tag.getId().uuid();
        memento.name = tag.getName();
        memento.sourceKind = tag.getSource().kind();
        memento.sourceId = tag.getSource().id();
        memento.objectTypes = tag.getObjectTypes().stream().map(Enum::name).sorted()
                .collect(Collectors.joining(SEPARATOR));

        memento.createdAt = tag.getCreatedAt();
        memento.createdBy = tag.getCreatedBy();
        memento.lastModifiedAt = tag.getLastModifiedAt();
        memento.lastModifiedBy = tag.getLastModifiedBy();
        memento.version = tag.getVersion();

        memento.isNew = tag.getAuditMetadata() == null;
        return memento;
    }

    Tag toTag() {
        Set<TaggableType> types = Arrays.stream(objectTypes.split(SEPARATOR))
                .map(TaggableType::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(TaggableType.class)));
        return Tag.reconstruct(
                new TagId(id),
                name,
                new TagSource(sourceKind, sourceId),
                types,
                new AuditMetadata(createdAt, createdBy, lastModifiedAt, lastModifiedBy, version));
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }
}
