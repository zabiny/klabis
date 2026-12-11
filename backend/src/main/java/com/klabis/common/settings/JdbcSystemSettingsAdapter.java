package com.klabis.common.settings;

import com.klabis.common.encryption.EncryptionService;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

import java.time.Clock;
import java.util.Optional;

@SecondaryAdapter
@Component
class JdbcSystemSettingsAdapter implements SystemSettings {

    private static final Logger LOG = LoggerFactory.getLogger(JdbcSystemSettingsAdapter.class);

    private final SystemSettingJdbcRepository repository;
    private final EncryptionService encryptionService;
    private final Clock clock;

    JdbcSystemSettingsAdapter(SystemSettingJdbcRepository repository, EncryptionService encryptionService,
                              Clock clock) {
        this.repository = repository;
        this.encryptionService = encryptionService;
        this.clock = clock;
    }

    @Override
    public <T> Optional<T> find(SettingKey<T> key) {
        return repository.findById(key.name())
                .map(SystemSettingMemento::settingValue)
                .flatMap(stored -> readable(key, stored))
                .map(key.fromText());
    }

    @Override
    public <T> void put(SettingKey<T> key, T value) {
        Assert.notNull(value, "Setting value must not be null");
        String text = key.toText().apply(value);
        String stored = key.encrypted() ? encryptionService.encrypt(text) : text;
        boolean isNew = !repository.existsById(key.name());
        repository.save(SystemSettingMemento.of(key.name(), stored, clock.instant(), isNew));
    }

    @Override
    public void remove(SettingKey<?> key) {
        repository.deleteById(key.name());
    }

    private Optional<String> readable(SettingKey<?> key, String stored) {
        if (!key.encrypted()) {
            return Optional.of(stored);
        }
        try {
            return Optional.of(encryptionService.decrypt(stored));
        } catch (RuntimeException e) {
            LOG.warn("Stored value of system setting '{}' cannot be decrypted; treating it as not set", key.name());
            return Optional.empty();
        }
    }
}
