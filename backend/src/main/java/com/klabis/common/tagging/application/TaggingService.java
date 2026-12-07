package com.klabis.common.tagging.application;

import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TagSource;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.domain.Tag;
import com.klabis.common.tagging.domain.TagFilter;
import com.klabis.common.tagging.domain.TagRepository;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
class TaggingService implements TaggingPort {

    private final TagRepository tagRepository;

    TaggingService(TagRepository tagRepository) {
        this.tagRepository = tagRepository;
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
    public Set<TagId> tagIdsOf(String kind, Set<UUID> sourceIds) {
        return tagRepository.findAll(TagFilter.all().withSourceIn(kind, sourceIds)).stream()
                .map(Tag::getId)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Transactional(readOnly = true)
    @Override
    public List<Tag> listTags() {
        return tagRepository.findAll(TagFilter.all());
    }
}
