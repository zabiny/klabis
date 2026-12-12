package com.klabis.common.tagging.application;

import com.klabis.common.tagging.TagId;
import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.tagging.TagSource;
import com.klabis.common.tagging.TagView;
import com.klabis.common.tagging.TaggableRef;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.domain.Tag;
import com.klabis.common.tagging.domain.TagFilter;
import com.klabis.common.tagging.domain.TagRepository;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
class TaggingService implements TaggingPort {

    private final TagRepository tagRepository;

    private final AuthorizationEvaluator authorizationEvaluator;

    // Resolved lazily: follower sources read tags through this very service.
    private final ObjectProvider<TagFollowerSource> followerSources;

    TaggingService(TagRepository tagRepository, AuthorizationEvaluator authorizationEvaluator,
                   ObjectProvider<TagFollowerSource> followerSources) {
        this.tagRepository = tagRepository;
        this.authorizationEvaluator = authorizationEvaluator;
        this.followerSources = followerSources;
    }

    @Transactional
    @Override
    public TagId defineTag(TagSource source, String name, Set<TaggableType> objectTypes) {
        Assert.state(tagRepository.findOne(TagFilter.all().withSourceIs(source)).isEmpty(),
                "Source " + source + " already has a tag");
        return tagRepository.save(Tag.define(source, name, objectTypes)).getId();
    }

    @Transactional
    @Override
    public void renameTagOf(TagSource source, String name) {
        Tag tag = tagRepository.findOne(TagFilter.all().withSourceIs(source))
                .orElseThrow(() -> new IllegalStateException("Source " + source + " has no tag"));
        tag.rename(name);
        tagRepository.save(tag);
    }

    @Transactional
    @Override
    public void removeTagOf(TagSource source) {
        tagRepository.findOne(TagFilter.all().withSourceIs(source))
                .ifPresent(tag -> tagRepository.delete(tag.getId()));
    }

    @Transactional(readOnly = true)
    @Override
    public Set<TagId> tagIds(TagFilter filter) {
        return tagRepository.findAll(filter).stream()
                .map(Tag::getId)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Transactional(readOnly = true)
    @Override
    public List<Tag> listTags() {
        return tagRepository.findAll(TagFilter.all());
    }

    @Transactional(readOnly = true)
    @Override
    public Set<TagId> assignableTags(TaggableType type) {
        Set<TagId> ofType = tagsOfType(type).stream().map(Tag::getId).collect(Collectors.toSet());
        if (authorizationEvaluator.has(Authority.TAGS_ASSIGN)) {
            return Set.copyOf(ofType);
        }
        Set<UUID> granted = authorizationEvaluator.targetIdsOf(Authority.TAGS_ASSIGN, TargetType.TAG);
        return ofType.stream()
                .filter(id -> granted.contains(id.uuid()))
                .collect(Collectors.toUnmodifiableSet());
    }

    @Transactional(readOnly = true)
    @Override
    public Set<TagId> assignedSelection(TaggableRef object) {
        Set<TagId> assignable = assignableTags(object.type());
        return tagRepository.findAttachedTagIds(object).stream()
                .filter(assignable::contains)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Transactional
    @Override
    public void changeTags(TaggableRef object, Set<TagId> selected) {
        Set<TagId> assignable = assignableTags(object.type());
        if (assignable.isEmpty()) {
            throw new InsufficientAuthorityException(Authority.TAGS_ASSIGN.getValue());
        }
        requireTagsForType(selected, object.type());
        if (!assignable.containsAll(selected)) {
            throw new InsufficientAuthorityException(Authority.TAGS_ASSIGN.getValue());
        }
        // Tags outside the assignable set stay attached, so saving never drops another group's tag.
        Set<TagId> result = new HashSet<>(tagRepository.findAttachedTagIds(object));
        result.removeAll(assignable);
        result.addAll(selected);
        tagRepository.replaceAttachments(object, result);
    }

    @Transactional
    @Override
    public void detachAll(TaggableRef object) {
        tagRepository.detachAll(object);
    }

    @Transactional(readOnly = true)
    @Override
    public Set<UUID> objectsTaggedWithAny(Set<TagId> tagIds, TaggableType type) {
        return tagRepository.findObjectIdsAttachedToAny(tagIds, type);
    }

    @Transactional(readOnly = true)
    @Override
    public Set<TagId> tagsFollowedBy(UserId user) {
        return followerSources.orderedStream()
                .flatMap(source -> source.tagsFollowedBy(user).stream())
                .collect(Collectors.toUnmodifiableSet());
    }

    @Transactional(readOnly = true)
    @Override
    public List<TagView> options(TaggableType type, boolean assignableOnly) {
        Set<TagId> assignable = assignableOnly ? assignableTags(type) : null;
        return tagsOfType(type).stream()
                .filter(tag -> assignable == null || assignable.contains(tag.getId()))
                .map(TaggingService::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public List<TagView> tagsOf(TaggableRef object) {
        Set<TagId> attached = tagRepository.findAttachedTagIds(object);
        return tagRepository.findAll(TagFilter.all().withIdIn(uuids(attached))).stream()
                .map(TaggingService::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public Map<TaggableRef, List<TagView>> tagsOf(Set<TaggableRef> objects) {
        Map<TaggableRef, Set<TagId>> attached = tagRepository.findAttachedTagIds(objects);
        Set<TagId> allTagIds = attached.values().stream().flatMap(Set::stream).collect(Collectors.toSet());
        Map<TagId, TagView> viewsById = tagRepository.findAll(TagFilter.all().withIdIn(uuids(allTagIds))).stream()
                .map(TaggingService::toView)
                .collect(Collectors.toMap(TagView::id, view -> view, (a, b) -> a, LinkedHashMap::new));
        Map<TagId, Integer> rank = new HashMap<>();
        viewsById.keySet().forEach(id -> rank.put(id, rank.size()));
        return attached.entrySet().stream().collect(Collectors.toUnmodifiableMap(
                Map.Entry::getKey,
                entry -> entry.getValue().stream()
                        .filter(rank::containsKey)
                        .sorted(Comparator.comparing(rank::get))
                        .map(viewsById::get)
                        .toList()));
    }

    private void requireTagsForType(Set<TagId> selected, TaggableType type) {
        List<Tag> found = tagRepository.findAll(TagFilter.all().withIdIn(uuids(selected)));
        if (found.size() != selected.size()) {
            throw new InvalidTagException("Unknown tag selected");
        }
        if (found.stream().anyMatch(tag -> !tag.getObjectTypes().contains(type))) {
            throw new InvalidTagException("Tag cannot be attached to " + type);
        }
    }

    private List<Tag> tagsOfType(TaggableType type) {
        return tagRepository.findAll(TagFilter.all()).stream()
                .filter(tag -> tag.getObjectTypes().contains(type))
                .toList();
    }

    private static Set<UUID> uuids(Set<TagId> ids) {
        return ids.stream().map(TagId::uuid).collect(Collectors.toSet());
    }

    private static TagView toView(Tag tag) {
        return new TagView(tag.getId(), tag.getName());
    }
}
