package com.klabis.notifications.infrastructure.types;

import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.TestNotification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("NotificationTypeRegistry")
class NotificationTypeRegistryTest {

    @Test
    @DisplayName("fails on a duplicate type key")
    void duplicateKey() {
        assertThatThrownBy(() -> new NotificationTypeRegistry(
                List.of(new TestNotificationHandler(), new TestNotificationHandler())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("test-notification");
    }

    @Test
    @DisplayName("finds the handler of a registered type")
    void findsHandler() {
        TestNotificationHandler handler = new TestNotificationHandler();
        NotificationTypeRegistry registry = new NotificationTypeRegistry(List.of(handler));

        assertThat(registry.handlerFor(TestNotification.TYPE)).isSameAs(handler);
        assertThat(registry.all()).containsExactly(handler);
    }

    @Test
    @DisplayName("has no handler for an unknown type")
    void unknownType() {
        NotificationTypeRegistry registry = new NotificationTypeRegistry(List.of(new TestNotificationHandler()));

        assertThat(registry.findHandler(new NotificationType("unknown"))).isEmpty();
        assertThatThrownBy(() -> registry.handlerFor(new NotificationType("unknown")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
