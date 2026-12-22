package com.klabis.notifications.infrastructure.jdbc;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.ChannelSetting;
import com.klabis.notifications.domain.NotificationCategory;
import com.klabis.notifications.domain.NotificationPreferences;
import org.springframework.data.annotation.*;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Table(schema = "notifications", value = "notification_preferences")
class NotificationPreferencesMemento implements Persistable<UUID> {

    private static final ObjectMapper objectMapper = new JsonMapper();
    private static final TypeReference<Map<String, ChannelSettingJson>> OVERRIDES_TYPE = new TypeReference<>() {
    };

    record ChannelSettingJson(Boolean push, Boolean email) {
    }

    @Id
    @Column("user_id")
    private UUID userId;

    @Column("overrides")
    private String overrides;

    @CreatedDate
    @Column("created_at")
    private Instant createdAt;

    @CreatedBy
    @Column("created_by")
    private String createdBy;

    @LastModifiedDate
    @Column("modified_at")
    private Instant lastModifiedAt;

    @LastModifiedBy
    @Column("modified_by")
    private String lastModifiedBy;

    @Version
    @Column("version")
    private Long version;

    @Transient
    private boolean isNew = true;

    protected NotificationPreferencesMemento() {
    }

    static NotificationPreferencesMemento from(NotificationPreferences preferences) {
        NotificationPreferencesMemento memento = new NotificationPreferencesMemento();
        memento.userId = preferences.getId().uuid();

        Map<String, ChannelSettingJson> json = new LinkedHashMap<>();
        preferences.overrides().forEach((category, setting) ->
                json.put(category.key(), new ChannelSettingJson(setting.push(), setting.email())));
        memento.overrides = objectMapper.writeValueAsString(json);

        memento.createdAt = preferences.getCreatedAt();
        memento.createdBy = preferences.getCreatedBy();
        memento.lastModifiedAt = preferences.getLastModifiedAt();
        memento.lastModifiedBy = preferences.getLastModifiedBy();
        memento.version = preferences.getVersion();

        memento.isNew = (preferences.getAuditMetadata() == null);
        return memento;
    }

    NotificationPreferences toNotificationPreferences() {
        Map<NotificationCategory, ChannelSetting> restored = new LinkedHashMap<>();
        objectMapper.readValue(overrides, OVERRIDES_TYPE).forEach((key, setting) ->
                NotificationCategory.findByKey(key).ifPresent(category ->
                        restored.put(category, new ChannelSetting(setting.push(), setting.email()))));
        return NotificationPreferences.reconstruct(new UserId(userId), restored,
                new AuditMetadata(createdAt, createdBy, lastModifiedAt, lastModifiedBy, version));
    }

    @Override
    public UUID getId() {
        return userId;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }
}
