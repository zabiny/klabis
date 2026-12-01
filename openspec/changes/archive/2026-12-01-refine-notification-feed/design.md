# Design

## Context

The feed was introduced by `introduce-notification-feed` (archived), whose design.md has the background:

- **API.** `GET /api/notifications/feed` (`getNotificationFeed`) is already a paged HAL collection: `page`, `size` (default 20, max 100), and `first`/`prev`/`next`/`last` links. It is always newest first.
- **Frontend.** The feed page ignores paging and shows only the first page.
- **Types.** Notification types and their labels are known to the backend registry. The frontend sees them only on the settings resource.
- **Unread.** `NotificationFilter` already has an `unread` dimension, which is used for the unread count.

Other list pages share a layout:
- an `h1`, then a toolbar row with secondary action buttons,
- a filter bar above the list (events use a native select for the event type, members a checkbox "Jen neúplní"),
- the shared `Pagination` control below the list.

Filter values live in the URL through `useUrlFilters`.

## Goals / Non-Goals

**Goals:**
- Reach every notification within the 90-day retention.
- Filter by one notification type.
- Show only unread notifications, alone or combined with the type filter.
- Bring the feed page in line with the shared list-page layout.

**Non-Goals:**
- Multi-type selection.
- Search.
- Infinite scroll.
- Changes to the bell or the unread count. The count stays global and ignores the filter.

## Decisions

### D1: The feed gains optional `type` and `unread` query parameters

`getNotificationFeed` accepts `type` (a notification type key) and `unread` (boolean). With `type`, only notifications of that type are returned. With `unread=true`, only unread ones are returned. Both combine with AND. The paging links carry the parameters, and the count and the total refer to the filtered set.

`unread=false` or an absent `unread` means no restriction, not "read only". The existing `NotificationFilter.unread` dimension is reused.

`NotificationFilter` gains a type dimension and the JDBC adapter adds `type = :type`. The `type` column already exists and is the subtype discriminator. With the club's volumes, no index is needed.

- **Unknown key:** an empty page, not 400. The filter comes from the user's URL, and a type removed from the system should not break a bookmark.
- **Alternative considered:** filtering on the client over a larger page. Rejected because the counts and the paging would be wrong.

### D2: Type options come from a small catalogue endpoint linked from the feed

The design adds `GET /api/notifications/types` (`getNotificationTypes`). It returns the registered types `{ type, label }` in display order, the same order and labels as on the settings page.

- **Link.** The feed response links to it as `notificationTypes`, so the frontend follows a link and never builds the URL itself.
- **Access.** Any authenticated user may read it. It reveals only type names.
- **Why not embed the options in the paged feed:** a paged collection carries no extra top-level fields. Adding them would need a custom wrapper only for this one list.
- **Why not reuse the settings resource:** it is per user and authorised by `NOTIFICATIONS_MANAGE_SETTINGS`. The feed must not depend on it.
- **Precedent:** the events filter does the same through its event-type catalogue.

### D3: Page, size and filters live in the URL

The feed page reads and writes `type`, `unread`, `page` and `size` through `useUrlFilters` and URL search params, and passes them to the feed request.

- Changing either filter resets `page` to 0.
- Back navigation and reload therefore restore the view. This covers the spec scenario of returning from an opened notification.
- **Alternative considered:** component state. It loses the page on back navigation.

### D4: Reuse the shared layout pieces

The page layout follows the shared list-page pattern:

- `h1` "Notifikace".
- A toolbar row with secondary `Button`s:
  - "Nastavení notifikací" with the `Settings` icon. It navigates to the settings route and is shown only when the `notificationSettings` link is present.
  - "Označit vše jako přečtené".
- A filter bar:
  - a labelled native select "Typ notifikace", in the style of the events filter, whose first option is "Vše",
  - a checkbox "Jen nepřečtené", in the style of the members filter "Jen neúplní".
- The existing card list. The cards remain, because a notification is a title plus text, not table columns.
- The shared `Pagination` control from `KlabisTable`, driven by the feed's `page` metadata, with page sizes 10/20/50.
- The empty state says "no notifications" without a filter, "no notifications of this type" with the type filter, and "no unread notifications" with the unread filter. With both filters on, the unread text is shown.

"Označit vše jako přečtené" keeps calling `markAllNotificationsRead`, which marks every notification of the user regardless of the filter.

## API

| Endpoint | Change |
|---|---|
| `GET /api/notifications/feed?page&size&type&unread` (`getNotificationFeed`) | New optional query parameters: `type` (string, notification type key) and `unread` (boolean; `true` returns only unread notifications). The response is unchanged except for the new link `notificationTypes` → `getNotificationTypes`. The paging links keep both parameters. |
| `GET /api/notifications/types` (`getNotificationTypes`) | New. Response: a HAL collection `_embedded.notificationTypes[]` of `{ type, label }` in display order, with link `self`. Requires authentication only. |

The existing links and templates of the feed (`self`, `first`/`prev`/`next`/`last`, `notificationSettings`, `markAllNotificationsRead`, item `markNotificationRead`) are unchanged.

## Domain changes

The only domain change is that `NotificationFilter` gains an optional type. The unread filter reuses the existing `unread` dimension. No aggregate changes.

```mermaid
classDiagram
    class NotificationFilter {
        UserId recipient
        NotificationId id
        Boolean unread
        NotificationType type
        withType(type) NotificationFilter
    }
```

| Element | Change | Description |
|---|---|---|
| `NotificationFilter.type` | added | Restricts the notifications to one type; absent means all types. |

## Risks / Trade-offs

- [The feed page is opened with `page` beyond the last page, for example after notifications expired] → The API returns an empty page. The page then shows the empty state with the paging control, so the user can go back to page 1.
- [The `type` URL value no longer exists] → The feed returns no items. The select shows "Vše" because the value is not among its options, so the user can clear it.
- [The user marks all read, or opens notifications, while "Jen nepřečtené" is on] → Those notifications leave the list after the refetch, and the list may become empty. This is the expected outcome of the filter, and the empty state says so.

## Glossary

| Term | Meaning |
|---|---|
| Notification type catalogue | The list of notification types known to the system, with their display labels, used to offer the type filter. |
