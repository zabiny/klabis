package com.klabis.common.settings;

import com.klabis.CleanupTestData;
import com.klabis.common.FixedApplicationClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import java.sql.Timestamp;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("System settings")
@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(JdbcSystemSettingsAdapter.class)
@CleanupTestData
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = "DELETE FROM common.system_setting")
@ExtendWith(OutputCaptureExtension.class)
class SystemSettingsTest {

    private static final SettingKey<String> PLAIN = SettingKey.string("test.plain", false);
    private static final SettingKey<Integer> NUMBER = SettingKey.integer("test.number", false);
    private static final SettingKey<String> SECRET = SettingKey.string("test.secret", true);

    @Autowired
    private SystemSettings settings;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("finds nothing for a key that was never put")
    void shouldFindNothingForMissingKey() {
        assertThat(settings.find(PLAIN)).isEmpty();
    }

    @Test
    @DisplayName("returns a put value")
    void shouldReturnPutValue() {
        settings.put(PLAIN, "hello");

        assertThat(settings.find(PLAIN)).contains("hello");
    }

    @Test
    @DisplayName("round-trips an integer value")
    void shouldRoundTripInteger() {
        settings.put(NUMBER, 42);

        assertThat(settings.find(NUMBER)).contains(42);
    }

    @Test
    @DisplayName("overwrites the previous value")
    void shouldOverwrite() {
        settings.put(PLAIN, "first");
        settings.put(PLAIN, "second");

        assertThat(settings.find(PLAIN)).contains("second");
    }

    @Test
    @DisplayName("removes a value")
    void shouldRemove() {
        settings.put(PLAIN, "hello");

        settings.remove(PLAIN);

        assertThat(settings.find(PLAIN)).isEmpty();
    }

    @Test
    @DisplayName("removing a missing key does nothing")
    void shouldIgnoreRemovalOfMissingKey() {
        settings.remove(PLAIN);

        assertThat(settings.find(PLAIN)).isEmpty();
    }

    @Test
    @DisplayName("keeps keys independent")
    void shouldKeepKeysIndependent() {
        settings.put(PLAIN, "a");
        settings.put(SECRET, "b");

        settings.remove(PLAIN);

        assertThat(settings.find(SECRET)).contains("b");
    }

    @Test
    @DisplayName("stores a plain key readable and an encrypted key not readable")
    void shouldStoreEncryptedKeyUnreadable() {
        settings.put(PLAIN, "visible-value");
        settings.put(SECRET, "secret-value");

        assertThat(storedValue(PLAIN)).isEqualTo("visible-value");
        assertThat(storedValue(SECRET)).doesNotContain("secret-value");
        assertThat(settings.find(SECRET)).contains("secret-value");
    }

    @Test
    @DisplayName("reads an undecryptable value as missing and logs a warning")
    void shouldReadUndecryptableValueAsMissing(CapturedOutput output) {
        jdbcTemplate.update("INSERT INTO common.system_setting (setting_key, setting_value) VALUES (?, ?)",
                SECRET.name(), "not-a-valid-ciphertext");

        assertThat(settings.find(SECRET)).isEmpty();
        assertThat(output.getAll()).contains("WARN").contains(SECRET.name());
    }

    @Test
    @DisplayName("fails naming the key when a stored integer is malformed")
    void shouldFailOnMalformedInteger() {
        jdbcTemplate.update("INSERT INTO common.system_setting (setting_key, setting_value) VALUES (?, ?)",
                NUMBER.name(), "abc");

        assertThatThrownBy(() -> settings.find(NUMBER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(NUMBER.name())
                .hasMessageContaining("abc")
                .hasCauseInstanceOf(NumberFormatException.class);
    }

    @Test
    @DisplayName("stamps a new value with the application time")
    @FixedApplicationClock("2031-01-02T03:04:05Z")
    void shouldStampWritesWithApplicationTime() {
        settings.put(PLAIN, "first");
        assertThat(storedUpdatedAt(PLAIN)).isEqualTo(Instant.parse("2031-01-02T03:04:05Z"));
    }

    @Test
    @DisplayName("moves the stamp forward on overwrite")
    @FixedApplicationClock("2031-05-06T07:08:09Z")
    void shouldRestampOnOverwrite() {
        jdbcTemplate.update("INSERT INTO common.system_setting (setting_key, setting_value, updated_at) VALUES (?, ?, ?)",
                PLAIN.name(), "first", Timestamp.from(Instant.parse("2020-01-01T00:00:00Z")));

        settings.put(PLAIN, "second");

        assertThat(storedUpdatedAt(PLAIN)).isEqualTo(Instant.parse("2031-05-06T07:08:09Z"));
    }

    private Instant storedUpdatedAt(SettingKey<?> key) {
        return jdbcTemplate.queryForObject(
                "SELECT updated_at FROM common.system_setting WHERE setting_key = ?", Timestamp.class, key.name())
                .toInstant();
    }

    private String storedValue(SettingKey<?> key) {
        return jdbcTemplate.queryForObject(
                "SELECT setting_value FROM common.system_setting WHERE setting_key = ?", String.class, key.name());
    }
}
