package com.klabis.common.jdbc;

import com.klabis.common.concurrency.ConcurrencyConflicts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.data.jdbc.core.convert.JdbcConverter;
import org.springframework.data.relational.core.mapping.RelationalMappingContext;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * The one place every aggregate is saved through, by repositories and by direct users of the template alike,
 * so that no save can skip optimistic locking unnoticed.
 * <p>
 * Spring Data JDBC overwrites the stored row without any check when the version of an existing aggregate is
 * {@code null}, which happens when a persistence class does not carry the version back from the domain.
 * <p>
 * Being that one place, it also records the saves refused because of a change made at the same moment, including
 * those of listeners and jobs which never reach the error handler of the REST API.
 */
class VersionGuardingJdbcAggregateTemplate extends JdbcAggregateTemplate {

    private static final Logger LOG = LoggerFactory.getLogger(VersionGuardingJdbcAggregateTemplate.class);

    private final RelationalMappingContext mappingContext;

    private final ConcurrencyConflicts conflicts;

    VersionGuardingJdbcAggregateTemplate(ApplicationContext applicationContext,
                                         RelationalMappingContext mappingContext,
                                         JdbcConverter converter,
                                         DataAccessStrategy dataAccessStrategy,
                                         ConcurrencyConflicts conflicts) {
        super(applicationContext, mappingContext, converter, dataAccessStrategy);
        this.mappingContext = mappingContext;
        this.conflicts = conflicts;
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
        List<T> updated = aggregates.stream().filter(updates).toList();
        updated.forEach(this::requireVersion);
        // Read before saving: Spring Data raises the version of the instance before it runs the statement
        String ids = describe(updated, this::idOf);
        String versions = describe(updated, this::versionOf);
        try {
            return saving.get();
        } catch (OptimisticLockingFailureException e) {
            // A batch is saved from one repository, so all of it belongs to one area
            conflicts.sameMoment(aggregates.getFirst().getClass(), ids, versions);
            throw e;
        }
    }

    private <T> String describe(List<T> aggregates, Function<T, Object> value) {
        return aggregates.stream().map(value).map(String::valueOf).collect(Collectors.joining(","));
    }

    private Object idOf(Object aggregate) {
        return entityOf(aggregate).getIdentifierAccessor(aggregate).getIdentifier();
    }

    private Object versionOf(Object aggregate) {
        RelationalPersistentEntity<?> entity = entityOf(aggregate);
        return entity.hasVersionProperty()
                ? entity.getPropertyAccessor(aggregate).getProperty(entity.getRequiredVersionProperty())
                : null;
    }

    private boolean isExisting(Object aggregate) {
        return !entityOf(aggregate).isNew(aggregate);
    }

    private void requireVersion(Object aggregate) {
        // Persisted classes without a version property are covered by PersistenceArchitectureTest
        if (entityOf(aggregate).hasVersionProperty() && versionOf(aggregate) == null) {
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
