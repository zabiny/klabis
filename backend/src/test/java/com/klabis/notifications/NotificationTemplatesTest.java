package com.klabis.notifications;

import com.klabis.KlabisModuleTest;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.infrastructure.types.NotificationTypeHandler;
import com.klabis.notifications.infrastructure.types.NotificationTypeRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

@KlabisModuleTest(extraIncludes = {"members", "sync"})
@DisplayName("Notification templates of registered types")
class NotificationTemplatesTest {

    @Autowired
    private NotificationTypeRegistry registry;

    @Test
    @DisplayName("every registered handler has all six templates, so a new type cannot ship without its texts")
    void everyHandlerHasAllTemplates() {
        for (NotificationTypeHandler<?, ?> handler : registry.all()) {
            assertThat(NotificationRenderer.missingTemplates(handler.type()))
                    .as("missing templates of type %s", handler.type())
                    .isEmpty();
        }
    }
}
