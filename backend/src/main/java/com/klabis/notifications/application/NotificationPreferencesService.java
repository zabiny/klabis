package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
class NotificationPreferencesService implements NotificationPreferencesPort {

    private final NotificationPreferencesRepository repository;

    NotificationPreferencesService(NotificationPreferencesRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    @Override
    public NotificationPreferences preferencesOf(UserId user) {
        return repository.findByUser(user).orElseGet(() -> NotificationPreferences.forUser(user));
    }

    @Transactional
    @Override
    public void changePreferences(UserId user, List<PreferenceChoice> choices) {
        NotificationPreferences preferences = preferencesOf(user);
        boolean changed = false;
        for (PreferenceChoice choice : choices) {
            changed |= preferences.apply(choice.type(), choice.defaults(), choice.push(), choice.email());
        }
        if (changed) {
            repository.save(preferences);
        }
    }
}
