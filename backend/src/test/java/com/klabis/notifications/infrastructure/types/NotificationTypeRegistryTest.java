package com.klabis.notifications.infrastructure.types;

import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.domain.NotificationTypeHandler;
import com.klabis.notifications.domain.TestNotificationHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("NotificationTypeRegistry")
class NotificationTypeRegistryTest {

    private final TestNotificationHandler handler = new TestNotificationHandler();
    private final TestNotificationMapper mapper = new TestNotificationMapper();

    @Test
    @DisplayName("lists handlers sorted by display order regardless of registration order")
    void sortsByDisplayOrder() {
        NotificationTypeHandler<?> early = handlerWithOrder("early", 1);
        NotificationTypeHandler<?> late = handlerWithOrder("late", 500);
        NotificationTypeRegistry registry = new NotificationTypeRegistry(
                List.of(late, handler, early),
                List.of(mapperFor("early"), mapper, mapperFor("late")));

        assertThat(registry.all()).containsExactly(early, handler, late);
    }

    private static NotificationTypeHandler<?> handlerWithOrder(String key, int order) {
        NotificationTypeHandler<?> mocked = mock(NotificationTypeHandler.class);
        when(mocked.type()).thenReturn(new NotificationType(key));
        when(mocked.displayOrder()).thenReturn(order);
        return mocked;
    }

    private static NotificationTypeMapper<?, ?> mapperFor(String key) {
        NotificationTypeMapper<?, ?> mocked = mock(NotificationTypeMapper.class);
        when(mocked.type()).thenReturn(new NotificationType(key));
        return mocked;
    }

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
