package com.klabis.notifications.infrastructure.rendering;

import com.klabis.common.users.UserId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.domain.TestNotificationHandler;
import com.klabis.notifications.infrastructure.types.NotificationTypeRegistry;
import com.klabis.notifications.infrastructure.types.TestNotificationMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.Link;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@DisplayName("NotificationMessageFactory target path")
class NotificationMessageFactoryTest {

    private static NotificationMessageFactory factoryWithLink(String href) {
        TestNotificationMapper mapper = new TestNotificationMapper() {
            @Override
            public Optional<Link> link(TestNotification notification) {
                return href == null ? Optional.empty() : Optional.of(Link.of(href));
            }
        };
        return new NotificationMessageFactory(new NotificationTypeRegistry(List.of(new TestNotificationHandler()), List.of(mapper)), mock(Members.class));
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
}
