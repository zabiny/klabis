package com.klabis.common.tagging.domain;

import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TaggableRef;
import com.klabis.common.tagging.TaggableType;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface TagRepository {

    Tag save(Tag tag);

    List<Tag> findAll(TagFilter filter);

    Optional<Tag> findOne(TagFilter filter);

    void delete(TagId id);

    Set<TagId> findAttachedTagIds(TaggableRef object);

    Set<UUID> findObjectIdsAttachedToAny(Set<TagId> tagIds, TaggableType type);

    void replaceAttachments(TaggableRef object, Set<TagId> tagIds);

    void detachAll(TaggableRef object);
}
