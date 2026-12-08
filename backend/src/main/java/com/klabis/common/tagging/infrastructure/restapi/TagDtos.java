package com.klabis.common.tagging.infrastructure.restapi;

import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TagView;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class TagDtos {

    private TagDtos() {
    }

    public static AssignedTagResponse assignedTag(TagView tag) {
        return AssignedTagResponseBuilder.builder().id(tag.id().uuid()).name(tag.name()).build();
    }

    public static List<AssignedTagResponse> assignedTags(Collection<TagView> tags) {
        return tags.stream().map(TagDtos::assignedTag).toList();
    }

    public static TagSelectionResponse selection(Set<TagId> tagIds) {
        return TagSelectionResponseBuilder.builder()
                .tagIds(tagIds.stream().map(TagId::uuid).collect(Collectors.toUnmodifiableSet()))
                .build();
    }

    public static Set<TagId> tagIds(ChangeTagsRequest request) {
        return request.tagIds().stream().map(TagId::new).collect(Collectors.toUnmodifiableSet());
    }
}
