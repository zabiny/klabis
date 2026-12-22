package com.klabis.notifications.domain;

import org.jmolecules.ddd.annotation.ValueObject;

import java.util.Arrays;
import java.util.Optional;

/**
 * Part of the application notifications come from: the unit of the push and e-mail setting. The constants are
 * declared in the order in which they are displayed.
 */
@ValueObject
public enum NotificationCategory {

    FINANCE("Finance", new ChannelDefaults(true, true)),
    TRAINING_GROUPS("Tréninkové skupiny", new ChannelDefaults(true, false)),
    GROUPS("Skupiny", new ChannelDefaults(true, true)),
    REGISTRATIONS("Přihlášky", new ChannelDefaults(true, true)),
    EVENT_COORDINATION("Vedoucí akce", new ChannelDefaults(true, true));

    private final String label;
    private final ChannelDefaults defaults;

    NotificationCategory(String label, ChannelDefaults defaults) {
        this.label = label;
        this.defaults = defaults;
    }

    public static Optional<NotificationCategory> findByKey(String key) {
        return Arrays.stream(values()).filter(category -> category.key().equals(key)).findFirst();
    }

    public String key() {
        return name();
    }

    public String label() {
        return label;
    }

    public ChannelDefaults defaults() {
        return defaults;
    }
}
