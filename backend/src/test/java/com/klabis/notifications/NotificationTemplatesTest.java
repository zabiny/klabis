package com.klabis.notifications;

import com.klabis.KlabisModuleTest;
import com.klabis.events.application.EventDataProvider;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.domain.NotificationCategory;
import com.klabis.notifications.domain.NotificationTypeHandler;
import com.klabis.notifications.application.NotificationTypes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@KlabisModuleTest(extraIncludes = {"members", "sync"})
@DisplayName("Notification templates of registered types")
class NotificationTemplatesTest {

    @MockitoBean
    private EventDataProvider eventDataProvider;

    @Autowired
    private NotificationTypes registry;

    @Test
    @DisplayName("every registered handler has all six templates, so a new type cannot ship without its texts")
    void everyHandlerHasAllTemplates() {
        for (NotificationTypeHandler<?> handler : registry.all()) {
            assertThat(NotificationRenderer.missingTemplates(handler.type()))
                    .as("missing templates of type %s", handler.type())
                    .isEmpty();
        }
    }

    @Test
    @DisplayName("registry holds exactly the notification types of the settings spec, with their categories")
    void registryMatchesSpecTable() {
        assertThat(registry.all())
                .extracting(handler -> handler.type().key(), NotificationTypeHandler::category)
                .containsExactlyInAnyOrder(
                        tuple("negative-balance", NotificationCategory.FINANCE),
                        tuple("training-group-placement", NotificationCategory.TRAINING_GROUPS),
                        tuple("group-invitations", NotificationCategory.GROUPS),
                        tuple("group-changes", NotificationCategory.GROUPS),
                        tuple("registrations-by-others", NotificationCategory.REGISTRATIONS),
                        tuple("capacity-reached", NotificationCategory.EVENT_COORDINATION));
    }
}
