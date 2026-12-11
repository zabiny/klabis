package com.klabis.common.settings;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Optional;

@SecondaryPort
public interface SystemSettings {

    <T> Optional<T> find(SettingKey<T> key);

    <T> void put(SettingKey<T> key, T value);

    void remove(SettingKey<?> key);
}
