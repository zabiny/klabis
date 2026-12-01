package com.klabis.notifications.infrastructure.jdbc;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jmolecules.ddd.annotation.Repository;

import java.util.Optional;

@SecondaryAdapter
@Repository
class NotificationPreferencesRepositoryAdapter implements NotificationPreferencesRepository {

    private final NotificationPreferencesJdbcRepository jdbcRepository;

    NotificationPreferencesRepositoryAdapter(NotificationPreferencesJdbcRepository jdbcRepository) {
        this.jdbcRepository = jdbcRepository;
    }

    @Override
    public NotificationPreferences save(NotificationPreferences preferences) {
        return jdbcRepository.save(NotificationPreferencesMemento.from(preferences)).toNotificationPreferences();
    }

    @Override
    public Optional<NotificationPreferences> findByUser(UserId user) {
        return jdbcRepository.findById(user.uuid()).map(NotificationPreferencesMemento::toNotificationPreferences);
    }
}
