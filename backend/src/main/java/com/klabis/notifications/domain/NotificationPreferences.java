package com.klabis.notifications.domain;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.common.domain.KlabisAggregateRoot;
import com.klabis.common.users.UserId;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;
import org.springframework.util.Assert;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@AggregateRoot
public class NotificationPreferences extends KlabisAggregateRoot<NotificationPreferences, UserId> {

    @Identity
    private final UserId id;
    private final Map<NotificationCategory, ChannelSetting> overrides;

    private NotificationPreferences(UserId id, Map<NotificationCategory, ChannelSetting> overrides,
                                    AuditMetadata auditMetadata) {
        Assert.notNull(id, "User is required");
        this.id = id;
        this.overrides = new HashMap<>(overrides);
        updateAuditMetadata(auditMetadata);
    }

    public static NotificationPreferences forUser(UserId user) {
        return new NotificationPreferences(user, Map.of(), null);
    }

    public static NotificationPreferences reconstruct(UserId user, Map<NotificationCategory, ChannelSetting> overrides,
                                                      AuditMetadata auditMetadata) {
        return new NotificationPreferences(user, overrides, auditMetadata);
    }

    public boolean isEnabled(NotificationCategory category, NotificationChannel channel) {
        if (channel == NotificationChannel.FEED) {
            return true;
        }
        Boolean override = overrides.getOrDefault(category, ChannelSetting.UNSET).valueFor(channel);
        if (override != null) {
            return override;
        }
        return channel == NotificationChannel.PUSH ? category.defaults().push() : category.defaults().email();
    }

    /**
     * Applies a full row of the settings table. A value equal to the category's default is stored as "no
     * override", so a later change of that default still reaches the user.
     *
     * @return whether the stored overrides changed
     */
    public boolean apply(NotificationCategory category, boolean push, boolean email) {
        Assert.notNull(category, "Notification category is required");
        ChannelSetting before = overrides.getOrDefault(category, ChannelSetting.UNSET);
        ChannelSetting after = new ChannelSetting(
                push == category.defaults().push() ? null : push,
                email == category.defaults().email() ? null : email);
        if (after.equals(before)) {
            return false;
        }
        if (after.equals(ChannelSetting.UNSET)) {
            overrides.remove(category);
        } else {
            overrides.put(category, after);
        }
        return true;
    }

    public Map<NotificationCategory, ChannelSetting> overrides() {
        return Collections.unmodifiableMap(overrides);
    }

    @Override
    public UserId getId() {
        return id;
    }
}
