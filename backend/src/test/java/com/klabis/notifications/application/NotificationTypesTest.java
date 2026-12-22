package com.klabis.notifications.application;

import com.klabis.notifications.domain.NotificationCategory;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.NotificationTypeHandler;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.domain.TestNotificationHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("NotificationTypes")
class NotificationTypesTest {

    private final TestNotificationHandler handler = new TestNotificationHandler();

    @Test
    @DisplayName("lists handlers sorted by display order regardless of registration order")
    void sortsByDisplayOrder() {
        NotificationTypeHandler<?> early = handlerWithOrder("early", 1);
        NotificationTypeHandler<?> late = handlerWithOrder("late", 500);

        assertThat(new NotificationTypes(List.of(late, handler, early)).all()).containsExactly(early, handler, late);
    }

    @Test
    @DisplayName("finds the handler of a registered type and none for an unknown type")
    void finds() {
        NotificationTypes types = new NotificationTypes(List.of(handler));

        assertThat(types.find(TestNotification.TYPE)).containsSame(handler);
        assertThat(types.find(new NotificationType("unknown"))).isEmpty();
    }

    @Test
    @DisplayName("fails on a duplicate handler type key")
    void duplicateHandlerKey() {
        assertThatThrownBy(() -> new NotificationTypes(List.of(handler, new TestNotificationHandler())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("handler")
                .hasMessageContaining("test-notification");
    }

    @Test
    @DisplayName("lists the types of a category, none for a category without types")
    void typesOfCategory() {
        NotificationTypes types = new NotificationTypes(
                List.of(handler, handlerWithOrder("first", 1), handlerWithOrder("second", 2)));

        assertThat(types.typesOf(NotificationCategory.GROUPS))
                .containsExactlyInAnyOrder(new NotificationType("first"), new NotificationType("second"));
        assertThat(types.typesOf(NotificationCategory.FINANCE)).containsExactly(TestNotification.TYPE);
        assertThat(types.typesOf(NotificationCategory.REGISTRATIONS)).isEmpty();
    }

    @Test
    @DisplayName("fails on a handler without a category")
    void handlerWithoutCategory() {
        NotificationTypeHandler<?> uncategorized = mock(NotificationTypeHandler.class);
        when(uncategorized.type()).thenReturn(new NotificationType("uncategorized"));

        assertThatThrownBy(() -> new NotificationTypes(List.of(uncategorized)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("uncategorized");
    }

    private static NotificationTypeHandler<?> handlerWithOrder(String key, int order) {
        NotificationTypeHandler<?> mocked = mock(NotificationTypeHandler.class);
        when(mocked.type()).thenReturn(new NotificationType(key));
        when(mocked.displayOrder()).thenReturn(order);
        when(mocked.category()).thenReturn(NotificationCategory.GROUPS);
        return mocked;
    }
}
