package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.NotificationTypeHandler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
        Set<String> seen = new HashSet<>();
        List<ResolvedChange> resolved = new ArrayList<>();
        for (PreferenceChange change : changes) {
            if (!seen.add(change.type())) {
                throw new DuplicateNotificationTypeException(change.type());
            }
            NotificationType type = new NotificationType(change.type());
            NotificationTypeHandler<?> handler = types.find(type)
                    .orElseThrow(() -> new UnknownNotificationTypeException(change.type()));
            resolved.add(new ResolvedChange(type, handler, change));
        }

        NotificationPreferences preferences = preferencesOf(user);
        boolean changed = false;
        for (ResolvedChange row : resolved) {
            changed |= preferences.apply(row.type(), row.handler().defaults(), row.change().push(),
                    row.change().email());
        }
        if (changed) {
            repository.save(preferences);
        }
    }

    @Override
    public List<NotificationTypeHandler<?>> availableTypes() {
        return types.all();
    }

    private record ResolvedChange(NotificationType type, NotificationTypeHandler<?> handler,
                                  PreferenceChange change) {
    }
}
