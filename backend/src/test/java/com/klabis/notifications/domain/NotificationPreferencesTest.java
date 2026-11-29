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
    private static final NotificationType NEGATIVE_BALANCE = new NotificationType("negative-balance");
    private static final NotificationType LATER_TYPE = new NotificationType("later-type");
    private static final ChannelDefaults PUSH_AND_EMAIL_ON = new ChannelDefaults(true, true);
    private static final ChannelDefaults ALL_OFF = new ChannelDefaults(false, false);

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
        @DisplayName("falls back to the type's defaults when nothing is overridden")
        void usesDefaults() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);

            assertThat(preferences.isEnabled(NEGATIVE_BALANCE, NotificationChannel.PUSH, PUSH_AND_EMAIL_ON)).isTrue();
            assertThat(preferences.isEnabled(NEGATIVE_BALANCE, NotificationChannel.EMAIL, PUSH_AND_EMAIL_ON)).isTrue();
            assertThat(preferences.isEnabled(NEGATIVE_BALANCE, NotificationChannel.PUSH, ALL_OFF)).isFalse();
            assertThat(preferences.isEnabled(NEGATIVE_BALANCE, NotificationChannel.EMAIL, ALL_OFF)).isFalse();
        }

        @Test
        @DisplayName("an override wins over the default in both directions")
        void overrideWinsOverDefault() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.change(NEGATIVE_BALANCE, NotificationChannel.PUSH, false);
            preferences.change(NEGATIVE_BALANCE, NotificationChannel.EMAIL, true);

            assertThat(preferences.isEnabled(NEGATIVE_BALANCE, NotificationChannel.PUSH, PUSH_AND_EMAIL_ON)).isFalse();
            assertThat(preferences.isEnabled(NEGATIVE_BALANCE, NotificationChannel.EMAIL, ALL_OFF)).isTrue();
        }

        @Test
        @DisplayName("overriding one channel leaves the other on its default")
        void overrideIsPerChannel() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.change(NEGATIVE_BALANCE, NotificationChannel.PUSH, false);

            assertThat(preferences.isEnabled(NEGATIVE_BALANCE, NotificationChannel.EMAIL, PUSH_AND_EMAIL_ON)).isTrue();
            assertThat(preferences.isEnabled(NEGATIVE_BALANCE, NotificationChannel.EMAIL, ALL_OFF)).isFalse();
        }

        @Test
        @DisplayName("overrides of one type do not affect another type added later")
        void typeAddedLaterStartsWithItsDefaults() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.change(NEGATIVE_BALANCE, NotificationChannel.PUSH, false);

            assertThat(preferences.isEnabled(LATER_TYPE, NotificationChannel.PUSH, PUSH_AND_EMAIL_ON)).isTrue();
            assertThat(preferences.isEnabled(LATER_TYPE, NotificationChannel.EMAIL, ALL_OFF)).isFalse();
        }

        @Test
        @DisplayName("the feed is always enabled")
        void feedIsAlwaysEnabled() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);

            assertThat(preferences.isEnabled(NEGATIVE_BALANCE, NotificationChannel.FEED, ALL_OFF)).isTrue();
        }
    }

    @Nested
    @DisplayName("change()")
    class Change {

        @Test
        @DisplayName("stores the override of the channel only")
        void storesOverride() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);

            preferences.change(NEGATIVE_BALANCE, NotificationChannel.EMAIL, false);

            assertThat(preferences.overrides()).containsExactly(
                    Map.entry(NEGATIVE_BALANCE, new ChannelSetting(null, false)));
        }

        @Test
        @DisplayName("replaces an earlier override of the same channel and keeps the other channel's")
        void replacesOverride() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.change(NEGATIVE_BALANCE, NotificationChannel.PUSH, false);
            preferences.change(NEGATIVE_BALANCE, NotificationChannel.EMAIL, false);

            preferences.change(NEGATIVE_BALANCE, NotificationChannel.PUSH, true);

            assertThat(preferences.overrides().get(NEGATIVE_BALANCE)).isEqualTo(new ChannelSetting(true, false));
        }

        @Test
        @DisplayName("the feed cannot be switched off")
        void rejectsFeed() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);

            assertThatThrownBy(() -> preferences.change(NEGATIVE_BALANCE, NotificationChannel.FEED, false))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("requires type and channel")
        void requiresArguments() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);

            assertThatThrownBy(() -> preferences.change(null, NotificationChannel.PUSH, true))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> preferences.change(NEGATIVE_BALANCE, null, true))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("overrides cannot be modified from outside")
        void overridesAreUnmodifiable() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);

            assertThatThrownBy(() -> preferences.overrides().put(NEGATIVE_BALANCE, new ChannelSetting(true, true)))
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

            boolean changed = preferences.apply(NEGATIVE_BALANCE, PUSH_AND_EMAIL_ON, true, false);

            assertThat(changed).isTrue();
            assertThat(preferences.overrides()).containsExactly(
                    Map.entry(NEGATIVE_BALANCE, new ChannelSetting(null, false)));
        }

        @Test
        @DisplayName("a row equal to the defaults stores nothing and reports no change")
        void rowEqualToDefaultsIsNoOp() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);

            boolean changed = preferences.apply(NEGATIVE_BALANCE, PUSH_AND_EMAIL_ON, true, true);

            assertThat(changed).isFalse();
            assertThat(preferences.overrides()).isEmpty();
        }

        @Test
        @DisplayName("toggling a channel back to its default clears that override and keeps the other")
        void togglingBackClearsOverride() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.apply(NEGATIVE_BALANCE, PUSH_AND_EMAIL_ON, false, false);

            boolean changed = preferences.apply(NEGATIVE_BALANCE, PUSH_AND_EMAIL_ON, true, false);

            assertThat(changed).isTrue();
            assertThat(preferences.overrides().get(NEGATIVE_BALANCE)).isEqualTo(new ChannelSetting(null, false));
        }

        @Test
        @DisplayName("dropping the last override removes the type entry")
        void bothChannelsClearedDropsEntry() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.apply(NEGATIVE_BALANCE, PUSH_AND_EMAIL_ON, false, false);

            boolean changed = preferences.apply(NEGATIVE_BALANCE, PUSH_AND_EMAIL_ON, true, true);

            assertThat(changed).isTrue();
            assertThat(preferences.overrides()).isEmpty();
        }

        @Test
        @DisplayName("repeating the same row is a no-op")
        void repeatingIsNoOp() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.apply(NEGATIVE_BALANCE, ALL_OFF, true, false);

            assertThat(preferences.apply(NEGATIVE_BALANCE, ALL_OFF, true, false)).isFalse();
            assertThat(preferences.overrides().get(NEGATIVE_BALANCE)).isEqualTo(new ChannelSetting(true, null));
        }

        @Test
        @DisplayName("leaves other types untouched")
        void leavesOtherTypes() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.change(LATER_TYPE, NotificationChannel.PUSH, false);

            preferences.apply(NEGATIVE_BALANCE, PUSH_AND_EMAIL_ON, false, true);

            assertThat(preferences.overrides().get(LATER_TYPE)).isEqualTo(new ChannelSetting(false, null));
        }

        @Test
        @DisplayName("requires type and defaults")
        void requiresArguments() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);

            assertThatThrownBy(() -> preferences.apply(null, PUSH_AND_EMAIL_ON, true, true))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> preferences.apply(NEGATIVE_BALANCE, null, true, true))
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
                    USER, Map.of(NEGATIVE_BALANCE, new ChannelSetting(false, null)), audit);

            assertThat(preferences.getId()).isEqualTo(USER);
            assertThat(preferences.isEnabled(NEGATIVE_BALANCE, NotificationChannel.PUSH, PUSH_AND_EMAIL_ON)).isFalse();
            assertThat(preferences.isEnabled(NEGATIVE_BALANCE, NotificationChannel.EMAIL, PUSH_AND_EMAIL_ON)).isTrue();
            assertThat(preferences.getAuditMetadata()).isEqualTo(audit);
        }

        @Test
        @DisplayName("later changes do not leak into the map it was built from")
        void copiesOverrides() {
            Map<NotificationType, ChannelSetting> source = new java.util.HashMap<>();
            NotificationPreferences preferences = NotificationPreferences.reconstruct(USER, source, null);

            preferences.change(NEGATIVE_BALANCE, NotificationChannel.PUSH, true);

            assertThat(source).isEmpty();
        }
    }
}
