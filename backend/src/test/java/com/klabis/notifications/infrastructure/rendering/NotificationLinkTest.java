package com.klabis.notifications.infrastructure.rendering;

import com.klabis.notifications.infrastructure.restapi.NotificationsApi;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@DisplayName("linkTo outside an HTTP request")
class NotificationLinkTest {

    @Test
    @DisplayName("yields a relative path, so delivery listeners can build links without a request")
    void relativePath() {
        String href = linkTo(methodOn(NotificationsApi.class).getUnreadNotificationCount(null)).toUri().toString();

        assertThat(href).isEqualTo("/api/notifications/feed/unread-count");
    }
}
