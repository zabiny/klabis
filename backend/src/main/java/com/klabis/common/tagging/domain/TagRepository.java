package com.klabis.common.tagging.domain;

import com.klabis.common.tagging.TagId;

import java.util.List;
import java.util.Optional;

public interface TagRepository {

    Tag save(Tag tag);

    List<Tag> findAll(TagFilter filter);

    Optional<Tag> findOne(TagFilter filter);

    void delete(TagId id);
}
