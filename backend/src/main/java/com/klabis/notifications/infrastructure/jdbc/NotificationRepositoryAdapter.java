package com.klabis.notifications.infrastructure.jdbc;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.application.NotificationTypeMapper;
import com.klabis.notifications.application.NotificationTypeRegistry;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jmolecules.ddd.annotation.Repository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@SecondaryAdapter
@Repository
class NotificationRepositoryAdapter implements NotificationRepository {

    private static final Logger log = LoggerFactory.getLogger(NotificationRepositoryAdapter.class);
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "occurred_at", "id");

    private final NotificationJdbcRepository jdbcRepository;
    private final JdbcAggregateTemplate jdbcAggregateTemplate;
    // Resolved lazily: every @DataJdbcTest scanning repository adapters would otherwise need the registry bean.
    private final ObjectProvider<NotificationTypeRegistry> registryProvider;

    NotificationRepositoryAdapter(NotificationJdbcRepository jdbcRepository,
                                  JdbcAggregateTemplate jdbcAggregateTemplate,
                                  ObjectProvider<NotificationTypeRegistry> registryProvider) {
        this.jdbcRepository = jdbcRepository;
        this.jdbcAggregateTemplate = jdbcAggregateTemplate;
        this.registryProvider = registryProvider;
    }

    @Override
    public Notification save(Notification notification) {
        NotificationMemento saved = jdbcRepository.save(
                NotificationMemento.from(notification, registry().mapperFor(notification)));
        return restore(saved).orElseThrow();
    }

    @Override
    public Optional<Notification> findOne(NotificationFilter filter) {
        return jdbcAggregateTemplate.findOne(toQuery(filter), NotificationMemento.class).flatMap(this::restore);
    }

    @Override
    public List<Notification> findAll(NotificationFilter filter) {
        return jdbcAggregateTemplate.findAll(toQuery(filter).sort(NEWEST_FIRST), NotificationMemento.class).stream()
                .flatMap(memento -> restore(memento).stream())
                .toList();
    }

    @Override
    public Page<Notification> findAll(NotificationFilter filter, Pageable pageable) {
        List<Notification> content = jdbcAggregateTemplate
                .findAll(toQuery(filter).sort(NEWEST_FIRST).with(pageable), NotificationMemento.class).stream()
                .flatMap(memento -> restore(memento).stream())
                .toList();
        return new PageImpl<>(content, pageable, count(filter));
    }

    @Override
    public long count(NotificationFilter filter) {
        return jdbcAggregateTemplate.count(toQuery(filter), NotificationMemento.class);
    }

    @Override
    public int markAllRead(UserId recipient, Instant readAt) {
        return jdbcRepository.markAllRead(recipient.uuid(), readAt);
    }

    @Override
    public int deleteOccurredBefore(Instant threshold) {
        return jdbcRepository.deleteByOccurredAtBefore(threshold);
    }

    private NotificationTypeRegistry registry() {
        return registryProvider.getObject();
    }

    // A type whose mapper was removed is skipped rather than failing the whole read; retention deletes it later.
    private Optional<Notification> restore(NotificationMemento memento) {
        Optional<NotificationTypeMapper<?, ?>> mapper = registry().findMapper(memento.notificationType());
        if (mapper.isEmpty()) {
            log.warn("Skipping notification of unknown type '{}'", memento.notificationType());
            return Optional.empty();
        }
        @SuppressWarnings("unchecked")
        var typed = (NotificationTypeMapper<Notification, Object>) mapper.get();
        return Optional.of(memento.toNotification(typed));
    }

    private static Query toQuery(NotificationFilter filter) {
        Criteria criteria = Criteria.empty();
        if (filter.recipient() != null) {
            criteria = criteria.and("recipient_id").is(filter.recipient().uuid());
        }
        if (filter.id() != null) {
            criteria = criteria.and("id").is(filter.id().value());
        }
        if (filter.unread() != null) {
            criteria = filter.unread() ? criteria.and("read_at").isNull() : criteria.and("read_at").isNotNull();
        }
        if (filter.types() != null) {
            criteria = criteria.and("type").in(filter.types().stream().map(NotificationType::key).toList());
        }
        return Query.query(criteria);
    }
}
