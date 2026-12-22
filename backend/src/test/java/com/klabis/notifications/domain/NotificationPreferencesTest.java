package com.klabis.notifications.domain;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.common.users.UserId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("NotificationPreferences")
class NotificationPreferencesTest {

    private static final UserId USER = UserId.newId();
    private static final NotificationCategory FINANCE = NotificationCategory.FINANCE;
    private static final NotificationCategory TRAINING_GROUPS = NotificationCategory.TRAINING_GROUPS;

    @Nested
    @DisplayName("forUser()")
    class ForUser {

        @Test
        @DisplayName("creates preferences identified by the user, without overrides")
        void createsEmptyPreferences() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);

            assertThat(preferences.getId()).isEqualTo(USER);
            assertThat(preferences.overrides()).isEmpty();
        }

        @Test
        @DisplayName("requires a user")
        void requiresUser() {
            assertThatThrownBy(() -> NotificationPreferences.forUser(null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("isEnabled()")
    class IsEnabled {

        @Test
        @DisplayName("falls back to the category's defaults when nothing is overridden")
        void usesDefaults() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);

            assertThat(preferences.isEnabled(FINANCE, NotificationChannel.PUSH)).isTrue();
            assertThat(preferences.isEnabled(FINANCE, NotificationChannel.EMAIL)).isTrue();
            assertThat(preferences.isEnabled(TRAINING_GROUPS, NotificationChannel.PUSH)).isTrue();
            assertThat(preferences.isEnabled(TRAINING_GROUPS, NotificationChannel.EMAIL)).isFalse();
        }

        @Test
        @DisplayName("an override wins over the default in both directions, per channel")
        void overrideWinsOverDefault() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.apply(FINANCE, false, true);
            preferences.apply(TRAINING_GROUPS, true, true);

            assertThat(preferences.isEnabled(FINANCE, NotificationChannel.PUSH)).isFalse();
            assertThat(preferences.isEnabled(FINANCE, NotificationChannel.EMAIL)).isTrue();
            assertThat(preferences.isEnabled(TRAINING_GROUPS, NotificationChannel.EMAIL)).isTrue();
        }

        @Test
        @DisplayName("overrides of one category do not affect another one")
        void otherCategoryKeepsDefaults() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.apply(FINANCE, false, false);

            assertThat(preferences.isEnabled(NotificationCategory.GROUPS, NotificationChannel.PUSH)).isTrue();
            assertThat(preferences.isEnabled(NotificationCategory.GROUPS, NotificationChannel.EMAIL)).isTrue();
        }

        @Test
        @DisplayName("the feed is always enabled")
        void feedIsAlwaysEnabled() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.apply(FINANCE, false, false);

            assertThat(preferences.isEnabled(FINANCE, NotificationChannel.FEED)).isTrue();
        }
    }

    @Nested
    @DisplayName("overrides()")
    class Overrides {

        @Test
        @DisplayName("cannot be modified from outside")
        void overridesAreUnmodifiable() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);

            assertThatThrownBy(() -> preferences.overrides().put(FINANCE, new ChannelSetting(true, true)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("apply()")
    class Apply {

        @Test
        @DisplayName("stores an override only for the channel that differs from the default")
        void storesOnlyDifferingChannel() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);

            boolean changed = preferences.apply(FINANCE, true, false);

            assertThat(changed).isTrue();
            assertThat(preferences.overrides()).containsExactly(Map.entry(FINANCE, new ChannelSetting(null, false)));
        }

        @Test
        @DisplayName("a row equal to the defaults stores nothing and reports no change")
        void rowEqualToDefaultsIsNoOp() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);

            boolean changed = preferences.apply(TRAINING_GROUPS, true, false);

            assertThat(changed).isFalse();
            assertThat(preferences.overrides()).isEmpty();
        }

        @Test
        @DisplayName("toggling a channel back to its default clears that override and keeps the other")
        void togglingBackClearsOverride() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.apply(FINANCE, false, false);

            boolean changed = preferences.apply(FINANCE, true, false);

            assertThat(changed).isTrue();
            assertThat(preferences.overrides().get(FINANCE)).isEqualTo(new ChannelSetting(null, false));
        }

        @Test
        @DisplayName("dropping the last override removes the category entry")
        void bothChannelsClearedDropsEntry() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.apply(FINANCE, false, false);

            boolean changed = preferences.apply(FINANCE, true, true);

            assertThat(changed).isTrue();
            assertThat(preferences.overrides()).isEmpty();
        }

        @Test
        @DisplayName("repeating the same row is a no-op")
        void repeatingIsNoOp() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.apply(TRAINING_GROUPS, true, true);

            assertThat(preferences.apply(TRAINING_GROUPS, true, true)).isFalse();
            assertThat(preferences.overrides().get(TRAINING_GROUPS)).isEqualTo(new ChannelSetting(null, true));
        }

        @Test
        @DisplayName("leaves other categories untouched")
        void leavesOtherCategories() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.apply(TRAINING_GROUPS, false, false);

            preferences.apply(FINANCE, false, true);

            assertThat(preferences.overrides().get(TRAINING_GROUPS)).isEqualTo(new ChannelSetting(false, null));
        }

        @Test
        @DisplayName("requires a category")
        void requiresCategory() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);

            assertThatThrownBy(() -> preferences.apply(null, true, true))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("reconstruct()")
    class Reconstruct {

        @Test
        @DisplayName("restores overrides and audit metadata")
        void restores() {
            AuditMetadata audit = new AuditMetadata(Instant.now(), "creator", Instant.now(), "modifier", 3L);

            NotificationPreferences preferences = NotificationPreferences.reconstruct(
                    USER, Map.of(FINANCE, new ChannelSetting(false, null)), audit);

            assertThat(preferences.getId()).isEqualTo(USER);
            assertThat(preferences.isEnabled(FINANCE, NotificationChannel.PUSH)).isFalse();
            assertThat(preferences.isEnabled(FINANCE, NotificationChannel.EMAIL)).isTrue();
            assertThat(preferences.getAuditMetadata()).isEqualTo(audit);
        }

        @Test
        @DisplayName("later changes do not leak into the map it was built from")
        void copiesOverrides() {
            Map<NotificationCategory, ChannelSetting> source = new java.util.HashMap<>();
            NotificationPreferences preferences = NotificationPreferences.reconstruct(USER, source, null);

            preferences.apply(FINANCE, false, true);

            assertThat(source).isEmpty();
        }
    }
}
