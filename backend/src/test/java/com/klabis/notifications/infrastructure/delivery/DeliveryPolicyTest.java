package com.klabis.notifications.infrastructure.delivery;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.ChannelDefaults;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.infrastructure.types.NotificationTypeRegistry;
import com.klabis.notifications.domain.TestNotificationHandler;
import com.klabis.notifications.infrastructure.types.TestNotificationMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
@DisplayName("DeliveryPolicy routing of the addressee's notifications")
class DeliveryPolicyTest {

    private static final UserId ADDRESSEE = new UserId(UUID.randomUUID());
    private static final UserId GUARDIAN = new UserId(UUID.randomUUID());
    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    @Mock
    private NotificationPreferencesRepository preferencesRepository;
    @Mock
    private Members members;

    private DeliveryPolicy policy;

    @BeforeEach
    void setUp() {
        lenient().when(preferencesRepository.findByUser(org.mockito.ArgumentMatchers.any())).thenReturn(Optional.empty());
        policy = new DeliveryPolicy(new NotificationTypeRegistry(List.of(new TestNotificationHandler()), List.of(new TestNotificationMapper())),
                preferencesRepository, members);
    }

    private void addresseeIsMinor(boolean minor) {
        lenient().when(members.isMinor(MemberId.fromUserId(ADDRESSEE))).thenReturn(minor);
    }

    private void switchOff(UserId owner, NotificationChannel... channels) {
        NotificationPreferences preferences = NotificationPreferences.forUser(owner);
        List<NotificationChannel> off = List.of(channels);
        preferences.apply(TestNotification.TYPE, new ChannelDefaults(true, true),
                !off.contains(NotificationChannel.PUSH), !off.contains(NotificationChannel.EMAIL));
        lenient().when(preferencesRepository.findByUser(owner)).thenReturn(Optional.of(preferences));
    }

    private TestNotification own() {
        return TestNotification.forSelf(ADDRESSEE, NOW);
    }

    private TestNotification guardianCopy() {
        return (TestNotification) own().copyFor(GUARDIAN);
    }

    @Test
    @DisplayName("adult addressee: push and e-mail follow their own settings")
    void adultFollowsOwnSettings() {
        addresseeIsMinor(false);
        assertThat(policy.isDeliveredBy(own(), NotificationChannel.PUSH)).isTrue();
        assertThat(policy.isDeliveredBy(own(), NotificationChannel.EMAIL)).isTrue();

        switchOff(ADDRESSEE, NotificationChannel.PUSH, NotificationChannel.EMAIL);
        assertThat(policy.isDeliveredBy(own(), NotificationChannel.PUSH)).isFalse();
        assertThat(policy.isDeliveredBy(own(), NotificationChannel.EMAIL)).isFalse();
    }

    @Test
    @DisplayName("minor addressee: never push, even with push on")
    void minorNeverPush() {
        addresseeIsMinor(true);

        assertThat(policy.isDeliveredBy(own(), NotificationChannel.PUSH)).isFalse();
    }

    @Test
    @DisplayName("minor addressee: e-mail follows the minor's settings")
    void minorEmailFollowsSettings() {
        addresseeIsMinor(true);
        assertThat(policy.isDeliveredBy(own(), NotificationChannel.EMAIL)).isTrue();

        switchOff(ADDRESSEE, NotificationChannel.EMAIL);
        assertThat(policy.isDeliveredBy(own(), NotificationChannel.EMAIL)).isFalse();
    }

    @Test
    @DisplayName("guardian copy: push and e-mail follow the minor's settings")
    void guardianCopyFollowsMinorsSettings() {
        addresseeIsMinor(true);
        assertThat(policy.isDeliveredBy(guardianCopy(), NotificationChannel.PUSH)).isTrue();
        assertThat(policy.isDeliveredBy(guardianCopy(), NotificationChannel.EMAIL)).isTrue();

        switchOff(ADDRESSEE, NotificationChannel.PUSH, NotificationChannel.EMAIL);
        assertThat(policy.isDeliveredBy(guardianCopy(), NotificationChannel.PUSH)).isFalse();
        assertThat(policy.isDeliveredBy(guardianCopy(), NotificationChannel.EMAIL)).isFalse();
    }

    @Test
    @DisplayName("guardian copy: the guardian's own switched-off settings are ignored")
    void guardianOwnSettingsIgnored() {
        addresseeIsMinor(true);
        switchOff(GUARDIAN, NotificationChannel.PUSH, NotificationChannel.EMAIL);

        assertThat(policy.isDeliveredBy(guardianCopy(), NotificationChannel.PUSH)).isTrue();
        assertThat(policy.isDeliveredBy(guardianCopy(), NotificationChannel.EMAIL)).isTrue();
    }
}
