package com.klabis.notifications.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.users.UserId;
import com.klabis.notifications.NotificationsWebMvcTest;
import com.klabis.notifications.application.NotificationFeedPort;
import com.klabis.notifications.application.NotificationFeedPort.NotificationFeed;
import com.klabis.notifications.application.NotificationNotFoundException;
import com.klabis.notifications.application.RenderedNotification;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationId;
import com.klabis.notifications.domain.TestNotification;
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

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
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

    @BeforeEach
    void stubRendering() {
        reset(feedPort);
        when(feedPort.renderForFeed(any()))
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

    private static NotificationFeed feed(List<Notification> items, PageRequest pageable, long total,
                                         boolean hasUnread) {
        return new NotificationFeed(new PageImpl<>(items, pageable, total), hasUnread);
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed lists the user's notifications in the order of the port (newest first) with default size 20")
    void listsOwnNotificationsNewestFirst() throws Exception {
        TestNotification newer = unread(Instant.parse("2026-03-02T10:00:00Z"));
        TestNotification older = read(Instant.parse("2026-03-01T10:00:00Z"));
        when(feedPort.listFeed(eq(USER), isNull(), isNull(), eq(PageRequest.of(0, 20))))
                .thenReturn(feed(List.of(newer, older), PageRequest.of(0, 20), 2, true));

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
    @DisplayName("GET feed with category passes it on and its paging links keep the category")
    void filtersByCategory() throws Exception {
        TestNotification item = unread(Instant.parse("2026-03-02T10:00:00Z"));
        when(feedPort.listFeed(eq(USER), eq("FINANCE"), isNull(), eq(PageRequest.of(0, 1))))
                .thenReturn(feed(List.of(item), PageRequest.of(0, 1), 3, true));

        mockMvc.perform(get("/api/notifications/feed?category=FINANCE&size=1")
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.notifications", hasSize(1)))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$._links.self.href", containsString("category=FINANCE")))
                .andExpect(jsonPath("$._links.next.href", containsString("category=FINANCE")))
                .andExpect(jsonPath("$._links.last.href", containsString("category=FINANCE")));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed with unread=true lists only unread, combines with category and its paging links keep both")
    void filtersUnreadCombinedWithCategory() throws Exception {
        TestNotification item = unread(Instant.parse("2026-03-02T10:00:00Z"));
        when(feedPort.listFeed(eq(USER), eq("FINANCE"), eq(true), eq(PageRequest.of(0, 1))))
                .thenReturn(feed(List.of(item), PageRequest.of(0, 1), 3, true));

        mockMvc.perform(get("/api/notifications/feed?category=FINANCE&unread=true&size=1")
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.notifications", hasSize(1)))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$._links.self.href", containsString("unread=true")))
                .andExpect(jsonPath("$._links.next.href", containsString("unread=true")))
                .andExpect(jsonPath("$._links.next.href", containsString("category=FINANCE")))
                .andExpect(jsonPath("$._links.last.href", containsString("unread=true")));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed passes unread=false on to the port")
    void unreadFalseIsPassedOn() throws Exception {
        when(feedPort.listFeed(eq(USER), isNull(), eq(false), eq(PageRequest.of(0, 20))))
                .thenReturn(feed(List.of(), PageRequest.of(0, 20), 0, false));

        mockMvc.perform(get("/api/notifications/feed").param("unread", "false")
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk());

        verify(feedPort).listFeed(eq(USER), isNull(), eq(false), eq(PageRequest.of(0, 20)));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed with an unknown category answers an empty page, not 400")
    void unknownCategoryGivesEmptyPage() throws Exception {
        when(feedPort.listFeed(eq(USER), eq("REMOVED"), isNull(), eq(PageRequest.of(0, 20))))
                .thenReturn(feed(List.of(), PageRequest.of(0, 20), 0, false));

        mockMvc.perform(get("/api/notifications/feed").param("category", "REMOVED")
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded").doesNotExist());
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed links the notification category catalogue")
    void linksCategoryCatalogue() throws Exception {
        when(feedPort.listFeed(eq(USER), isNull(), isNull(), eq(PageRequest.of(0, 20))))
                .thenReturn(feed(List.of(), PageRequest.of(0, 20), 0, false));

        mockMvc.perform(get("/api/notifications/feed").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(jsonPath("$._links.notificationCategories.href",
                        endsWith("/api/notifications/categories")));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET categories lists every category in display order with labels and a self link, for any authenticated user")
    void listsCategories() throws Exception {
        mockMvc.perform(get("/api/notifications/categories").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.notificationCategories[*].category",
                        contains("FINANCE", "TRAINING_GROUPS", "GROUPS", "REGISTRATIONS", "EVENT_COORDINATION")))
                .andExpect(jsonPath("$._embedded.notificationCategories[*].label",
                        contains("Finance", "Tréninkové skupiny", "Skupiny", "Přihlášky", "Vedoucí akce")))
                .andExpect(jsonPath("$._links.self.href", endsWith("/api/notifications/categories")));
    }

    @Test
    @DisplayName("GET categories requires authentication")
    void categoriesRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/notifications/categories").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed passes the requested paging to the port")
    void passesPaging() throws Exception {
        when(feedPort.listFeed(eq(USER), isNull(), isNull(), argThat(p -> p.getPageNumber() == 1 && p.getPageSize() == 5)))
                .thenReturn(feed(List.of(), PageRequest.of(1, 5), 0, false));

        mockMvc.perform(get("/api/notifications/feed").param("page", "1").param("size", "5")
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk());

        verify(feedPort).listFeed(eq(USER), isNull(), isNull(),
                argThat(p -> p.getPageNumber() == 1 && p.getPageSize() == 5));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("markNotificationRead template is present only on unread notifications")
    void itemTemplateOnlyWhileUnread() throws Exception {
        TestNotification unread = unread(Instant.parse("2026-03-02T10:00:00Z"));
        TestNotification read = read(Instant.parse("2026-03-01T10:00:00Z"));
        when(feedPort.listFeed(eq(USER), isNull(), isNull(), eq(PageRequest.of(0, 20))))
                .thenReturn(feed(List.of(unread, read), PageRequest.of(0, 20), 2, true));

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
        when(feedPort.listFeed(eq(USER), isNull(), isNull(), eq(PageRequest.of(0, 20))))
                .thenReturn(feed(List.of(read(Instant.parse("2026-03-01T10:00:00Z"))), PageRequest.of(0, 20), 1,
                        true));

        mockMvc.perform(get("/api/notifications/feed").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._templates.markAllNotificationsRead.target",
                        endsWith("/api/notifications/feed/read-all")));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("markAllNotificationsRead template is absent when everything is read")
    void collectionTemplateAbsentWhenAllRead() throws Exception {
        when(feedPort.listFeed(eq(USER), isNull(), isNull(), eq(PageRequest.of(0, 20))))
                .thenReturn(feed(List.of(read(Instant.parse("2026-03-01T10:00:00Z"))), PageRequest.of(0, 20), 1,
                        false));

        mockMvc.perform(get("/api/notifications/feed").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._templates.markAllNotificationsRead").doesNotExist());
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("empty feed still answers a collection")
    void emptyFeed() throws Exception {
        when(feedPort.listFeed(eq(USER), isNull(), isNull(), eq(PageRequest.of(0, 20))))
                .thenReturn(feed(List.of(), PageRequest.of(0, 20), 0, false));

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
    @DisplayName("API root links the feed and the settings page for every authenticated user")
    void rootLinksFeed() throws Exception {
        mockMvc.perform(get("/api").accept(MediaTypes.HAL_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.notificationFeed.href").value("http://localhost/api/notifications/feed{?category,unread}"))
                .andExpect(jsonPath("$._links.unreadNotificationCount.href",
                        endsWith("/api/notifications/feed/unread-count")))
                .andExpect(jsonPath("$._links.settings.href", endsWith("/api/notifications")))
                .andExpect(jsonPath("$._links.notifications").doesNotExist());
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed skips a notification whose rendering fails instead of failing the feed")
    void skipsUnrenderableItem() throws Exception {
        TestNotification broken = unread(Instant.parse("2026-03-02T10:00:00Z"));
        TestNotification fine = unread(Instant.parse("2026-03-01T10:00:00Z"));
        when(feedPort.listFeed(eq(USER), isNull(), isNull(), eq(PageRequest.of(0, 20))))
                .thenReturn(feed(List.of(broken, fine), PageRequest.of(0, 20), 2, true));
        when(feedPort.renderForFeed(broken)).thenThrow(new IllegalStateException("template"));

        mockMvc.perform(get("/api/notifications/feed").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.notifications", hasSize(1)))
                .andExpect(jsonPath("$._embedded.notifications[0].id").value(fine.getId().value().toString()));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("GET feed answers 400 when the port rejects the page size")
    void rejectsPageSizeAboveMaximum() throws Exception {
        when(feedPort.listFeed(eq(USER), isNull(), isNull(), argThat(p -> p.getPageSize() == 501)))
                .thenThrow(new IllegalArgumentException("size must not exceed 500"));

        mockMvc.perform(get("/api/notifications/feed?size=501").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isBadRequest());
    }
}
