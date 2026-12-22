package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.NotificationCategory;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import com.klabis.notifications.domain.NotificationTypeHandler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
class NotificationPreferencesService implements NotificationPreferencesPort {

    private final NotificationPreferencesRepository repository;
    private final NotificationTypes types;

    NotificationPreferencesService(NotificationPreferencesRepository repository, NotificationTypes types) {
        this.repository = repository;
        this.types = types;
    }

    @Transactional(readOnly = true)
    @Override
    public NotificationPreferences preferencesOf(UserId user) {
        return repository.findByUser(user).orElseGet(() -> NotificationPreferences.forUser(user));
    }

    @Transactional
    @Override
    public void changePreferences(UserId user, List<PreferenceChange> changes) {
        Map<NotificationCategory, PreferenceChange> resolved = new LinkedHashMap<>();
        for (PreferenceChange change : changes) {
            NotificationCategory category = NotificationCategory.findByKey(change.category())
                    .orElseThrow(() -> new UnknownNotificationCategoryException(change.category()));
            if (resolved.put(category, change) != null) {
                throw new DuplicateNotificationCategoryException(change.category());
            }
        }

        NotificationPreferences preferences = preferencesOf(user);
        boolean changed = false;
        for (var row : resolved.entrySet()) {
            changed |= preferences.apply(row.getKey(), row.getValue().push(), row.getValue().email());
        }
        if (changed) {
            repository.save(preferences);
        }
    }

    @Override
    public List<NotificationTypeHandler<?>> availableTypes() {
        return types.all();
    }
}
