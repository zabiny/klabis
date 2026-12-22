package com.klabis.notifications.infrastructure.jdbc;

import com.klabis.CleanupTestData;
import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.ChannelSetting;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import com.klabis.notifications.domain.NotificationCategory;
import org.jmolecules.ddd.annotation.Repository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("NotificationPreferences persistence")
@DataJdbcTest(includeFilters = @ComponentScan.Filter(
        type = FilterType.ANNOTATION,
        value = {Repository.class}))
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@CleanupTestData
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = {
        "INSERT INTO common.users (id, user_name, password_hash, account_status, created_at, modified_at, version) VALUES ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'ZBM0001', 'hash', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)",
        "INSERT INTO common.users (id, user_name, password_hash, account_status, created_at, modified_at, version) VALUES ('bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb', 'ZBM0002', 'hash', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)"
})
class NotificationPreferencesRepositoryTest {

    private static final UserId USER_A = new UserId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
    private static final UserId USER_B = new UserId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));
    private static final NotificationCategory CATEGORY = NotificationCategory.FINANCE;

    @Autowired
    private NotificationPreferencesRepository repository;

    @Test
    @DisplayName("answers empty for a user without stored preferences")
    void findsNothingForUnknownUser() {
        assertThat(repository.findByUser(USER_A)).isEmpty();
    }

    @Test
    @DisplayName("round-trips overrides, keeping unset channels unset, with audit metadata")
    void roundTrip() {
        NotificationPreferences preferences = NotificationPreferences.forUser(USER_A);
        preferences.apply(CATEGORY, true, false);

        NotificationPreferences saved = repository.save(preferences);
        NotificationPreferences loaded = repository.findByUser(USER_A).orElseThrow();

        assertThat(saved.getAuditMetadata()).isNotNull();
        assertThat(loaded.getId()).isEqualTo(USER_A);
        assertThat(loaded.overrides()).containsExactly(
                java.util.Map.entry(CATEGORY, new ChannelSetting(null, false)));
        assertThat(loaded.isEnabled(CATEGORY, NotificationChannel.PUSH)).isTrue();
        assertThat(loaded.isEnabled(CATEGORY, NotificationChannel.EMAIL)).isFalse();
    }

    @Test
    @DisplayName("updates stored preferences of an existing user and keeps other users' untouched")
    void update() {
        NotificationPreferences other = NotificationPreferences.forUser(USER_B);
        other.apply(CATEGORY, false, true);
        repository.save(other);
        repository.save(NotificationPreferences.forUser(USER_A));

        NotificationPreferences loaded = repository.findByUser(USER_A).orElseThrow();
        loaded.apply(CATEGORY, false, true);
        repository.save(loaded);

        assertThat(repository.findByUser(USER_A).orElseThrow().overrides().get(CATEGORY))
                .isEqualTo(new ChannelSetting(false, null));
        assertThat(repository.findByUser(USER_B).orElseThrow().overrides().get(CATEGORY))
                .isEqualTo(new ChannelSetting(false, null));
    }

    @Test
    @DisplayName("skips stored keys that are not a category")
    @Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = {
            "INSERT INTO common.users (id, user_name, password_hash, account_status, created_at, modified_at, version) VALUES ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'ZBM0001', 'hash', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)",
            "INSERT INTO notifications.notification_preferences (user_id, overrides, created_at, created_by, modified_at, modified_by, version) VALUES ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', '{\"negative-balance\":{\"push\":false},\"FINANCE\":{\"email\":false}}', CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, 'test', 0)"
    })
    void skipsUnknownKeys() {
        assertThat(repository.findByUser(USER_A).orElseThrow().overrides()).containsExactly(
                java.util.Map.entry(CATEGORY, new ChannelSetting(null, false)));
    }
}
