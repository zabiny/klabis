package com.klabis.notifications.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.users.UserId;
import com.klabis.notifications.NotificationsWebMvcTest;
import com.klabis.notifications.application.NotificationFeedPort;
import com.klabis.notifications.application.NotificationNotFoundException;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationId;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.NotificationTypeHandler;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.infrastructure.types.NotificationTypeRegistry;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.infrastructure.rendering.RenderedNotification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Notification feed API tests")
@NotificationsWebMvcTest
class NotificationFeedControllerTest {

    private static final String USER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final UserId USER = new UserId(UUID.fromString(USER_ID));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationFeedPort feedPort;

    @Autowired
    private NotificationRenderer renderer;

    @Autowired
    private NotificationTypeRegistry registry;

    @BeforeEach
    void stubRendering() {
        reset(feedPort, renderer, registry);
        when(renderer.render(any(), eq(NotificationChannel.FEED), eq("")))
                .thenReturn(new RenderedNotification("Titulek", "Text", "/members/1/account"));
    }

    private static TestNotification unread(Instant occurredAt) {
        return TestNotification.forSelf(USER, occurredAt);
    }

    private static TestNotification read(Instant occurredAt) {
        TestNotification notification = TestNotification.forSelf(USER, occurredAt);
        notification.markRead(occurredAt.plusSeconds(1));
        return notification;
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed lists the user's notifications in the order of the port (newest first) with default size 20")
    void listsOwnNotificationsNewestFirst() throws Exception {
        TestNotification newer = unread(Instant.parse("2026-03-02T10:00:00Z"));
        TestNotification older = read(Instant.parse("2026-03-01T10:00:00Z"));
        when(feedPort.listFeed(USER, null, false, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<Notification>(List.of(newer, older), PageRequest.of(0, 20), 2));
        when(feedPort.unreadCount(USER)).thenReturn(1L);

        mockMvc.perform(get("/api/notifications/feed").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.notifications", hasSize(2)))
                .andExpect(jsonPath("$._embedded.notifications[0].id").value(newer.getId().value().toString()))
                .andExpect(jsonPath("$._embedded.notifications[0].type").value("test-notification"))
                .andExpect(jsonPath("$._embedded.notifications[0].title").value("Titulek"))
                .andExpect(jsonPath("$._embedded.notifications[0].text").value("Text"))
                .andExpect(jsonPath("$._embedded.notifications[0].createdAt").exists())
                .andExpect(jsonPath("$._embedded.notifications[0].read").value(false))
                .andExpect(jsonPath("$._embedded.notifications[0].targetPath").value("/members/1/account"))
                .andExpect(jsonPath("$._embedded.notifications[1].id").value(older.getId().value().toString()))
                .andExpect(jsonPath("$._embedded.notifications[1].read").value(true))
                .andExpect(jsonPath("$._links.self.href", endsWith("/api/notifications/feed")))
                .andExpect(jsonPath("$._links.notificationSettings.href", endsWith("/api/notifications")));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed with type lists only that type and its paging links keep the type")
    void filtersByType() throws Exception {
        TestNotification item = unread(Instant.parse("2026-03-02T10:00:00Z"));
        when(feedPort.listFeed(USER, TestNotification.TYPE, false, PageRequest.of(0, 1)))
                .thenReturn(new PageImpl<Notification>(List.of(item), PageRequest.of(0, 1), 3));
        when(feedPort.unreadCount(USER)).thenReturn(1L);

        mockMvc.perform(get("/api/notifications/feed?type=test-notification&size=1")
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.notifications", hasSize(1)))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$._links.self.href", containsString("type=test-notification")))
                .andExpect(jsonPath("$._links.next.href", containsString("type=test-notification")))
                .andExpect(jsonPath("$._links.last.href", containsString("type=test-notification")));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed with unread=true lists only unread, combines with type and its paging links keep both")
    void filtersUnreadCombinedWithType() throws Exception {
        TestNotification item = unread(Instant.parse("2026-03-02T10:00:00Z"));
        when(feedPort.listFeed(USER, TestNotification.TYPE, true, PageRequest.of(0, 1)))
                .thenReturn(new PageImpl<Notification>(List.of(item), PageRequest.of(0, 1), 3));
        when(feedPort.unreadCount(USER)).thenReturn(3L);

        mockMvc.perform(get("/api/notifications/feed?type=test-notification&unread=true&size=1")
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.notifications", hasSize(1)))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$._links.self.href", containsString("unread=true")))
                .andExpect(jsonPath("$._links.next.href", containsString("unread=true")))
                .andExpect(jsonPath("$._links.next.href", containsString("type=test-notification")))
                .andExpect(jsonPath("$._links.last.href", containsString("unread=true")));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed with unread=false does not restrict to read notifications")
    void unreadFalseMeansNoRestriction() throws Exception {
        when(feedPort.listFeed(USER, null, false, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<Notification>(List.of(), PageRequest.of(0, 20), 0));

        mockMvc.perform(get("/api/notifications/feed").param("unread", "false")
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk());

        verify(feedPort).listFeed(USER, null, false, PageRequest.of(0, 20));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed with an unknown type answers an empty page, not 400")
    void unknownTypeGivesEmptyPage() throws Exception {
        NotificationType unknown = new NotificationType("removed-type");
        when(feedPort.listFeed(USER, unknown, false, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<Notification>(List.of(), PageRequest.of(0, 20), 0));

        mockMvc.perform(get("/api/notifications/feed").param("type", "removed-type")
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded").doesNotExist());
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed links the notification type catalogue")
    void linksTypeCatalogue() throws Exception {
        when(feedPort.listFeed(USER, null, false, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<Notification>(List.of(), PageRequest.of(0, 20), 0));

        mockMvc.perform(get("/api/notifications/feed").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(jsonPath("$._links.notificationTypes.href", endsWith("/api/notifications/types")));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET types lists registered types in display order with labels and a self link, for any authenticated user")
    void listsTypes() throws Exception {
        NotificationTypeHandler<?> first = handler("first", "První", 1);
        NotificationTypeHandler<?> second = handler("second", "Druhý", 2);
        when(registry.all()).thenReturn(List.of(first, second));

        mockMvc.perform(get("/api/notifications/types").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.notificationTypes", hasSize(2)))
                .andExpect(jsonPath("$._embedded.notificationTypes[0].type").value("first"))
                .andExpect(jsonPath("$._embedded.notificationTypes[0].label").value("První"))
                .andExpect(jsonPath("$._embedded.notificationTypes[1].type").value("second"))
                .andExpect(jsonPath("$._embedded.notificationTypes[1].label").value("Druhý"))
                .andExpect(jsonPath("$._links.self.href", endsWith("/api/notifications/types")));
    }

    @Test
    @DisplayName("GET types requires authentication")
    void typesRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/notifications/types").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isUnauthorized());
    }

    private static NotificationTypeHandler<?> handler(String key, String label, int order) {
        NotificationTypeHandler<?> handler = mock(NotificationTypeHandler.class);
        when(handler.type()).thenReturn(new NotificationType(key));
        when(handler.label()).thenReturn(label);
        when(handler.displayOrder()).thenReturn(order);
        return handler;
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed ignores a client supplied sort")
    void ignoresSort() throws Exception {
        when(feedPort.listFeed(USER, null, false, PageRequest.of(1, 5)))
                .thenReturn(new PageImpl<Notification>(List.of(), PageRequest.of(1, 5), 0));

        mockMvc.perform(get("/api/notifications/feed").param("page", "1").param("size", "5")
                        .param("sort", "occurred_at,asc").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk());

        verify(feedPort).listFeed(USER, null, false, PageRequest.of(1, 5));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("markNotificationRead template is present only on unread notifications")
    void itemTemplateOnlyWhileUnread() throws Exception {
        TestNotification unread = unread(Instant.parse("2026-03-02T10:00:00Z"));
        TestNotification read = read(Instant.parse("2026-03-01T10:00:00Z"));
        when(feedPort.listFeed(USER, null, false, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<Notification>(List.of(unread, read), PageRequest.of(0, 20), 2));
        when(feedPort.unreadCount(USER)).thenReturn(1L);

        mockMvc.perform(get("/api/notifications/feed").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.notifications[0]._templates.markNotificationRead").exists())
                .andExpect(jsonPath("$._embedded.notifications[0]._links.self.href",
                        endsWith("/api/notifications/feed/" + unread.getId().value() + "/read")))
                .andExpect(jsonPath("$._embedded.notifications[1]._templates").doesNotExist());
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("markAllNotificationsRead template is present while any notification is unread")
    void collectionTemplateWhileUnread() throws Exception {
        when(feedPort.listFeed(USER, null, false, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<Notification>(List.of(read(Instant.parse("2026-03-01T10:00:00Z"))),
                        PageRequest.of(0, 20), 1));
        when(feedPort.unreadCount(USER)).thenReturn(2L);

        mockMvc.perform(get("/api/notifications/feed").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._templates.markAllNotificationsRead.target",
                        endsWith("/api/notifications/feed/read-all")));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("markAllNotificationsRead template is absent when everything is read")
    void collectionTemplateAbsentWhenAllRead() throws Exception {
        when(feedPort.listFeed(USER, null, false, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<Notification>(List.of(read(Instant.parse("2026-03-01T10:00:00Z"))),
                        PageRequest.of(0, 20), 1));
        when(feedPort.unreadCount(USER)).thenReturn(0L);

        mockMvc.perform(get("/api/notifications/feed").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._templates.markAllNotificationsRead").doesNotExist());
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("empty feed still answers a collection")
    void emptyFeed() throws Exception {
        when(feedPort.listFeed(USER, null, false, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<Notification>(List.of(), PageRequest.of(0, 20), 0));

        mockMvc.perform(get("/api/notifications/feed").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.self.href", endsWith("/api/notifications/feed")))
                .andExpect(jsonPath("$._templates.markAllNotificationsRead").doesNotExist());
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET unread-count returns the number with a self link")
    void unreadCount() throws Exception {
        when(feedPort.unreadCount(USER)).thenReturn(3L);

        mockMvc.perform(get("/api/notifications/feed/unread-count").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(3))
                .andExpect(jsonPath("$._links.self.href", endsWith("/api/notifications/feed/unread-count")));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("POST read marks the user's notification read")
    void marksRead() throws Exception {
        NotificationId id = NotificationId.generate();

        mockMvc.perform(post("/api/notifications/feed/{id}/read", id.value()).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isNoContent());

        verify(feedPort).markRead(USER, id);
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("POST read of another user's notification answers 404")
    void anotherUsersNotificationIsNotFound() throws Exception {
        NotificationId id = NotificationId.generate();
        doThrow(new NotificationNotFoundException(id)).when(feedPort).markRead(USER, id);

        mockMvc.perform(post("/api/notifications/feed/{id}/read", id.value()).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("POST read-all marks all notifications of the user read")
    void marksAllRead() throws Exception {
        mockMvc.perform(post("/api/notifications/feed/read-all").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isNoContent());

        verify(feedPort).markAllRead(USER);
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("API root links the feed for every authenticated user")
    void rootLinksFeed() throws Exception {
        mockMvc.perform(get("/api").accept(MediaTypes.HAL_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.notificationFeed.href").value("http://localhost/api/notifications/feed{?type,unread}"))
                .andExpect(jsonPath("$._links.unreadNotificationCount.href",
                        endsWith("/api/notifications/feed/unread-count")));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed skips a notification whose rendering fails instead of failing the feed")
    void skipsUnrenderableItem() throws Exception {
        TestNotification broken = unread(Instant.parse("2026-03-02T10:00:00Z"));
        TestNotification fine = unread(Instant.parse("2026-03-01T10:00:00Z"));
        when(feedPort.listFeed(USER, null, false, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<Notification>(List.of(broken, fine), PageRequest.of(0, 20), 2));
        when(feedPort.unreadCount(USER)).thenReturn(2L);
        when(renderer.render(eq(broken), eq(NotificationChannel.FEED), eq(""))).thenThrow(new IllegalStateException("template"));

        mockMvc.perform(get("/api/notifications/feed").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.notifications", hasSize(1)))
                .andExpect(jsonPath("$._embedded.notifications[0].id").value(fine.getId().value().toString()));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed accepts the maximum page size 500")
    void acceptsMaximumPageSize() throws Exception {
        when(feedPort.listFeed(USER, null, false, PageRequest.of(0, 500)))
                .thenReturn(new PageImpl<Notification>(List.of(), PageRequest.of(0, 500), 0));
        when(feedPort.unreadCount(USER)).thenReturn(0L);

        mockMvc.perform(get("/api/notifications/feed?size=500").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk());

        verify(feedPort).listFeed(USER, null, false, PageRequest.of(0, 500));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed rejects page size above 500 without calling the port")
    void rejectsPageSizeAboveMaximum() throws Exception {
        mockMvc.perform(get("/api/notifications/feed?size=501").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(feedPort);
    }
}
