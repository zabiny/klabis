package com.klabis.common.tagging.domain;

import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TaggableRef;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface TagRepository {

    Tag save(Tag tag);

    List<Tag> findAll(TagFilter filter);

    Optional<Tag> findOne(TagFilter filter);

    void delete(TagId id);

    Set<TagId> findAttachedTagIds(TaggableRef object);

    void replaceAttachments(TaggableRef object, Set<TagId> tagIds);

    void detachAll(TaggableRef object);
}
