package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Notification")
class NotificationTest {

    private static final Instant OCCURRED = Instant.parse("2026-03-01T10:00:00Z");
    private static final UserId MINOR = new UserId(UUID.randomUUID());
    private static final UserId GUARDIAN = new UserId(UUID.randomUUID());

    @Test
    @DisplayName("is unread after creation and registers NotificationCreated with its id")
    void createdUnread() {
        TestNotification notification = TestNotification.forSelf(MINOR, OCCURRED);

        assertThat(notification.isRead()).isFalse();
        assertThat(notification.getDomainEvents()).singleElement().isInstanceOfSatisfying(NotificationCreated.class,
                event -> {
                    assertThat(event.notificationId()).isEqualTo(notification.getId());
                    assertThat(event.occurredAt()).isEqualTo(OCCURRED);
                    assertThat(event.eventId()).isNotNull();
                });
    }

    @Test
    @DisplayName("markRead sets the read time")
    void markRead() {
        TestNotification notification = TestNotification.forSelf(MINOR, OCCURRED);
        Instant readAt = OCCURRED.plusSeconds(60);

        notification.markRead(readAt);

        assertThat(notification.isRead()).isTrue();
        assertThat(notification.getReadAt()).isEqualTo(readAt);
    }

    @Test
    @DisplayName("markRead is idempotent and keeps the first read time")
    void markReadIdempotent() {
        TestNotification notification = TestNotification.forSelf(MINOR, OCCURRED);
        notification.markRead(OCCURRED.plusSeconds(60));

        notification.markRead(OCCURRED.plusSeconds(600));

        assertThat(notification.getReadAt()).isEqualTo(OCCURRED.plusSeconds(60));
    }

    @Test
    @DisplayName("is not for a guardian when the recipient is the addressee")
    void notForGuardian() {
        assertThat(TestNotification.forSelf(MINOR, OCCURRED).isForGuardian()).isFalse();
    }

    @Test
    @DisplayName("is for a guardian when the recipient differs from the addressee")
    void forGuardian() {
        TestNotification copy = new TestNotification(GUARDIAN, OCCURRED, MINOR, "label");

        assertThat(copy.isForGuardian()).isTrue();
        assertThat(copy.addressee()).isEqualTo(MINOR);
    }

    @Test
    @DisplayName("copyFor changes only the recipient and creates a fresh unread notification")
    void copyFor() {
        TestNotification original = TestNotification.forSelf(MINOR, OCCURRED);
        original.markRead(OCCURRED.plusSeconds(5));

        TestNotification copy = (TestNotification) original.copyFor(GUARDIAN);

        assertThat(copy.getId()).isNotEqualTo(original.getId());
        assertThat(copy.getRecipient()).isEqualTo(GUARDIAN);
        assertThat(copy.addressee()).isEqualTo(MINOR);
        assertThat(copy.getType()).isEqualTo(original.getType());
        assertThat(copy.getOccurredAt()).isEqualTo(OCCURRED);
        assertThat(copy.getLabel()).isEqualTo("label");
        assertThat(copy.isRead()).isFalse();
        assertThat(copy.isForGuardian()).isTrue();
    }

    @Test
    @DisplayName("a type with the default addressee keeps the original recipient as addressee in guardian copies")
    void defaultAddresseeSurvivesCopy() {
        DefaultAddresseeNotification original = new DefaultAddresseeNotification(MINOR, OCCURRED);

        DefaultAddresseeNotification copy = (DefaultAddresseeNotification) original.copyFor(GUARDIAN);

        assertThat(original.addressee()).isEqualTo(MINOR);
        assertThat(original.isForGuardian()).isFalse();
        assertThat(copy.getRecipient()).isEqualTo(GUARDIAN);
        assertThat(copy.addressee()).isEqualTo(MINOR);
        assertThat(copy.isForGuardian()).isTrue();
    }
}
