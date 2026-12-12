package com.klabis.notifications.application;

import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.infrastructure.types.TestNotificationMapper;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.domain.TestNotificationHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("NotificationTypeRegistry")
class NotificationTypeRegistryTest {

    private final NotificationTypes types = new NotificationTypes(List.of(new TestNotificationHandler()));
    private final TestNotificationMapper mapper = new TestNotificationMapper();

    @Test
    @DisplayName("fails on a duplicate mapper type key")
    void duplicateMapperKey() {
        assertThatThrownBy(() -> new NotificationTypeRegistry(types, List.of(mapper, new TestNotificationMapper())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("mapper")
                .hasMessageContaining("test-notification");
    }

    @Test
    @DisplayName("fails when a handler has no mapper")
    void handlerWithoutMapper() {
        assertThatThrownBy(() -> new NotificationTypeRegistry(types, List.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no mapper");
    }

    @Test
    @DisplayName("fails when a mapper has no handler")
    void mapperWithoutHandler() {
        assertThatThrownBy(() -> new NotificationTypeRegistry(new NotificationTypes(List.of()), List.of(mapper)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no handler");
    }

    @Test
    @DisplayName("finds the mapper of a registered type")
    void findsMapper() {
        NotificationTypeRegistry registry = new NotificationTypeRegistry(types, List.of(mapper));

        assertThat(registry.mapperFor(TestNotification.TYPE)).isSameAs(mapper);
    }

    @Test
    @DisplayName("has no mapper for an unknown type")
    void unknownType() {
        NotificationTypeRegistry registry = new NotificationTypeRegistry(types, List.of(mapper));
        NotificationType unknown = new NotificationType("unknown");

        assertThat(registry.findMapper(unknown)).isEmpty();
        assertThatThrownBy(() -> registry.mapperFor(unknown)).isInstanceOf(IllegalArgumentException.class);
    }
}
