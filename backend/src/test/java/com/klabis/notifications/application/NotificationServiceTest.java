package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.members.LegalGuardianContactDto;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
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
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationService")
class NotificationServiceTest {

    @Mock
    private NotificationRepository repository;
    @Mock
    private Members members;
    @Mock
    private LegalGuardians legalGuardians;

    @Test
    @DisplayName("stores the notification for its recipient and carries a NotificationCreated event with the id only")
    void storesNotification() {
        UserId user = new UserId(UUID.randomUUID());
        TestNotification notification = TestNotification.forSelf(user, Instant.parse("2026-03-01T10:00:00Z"));

        new NotificationService(repository, members, legalGuardians).notify(notification);

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getRecipient()).isEqualTo(user);
        assertThat(saved.getValue().getDomainEvents()).singleElement().isInstanceOfSatisfying(NotificationCreated.class,
                event -> assertThat(event.notificationId()).isEqualTo(notification.getId()));
    }

    @Test
    @DisplayName("stores a copy for each guardian of a minor addressee, each registering its own NotificationCreated")
    void storesCopiesForGuardians() {
        UserId minor = new UserId(UUID.randomUUID());
        UserId guardianOne = new UserId(UUID.randomUUID());
        UserId guardianTwo = new UserId(UUID.randomUUID());
        when(members.isMinor(MemberId.fromUserId(minor))).thenReturn(true);
        when(legalGuardians.guardiansOf(MemberId.fromUserId(minor))).thenReturn(List.of(
                new LegalGuardianContactDto(guardianOne.uuid(), "A", "B", null),
                new LegalGuardianContactDto(guardianTwo.uuid(), "C", "D", null)));

        new NotificationService(repository, members, legalGuardians)
                .notify(TestNotification.forSelf(minor, Instant.parse("2026-03-01T10:00:00Z")));

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(repository, times(3)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(Notification::getRecipient)
                .containsExactly(minor, guardianOne, guardianTwo);
        assertThat(saved.getAllValues()).allSatisfy(n -> {
            assertThat(n.addressee()).isEqualTo(minor);
            assertThat(n.getDomainEvents()).singleElement().isInstanceOf(NotificationCreated.class);
        });
    }

    @Test
    @DisplayName("stores no copies for an adult addressee")
    void noCopiesForAdult() {
        UserId adult = new UserId(UUID.randomUUID());
        when(members.isMinor(MemberId.fromUserId(adult))).thenReturn(false);

        new NotificationService(repository, members, legalGuardians)
                .notify(TestNotification.forSelf(adult, Instant.parse("2026-03-01T10:00:00Z")));

        verify(repository, times(1)).save(any());
        verifyNoInteractions(legalGuardians);
    }
}
