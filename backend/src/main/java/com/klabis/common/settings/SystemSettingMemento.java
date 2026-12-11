package com.klabis.common.settings;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

@Table(schema = "common", value = "system_setting")
class SystemSettingMemento implements Persistable<String> {

    @Id
    @Column("setting_key")
    private String settingKey;

    @Column("setting_value")
    private String settingValue;

    @LastModifiedDate
    @Column("updated_at")
    private Instant updatedAt;

    @Transient
    private boolean isNew;

    protected SystemSettingMemento() {
    }

    static SystemSettingMemento of(String settingKey, String settingValue, boolean isNew) {
        SystemSettingMemento m = new SystemSettingMemento();
        m.settingKey = settingKey;
        m.settingValue = settingValue;
        m.isNew = isNew;
        return m;
    }

    String settingValue() {
        return settingValue;
    }

    @Override
    public String getId() {
        return settingKey;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }
}
