package com.klabis.notifications;

import com.klabis.KlabisModuleTest;
import com.klabis.events.application.EventDataProvider;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.domain.ChannelDefaults;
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
    @DisplayName("registry holds exactly the notification types of the settings spec, with their default channels")
    void registryMatchesSpecTable() {
        assertThat(registry.all())
                .extracting(NotificationTypeHandler::label, NotificationTypeHandler::defaults)
                .containsExactlyInAnyOrder(
                        tuple("Záporný zůstatek", new ChannelDefaults(true, true)),
                        tuple("Zařazení do tréninkové skupiny", new ChannelDefaults(true, false)),
                        tuple("Pozvánky do skupin", new ChannelDefaults(true, true)),
                        tuple("Změny ve skupinách", new ChannelDefaults(true, false)),
                        tuple("Přihlášky někým jiným", new ChannelDefaults(true, true)),
                        tuple("Naplněná kapacita akce", new ChannelDefaults(true, true)));
    }
}
