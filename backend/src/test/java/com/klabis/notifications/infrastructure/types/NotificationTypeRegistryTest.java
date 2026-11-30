package com.klabis.notifications.infrastructure.types;

import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.domain.TestNotificationHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("NotificationTypeRegistry")
class NotificationTypeRegistryTest {

    private final TestNotificationHandler handler = new TestNotificationHandler();
    private final TestNotificationMapper mapper = new TestNotificationMapper();

    @Test
    @DisplayName("fails on a duplicate handler type key")
    void duplicateHandlerKey() {
        assertThatThrownBy(() -> new NotificationTypeRegistry(List.of(handler, new TestNotificationHandler()),
                List.of(mapper)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("handler")
                .hasMessageContaining("test-notification");
    }

    @Test
    @DisplayName("fails on a duplicate mapper type key")
    void duplicateMapperKey() {
        assertThatThrownBy(() -> new NotificationTypeRegistry(List.of(handler),
                List.of(mapper, new TestNotificationMapper())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("mapper")
                .hasMessageContaining("test-notification");
    }

    @Test
    @DisplayName("fails when a handler has no mapper")
    void handlerWithoutMapper() {
        assertThatThrownBy(() -> new NotificationTypeRegistry(List.of(handler), List.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no mapper");
    }

    @Test
    @DisplayName("fails when a mapper has no handler")
    void mapperWithoutHandler() {
        assertThatThrownBy(() -> new NotificationTypeRegistry(List.of(), List.of(mapper)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no handler");
    }

    @Test
    @DisplayName("finds the handler and mapper of a registered type")
    void findsHandlerAndMapper() {
        NotificationTypeRegistry registry = new NotificationTypeRegistry(List.of(handler), List.of(mapper));

        assertThat(registry.handlerFor(TestNotification.TYPE)).isSameAs(handler);
        assertThat(registry.mapperFor(TestNotification.TYPE)).isSameAs(mapper);
        assertThat(registry.all()).containsExactly(handler);
    }

    @Test
    @DisplayName("has no handler or mapper for an unknown type")
    void unknownType() {
        NotificationTypeRegistry registry = new NotificationTypeRegistry(List.of(handler), List.of(mapper));
        NotificationType unknown = new NotificationType("unknown");

        assertThat(registry.findHandler(unknown)).isEmpty();
        assertThat(registry.findMapper(unknown)).isEmpty();
        assertThatThrownBy(() -> registry.handlerFor(unknown)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> registry.mapperFor(unknown)).isInstanceOf(IllegalArgumentException.class);
    }
}
