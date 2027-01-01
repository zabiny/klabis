package com.klabis.common.jdbc;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.data.jdbc.core.convert.JdbcConverter;
import org.springframework.data.relational.core.mapping.RelationalMappingContext;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.StreamSupport;

/**
 * The one place every aggregate is saved through, by repositories and by direct users of the template alike,
 * so that no save can skip optimistic locking unnoticed.
 * <p>
 * Spring Data JDBC overwrites the stored row without any check when the version of an existing aggregate is
 * {@code null}, which happens when a persistence class does not carry the version back from the domain.
 */
class VersionGuardingJdbcAggregateTemplate extends JdbcAggregateTemplate {

    private static final Logger LOG = LoggerFactory.getLogger(VersionGuardingJdbcAggregateTemplate.class);

    private final RelationalMappingContext mappingContext;

    VersionGuardingJdbcAggregateTemplate(ApplicationContext applicationContext,
                                         RelationalMappingContext mappingContext,
                                         JdbcConverter converter,
                                         DataAccessStrategy dataAccessStrategy) {
        super(applicationContext, mappingContext, converter, dataAccessStrategy);
        this.mappingContext = mappingContext;
    }

    @Override
    public <T> T save(T aggregate) {
        return guarded(List.of(aggregate), this::isExisting, () -> super.save(aggregate));
    }

    @Override
    public <T> List<T> saveAll(Iterable<T> aggregates) {
        List<T> batch = toList(aggregates);
        return guarded(batch, this::isExisting, () -> super.saveAll(batch));
    }

    @Override
    public <T> T update(T aggregate) {
        return guarded(List.of(aggregate), any -> true, () -> super.update(aggregate));
    }

    @Override
    public <T> List<T> updateAll(Iterable<T> aggregates) {
        List<T> batch = toList(aggregates);
        return guarded(batch, any -> true, () -> super.updateAll(batch));
    }

    private <T, R> R guarded(List<T> aggregates, Predicate<T> updates, Supplier<R> saving) {
        aggregates.stream().filter(updates).forEach(this::requireVersion);
        return saving.get();
    }

    private boolean isExisting(Object aggregate) {
        return !entityOf(aggregate).isNew(aggregate);
    }

    private void requireVersion(Object aggregate) {
        RelationalPersistentEntity<?> entity = entityOf(aggregate);
        // Persisted classes without a version property are covered by PersistenceArchitectureTest
        if (entity.hasVersionProperty()
                && entity.getPropertyAccessor(aggregate).getProperty(entity.getRequiredVersionProperty()) == null) {
            String message = "Refusing to update %s without a version: it would overwrite concurrent changes"
                    .formatted(aggregate.getClass().getName());
            LOG.error(message);
            throw new InvalidDataAccessApiUsageException(message);
        }
    }

    private RelationalPersistentEntity<?> entityOf(Object aggregate) {
        return mappingContext.getRequiredPersistentEntity(aggregate.getClass());
    }

    private static <T> List<T> toList(Iterable<T> aggregates) {
        return StreamSupport.stream(aggregates.spliterator(), false).toList();
    }
}
