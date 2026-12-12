package com.klabis.notifications.infrastructure.rendering;

import com.klabis.common.users.UserId;
import com.klabis.notifications.application.NotificationTypes;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.TestNotificationHandler;
import com.klabis.notifications.domain.TestNotification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.Link;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("NotificationMessageFactory target path")
class NotificationMessageFactoryTest {

    private static NotificationMessageFactory factoryWithLink(String href) {
        TestNotificationLinkBuilder builder = new TestNotificationLinkBuilder() {
            @Override
            public Optional<Link> link(TestNotification notification) {
                return href == null ? Optional.empty() : Optional.of(Link.of(href));
            }
        };
        return new NotificationMessageFactory(new NotificationTypes(List.of(new TestNotificationHandler())),
                List.of(builder));
    }

    private static Notification notification() {
        UserId user = new UserId(UUID.randomUUID());
        return TestNotification.forSelf(user, Instant.now());
    }

    @Test
    @DisplayName("drops the /api prefix of a relative link")
    void dropsApiPrefix() {
        assertThat(factoryWithLink("/api/members/1/account").targetPath(notification()))
                .contains("/members/1/account");
    }

    @Test
    @DisplayName("drops host and /api prefix of an absolute link built inside a request")
    void dropsHostOfAbsoluteLink() {
        assertThat(factoryWithLink("https://localhost:8443/api/members/1/account").targetPath(notification()))
                .contains("/members/1/account");
    }

    @Test
    @DisplayName("is empty when the type has no page to link to")
    void emptyWithoutLink() {
        assertThat(factoryWithLink(null).targetPath(notification())).isEmpty();
    }

    @Test
    @DisplayName("fails to start when a notification type has no link builder")
    void failsWithoutLinkBuilder() {
        NotificationTypes types = new NotificationTypes(List.of(new TestNotificationHandler()));

        assertThatThrownBy(() -> new NotificationMessageFactory(types, List.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Notification type 'test-notification' has no link builder");
    }
}
