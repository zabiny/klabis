package com.klabis.common.tagging.application;

import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TagSource;
import com.klabis.common.tagging.TagView;
import com.klabis.common.tagging.TaggableRef;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.domain.Tag;
import com.klabis.common.tagging.domain.TagFilter;
import com.klabis.common.users.UserId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@PrimaryPort
public interface TaggingPort {

    TagId defineTag(TagSource source, String name, Set<TaggableType> objectTypes);

    void renameTagOf(TagSource source, String name);

    void removeTagOf(TagSource source);

    Set<TagId> tagIds(TagFilter filter);

    List<Tag> listTags();

    Set<TagId> assignableTags(TaggableType type);

    Set<TagId> assignedSelection(TaggableRef object);

    void changeTags(TaggableRef object, Set<TagId> selected);

    void detachAll(TaggableRef object);

    Set<UUID> objectsTaggedWithAny(Set<TagId> tagIds, TaggableType type);

    Set<TagId> tagsFollowedBy(UserId user);

    /**
     * Tags listing {@code type}, in name order; with {@code assignableOnly} only those the caller may attach
     * (see {@link #assignableTags}).
     */
    List<TagView> options(TaggableType type, boolean assignableOnly);

    List<TagView> tagsOf(TaggableRef object);

    Map<TaggableRef, List<TagView>> tagsOf(Set<TaggableRef> objects);
}
