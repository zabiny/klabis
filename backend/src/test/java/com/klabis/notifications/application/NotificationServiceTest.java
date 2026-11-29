package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationCreated;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.domain.TestNotification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationService")
class NotificationServiceTest {

    @Mock
    private NotificationRepository repository;

    @Test
    @DisplayName("stores the notification for its recipient and carries a NotificationCreated event with the id only")
    void storesNotification() {
        UserId user = new UserId(UUID.randomUUID());
        TestNotification notification = TestNotification.forSelf(user, Instant.parse("2026-03-01T10:00:00Z"));

        new NotificationService(repository).notify(notification);

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getRecipient()).isEqualTo(user);
        assertThat(saved.getValue().getDomainEvents()).singleElement().isInstanceOfSatisfying(NotificationCreated.class,
                event -> assertThat(event.notificationId()).isEqualTo(notification.getId()));
    }
}
