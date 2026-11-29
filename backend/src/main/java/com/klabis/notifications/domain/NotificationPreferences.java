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
    private final Map<NotificationType, ChannelSetting> overrides;

    private NotificationPreferences(UserId id, Map<NotificationType, ChannelSetting> overrides,
                                    AuditMetadata auditMetadata) {
        Assert.notNull(id, "User is required");
        this.id = id;
        this.overrides = new HashMap<>(overrides);
        updateAuditMetadata(auditMetadata);
    }

    public static NotificationPreferences forUser(UserId user) {
        return new NotificationPreferences(user, Map.of(), null);
    }

    public static NotificationPreferences reconstruct(UserId user, Map<NotificationType, ChannelSetting> overrides,
                                                      AuditMetadata auditMetadata) {
        return new NotificationPreferences(user, overrides, auditMetadata);
    }

    public boolean isEnabled(NotificationType type, NotificationChannel channel, ChannelDefaults defaults) {
        if (channel == NotificationChannel.FEED) {
            return true;
        }
        Boolean override = overrides.getOrDefault(type, ChannelSetting.UNSET).valueFor(channel);
        if (override != null) {
            return override;
        }
        return channel == NotificationChannel.PUSH ? defaults.push() : defaults.email();
    }

    public void change(NotificationType type, NotificationChannel channel, boolean enabled) {
        Assert.notNull(type, "Notification type is required");
        Assert.notNull(channel, "Channel is required");
        overrides.put(type, overrides.getOrDefault(type, ChannelSetting.UNSET).with(channel, enabled));
    }

    /**
     * Applies a full row of the settings table. A value equal to the type's default is stored as "no override",
     * so a later change of that default still reaches the user.
     *
     * @return whether the stored overrides changed
     */
    public boolean apply(NotificationType type, ChannelDefaults defaults, boolean push, boolean email) {
        Assert.notNull(type, "Notification type is required");
        Assert.notNull(defaults, "Defaults are required");
        ChannelSetting before = overrides.getOrDefault(type, ChannelSetting.UNSET);
        ChannelSetting after = new ChannelSetting(
                push == defaults.push() ? null : push,
                email == defaults.email() ? null : email);
        if (after.equals(before)) {
            return false;
        }
        if (after.equals(ChannelSetting.UNSET)) {
            overrides.remove(type);
        } else {
            overrides.put(type, after);
        }
        return true;
    }

    public Map<NotificationType, ChannelSetting> overrides() {
        return Collections.unmodifiableMap(overrides);
    }

    @Override
    public UserId getId() {
        return id;
    }
}
