package com.klabis.common.tagging.infrastructure.jdbc;

import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.domain.Tag;
import com.klabis.common.tagging.domain.TagFilter;
import com.klabis.common.tagging.domain.TagRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jmolecules.ddd.annotation.Repository;
import org.springframework.data.domain.Sort;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;

import java.util.List;
import java.util.Optional;

@SecondaryAdapter
@Repository
class TagRepositoryAdapter implements TagRepository {

    private final TagJdbcRepository jdbcRepository;
    private final JdbcAggregateTemplate jdbcAggregateTemplate;

    TagRepositoryAdapter(TagJdbcRepository jdbcRepository, JdbcAggregateTemplate jdbcAggregateTemplate) {
        this.jdbcRepository = jdbcRepository;
        this.jdbcAggregateTemplate = jdbcAggregateTemplate;
    }

    @Override
    public Tag save(Tag tag) {
        return jdbcRepository.save(TagMemento.from(tag)).toTag();
    }

    @Override
    public List<Tag> findAll(TagFilter filter) {
        if (filter.sourceIdIn() != null && filter.sourceIdIn().isEmpty()) {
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
        return Query.query(criteria).sort(Sort.by("name"));
    }
}
