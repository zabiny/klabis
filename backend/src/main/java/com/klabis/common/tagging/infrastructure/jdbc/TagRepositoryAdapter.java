package com.klabis.common.tagging.infrastructure.jdbc;

import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TaggableRef;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.domain.Tag;
import com.klabis.common.tagging.domain.TagFilter;
import com.klabis.common.tagging.domain.TagRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jmolecules.ddd.annotation.Repository;
import org.springframework.data.domain.Sort;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@SecondaryAdapter
@Repository
class TagRepositoryAdapter implements TagRepository {

    private final TagJdbcRepository jdbcRepository;
    private final JdbcAggregateTemplate jdbcAggregateTemplate;
    private final JdbcClient jdbcClient;

    TagRepositoryAdapter(TagJdbcRepository jdbcRepository, JdbcAggregateTemplate jdbcAggregateTemplate,
                         JdbcClient jdbcClient) {
        this.jdbcRepository = jdbcRepository;
        this.jdbcAggregateTemplate = jdbcAggregateTemplate;
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Tag save(Tag tag) {
        return jdbcRepository.save(TagMemento.from(tag)).toTag();
    }

    @Override
    public List<Tag> findAll(TagFilter filter) {
        if (filter.sourceIdIn() != null && filter.sourceIdIn().isEmpty()
                || filter.idIn() != null && filter.idIn().isEmpty()) {
            return List.of();
        }
        return jdbcAggregateTemplate.findAll(toQuery(filter), TagMemento.class).stream()
                .map(TagMemento::toTag)
                .toList();
    }

    @Override
    public Optional<Tag> findOne(TagFilter filter) {
        List<Tag> results = findAll(filter);
        if (results.size() > 1) {
            throw new IllegalStateException(
                    "findOne expected at most 1 result but filter matched " + results.size() + " rows");
        }
        return results.stream().findFirst();
    }

    @Override
    public void delete(TagId id) {
        jdbcRepository.deleteById(id.uuid());
    }

    @Override
    public Set<TagId> findAttachedTagIds(TaggableRef object) {
        return jdbcClient.sql("SELECT tag_id FROM common.tag_attachments WHERE object_type = :type AND object_id = :id")
                .param("type", object.type().name())
                .param("id", object.id())
                .query(UUID.class)
                .list().stream()
                .map(TagId::new)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public Map<TaggableRef, Set<TagId>> findAttachedTagIds(Set<TaggableRef> objects) {
        Map<TaggableRef, Set<TagId>> result = new HashMap<>();
        objects.stream().collect(Collectors.groupingBy(TaggableRef::type)).forEach((type, refs) ->
                jdbcClient.sql("SELECT tag_id, object_id FROM common.tag_attachments WHERE object_type = :type AND object_id IN (:ids)")
                        .param("type", type.name())
                        .param("ids", refs.stream().map(TaggableRef::id).toList())
                        .query((rs, rowNum) -> Map.entry(rs.getObject("object_id", UUID.class), rs.getObject("tag_id", UUID.class)))
                        .list()
                        .forEach(row -> result.computeIfAbsent(new TaggableRef(type, row.getKey()), key -> new java.util.HashSet<>())
                                .add(new TagId(row.getValue()))));
        return Map.copyOf(result);
    }

    @Override
    public Set<UUID> findObjectIdsAttachedToAny(Set<TagId> tagIds, TaggableType type) {
        if (tagIds.isEmpty()) {
            return Set.of();
        }
        return jdbcClient.sql("SELECT DISTINCT object_id FROM common.tag_attachments WHERE object_type = :type AND tag_id IN (:tagIds)")
                .param("type", type.name())
                .param("tagIds", tagIds.stream().map(TagId::uuid).toList())
                .query(UUID.class)
                .set();
    }

    @Override
    public void replaceAttachments(TaggableRef object, Set<TagId> tagIds) {
        detachAll(object);
        tagIds.forEach(tagId -> jdbcClient.sql(
                        "INSERT INTO common.tag_attachments (tag_id, object_type, object_id) VALUES (:tag, :type, :id)")
                .param("tag", tagId.uuid())
                .param("type", object.type().name())
                .param("id", object.id())
                .update());
    }

    @Override
    public void detachAll(TaggableRef object) {
        jdbcClient.sql("DELETE FROM common.tag_attachments WHERE object_type = :type AND object_id = :id")
                .param("type", object.type().name())
                .param("id", object.id())
                .update();
    }

    private static Query toQuery(TagFilter filter) {
        Criteria criteria = Criteria.empty();
        if (filter.sourceIs() != null) {
            criteria = criteria
                    .and("sourceKind").is(filter.sourceIs().kind())
                    .and("sourceId").is(filter.sourceIs().id());
        }
        if (filter.sourceKind() != null) {
            criteria = criteria.and("sourceKind").is(filter.sourceKind());
        }
        if (filter.sourceIdIn() != null) {
            criteria = criteria.and("sourceId").in(filter.sourceIdIn());
        }
        if (filter.idIn() != null) {
            criteria = criteria.and("id").in(filter.idIn());
        }
        return Query.query(criteria).sort(Sort.by("name"));
    }
}
