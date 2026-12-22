package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.application.NotificationFeedPort.NotificationFeed;
import com.klabis.notifications.domain.GroupChangeNotification;
import com.klabis.notifications.domain.GroupChangesHandler;
import com.klabis.notifications.domain.GroupInvitationNotification;
import com.klabis.notifications.domain.GroupInvitationsHandler;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationId;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.domain.TestNotificationHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationFeedService")
class NotificationFeedServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-02T10:00:00Z");
    private static final UserId USER = new UserId(UUID.randomUUID());

    @Mock
    private NotificationRepository repository;

    @Mock
    private NotificationRendering rendering;

    private NotificationFeedService service() {
        NotificationTypes types = new NotificationTypes(List.of(
                new TestNotificationHandler(), new GroupInvitationsHandler(), new GroupChangesHandler()));
        return new NotificationFeedService(repository, types, rendering, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private void noUnread() {
        when(repository.count(NotificationFilter.all().withRecipient(USER).withUnread(true))).thenReturn(0L);
    }

    @Test
    @DisplayName("listFeed restricts the page to the recipient and all types of the requested category")
    void listsFeedOfCategory() {
        var pageable = PageRequest.of(0, 20);
        var expected = new PageImpl<Notification>(List.of(), pageable, 0);
        when(repository.findAll(NotificationFilter.all().withRecipient(USER).withTypes(
                Set.of(GroupInvitationNotification.TYPE, GroupChangeNotification.TYPE)), pageable))
                .thenReturn(expected);
        noUnread();

        assertThat(service().listFeed(USER, "GROUPS", false, pageable).page()).isSameAs(expected);
    }

    @Test
    @DisplayName("listFeed with unread restricts to unread notifications, combined with the category")
    void listsUnreadFeedOfCategory() {
        var pageable = PageRequest.of(0, 20);
        var expected = new PageImpl<Notification>(List.of(), pageable, 0);
        when(repository.findAll(NotificationFilter.all().withRecipient(USER)
                .withTypes(Set.of(TestNotification.TYPE)).withUnread(true), pageable))
                .thenReturn(expected);
        noUnread();

        assertThat(service().listFeed(USER, "FINANCE", true, pageable).page()).isSameAs(expected);
    }

    @Test
    @DisplayName("listFeed with an unknown category matches no type")
    void unknownCategoryMatchesNothing() {
        var pageable = PageRequest.of(0, 20);
        var expected = new PageImpl<Notification>(List.of(), pageable, 0);
        when(repository.findAll(NotificationFilter.all().withRecipient(USER).withTypes(Set.of()), pageable))
                .thenReturn(expected);
        noUnread();

        assertThat(service().listFeed(USER, "test-notification", false, pageable).page()).isSameAs(expected);
    }

    @Test
    @DisplayName("listFeed without a category, or with a blank one, does not restrict the type")
    void listsFeedOfAllCategories() {
        var pageable = PageRequest.of(0, 20);
        var expected = new PageImpl<Notification>(List.of(), pageable, 0);
        when(repository.findAll(NotificationFilter.all().withRecipient(USER), pageable)).thenReturn(expected);
        noUnread();

        assertThat(service().listFeed(USER, null, false, pageable).page()).isSameAs(expected);
        assertThat(service().listFeed(USER, " ", false, pageable).page()).isSameAs(expected);
    }

    @Test
    @DisplayName("listFeed treats a missing or false unread flag as no restriction")
    void unreadDefaultsToAll() {
        var pageable = PageRequest.of(0, 20);
        var expected = new PageImpl<Notification>(List.of(), pageable, 0);
        when(repository.findAll(NotificationFilter.all().withRecipient(USER), pageable)).thenReturn(expected);
        noUnread();

        assertThat(service().listFeed(USER, null, null, pageable).page()).isSameAs(expected);
        assertThat(service().listFeed(USER, null, false, pageable).page()).isSameAs(expected);
    }

    @Test
    @DisplayName("listFeed always sorts newest first: a client supplied sort is dropped")
    void dropsClientSort() {
        var sorted = PageRequest.of(1, 5, Sort.by("occurred_at").ascending());
        var newestFirst = PageRequest.of(1, 5);
        var expected = new PageImpl<Notification>(List.of(), newestFirst, 0);
        when(repository.findAll(NotificationFilter.all().withRecipient(USER), newestFirst)).thenReturn(expected);
        noUnread();

        assertThat(service().listFeed(USER, null, false, sorted).page()).isSameAs(expected);
    }

    @Test
    @DisplayName("listFeed accepts page size 500 and rejects a larger one without touching the repository")
    void capsPageSize() {
        var maximum = PageRequest.of(0, 500);
        when(repository.findAll(NotificationFilter.all().withRecipient(USER), maximum))
                .thenReturn(new PageImpl<>(List.of(), maximum, 0));
        noUnread();

        assertThat(service().listFeed(USER, null, false, maximum).page().getSize()).isEqualTo(500);

        var tooBig = PageRequest.of(0, 501);
        assertThatThrownBy(() -> service().listFeed(USER, null, false, tooBig))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("size must not exceed 500");
    }

    @Test
    @DisplayName("listFeed reports hasUnread from the unread count of the user, independent of the page filter")
    void reportsHasUnread() {
        var pageable = PageRequest.of(0, 20);
        when(repository.findAll(NotificationFilter.all().withRecipient(USER), pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));
        when(repository.count(NotificationFilter.all().withRecipient(USER).withUnread(true))).thenReturn(2L);

        NotificationFeed feed = service().listFeed(USER, null, false, pageable);

        assertThat(feed.hasUnread()).isTrue();
    }

    @Test
    @DisplayName("renderForFeed renders the notification for the feed channel without a link prefix")
    void rendersForFeed() {
        TestNotification notification = TestNotification.forSelf(USER, NOW);
        var rendered = new RenderedNotification("Titulek", "Text", "/path");
        when(rendering.render(notification, NotificationChannel.FEED)).thenReturn(rendered);

        assertThat(service().renderForFeed(notification)).isSameAs(rendered);
    }

    @Test
    @DisplayName("markRead marks an own unread notification read and saves it")
    void marksRead() {
        TestNotification notification = TestNotification.forSelf(USER, NOW.minusSeconds(60));
        when(repository.findOne(NotificationFilter.all().withRecipient(USER).withId(notification.getId())))
                .thenReturn(Optional.of(notification));

        service().markRead(USER, notification.getId());

        assertThat(notification.getReadAt()).isEqualTo(NOW);
        verify(repository).save(notification);
    }

    @Test
    @DisplayName("markRead is idempotent for an already read notification")
    void idempotent() {
        TestNotification notification = TestNotification.forSelf(USER, NOW.minusSeconds(60));
        notification.markRead(NOW.minusSeconds(30));
        when(repository.findOne(NotificationFilter.all().withRecipient(USER).withId(notification.getId())))
                .thenReturn(Optional.of(notification));

        service().markRead(USER, notification.getId());

        assertThat(notification.getReadAt()).isEqualTo(NOW.minusSeconds(30));
        verify(repository, never()).save(notification);
    }

    @Test
    @DisplayName("markRead of a notification not found for the user (e.g. another user's) is not found")
    void notFound() {
        NotificationId id = NotificationId.generate();
        when(repository.findOne(NotificationFilter.all().withRecipient(USER).withId(id))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().markRead(USER, id)).isInstanceOf(NotificationNotFoundException.class);
    }

    @Test
    @DisplayName("markAllRead marks every unread notification of the user with one bulk update")
    void marksAllRead() {
        service().markAllRead(USER);

        verify(repository).markAllRead(USER, NOW);
    }

    @Test
    @DisplayName("unreadCount counts only the user's unread notifications")
    void unreadCount() {
        when(repository.count(NotificationFilter.all().withRecipient(USER).withUnread(true))).thenReturn(3L);

        assertThat(service().unreadCount(USER)).isEqualTo(3);
    }
}
