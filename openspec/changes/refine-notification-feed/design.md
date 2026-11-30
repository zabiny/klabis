# Design

## Context

The feed was introduced by `introduce-notification-feed`, whose design.md has the background:

- **API.** `GET /api/notifications/feed` (`getNotificationFeed`) is already a paged HAL collection: `page`, `size` (default 20, max 100), and `first`/`prev`/`next`/`last` links. It is always newest first.
- **Frontend.** The feed page ignores paging and shows only the first page.
- **Types.** Notification types and their labels are known to the backend registry. The frontend sees them only on the settings resource.

Other list pages share a layout:
- an `h1`, then a toolbar row with secondary action buttons,
- a filter bar above the list (events use a native select for the event type),
- the shared `Pagination` control below the list.

Filter values live in the URL through `useUrlFilters`.

## Goals / Non-Goals

**Goals:**
- Reach every notification within the 90-day retention.
- Filter by one notification type.
- Bring the feed page in line with the shared list-page layout.

**Non-Goals:**
- An "unread only" filter.
- Multi-type selection.
- Search.
- Infinite scroll.
- Changes to the bell or the unread count. The count stays global and ignores the filter.

## Decisions

### D1: The feed gains an optional `type` query parameter

`getNotificationFeed` accepts `type` (a notification type key). When it is present, only notifications of that type are returned. The paging links carry the parameter, and the count and the total refer to the filtered set.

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

### D3: Page, size and type live in the URL

The feed page reads and writes `type`, `page` and `size` through `useUrlFilters` and URL search params, and passes them to the feed request.

- Changing the type resets `page` to 0.
- Back navigation and reload therefore restore the view. This covers the spec scenario of returning from an opened notification.
- **Alternative considered:** component state. It loses the page on back navigation.

### D4: Reuse the shared layout pieces

The page layout follows the shared list-page pattern:

- `h1` "Notifikace".
- A toolbar row with secondary `Button`s:
  - "Nastavení notifikací" with the `Settings` icon. It navigates to the settings route and is shown only when the `notificationSettings` link is present.
  - "Označit vše jako přečtené".
- A filter bar with a labelled native select "Typ notifikace", in the style of the events filter. The first option is "Vše".
- The existing card list. The cards remain, because a notification is a title plus text, not table columns.
- The shared `Pagination` control from `KlabisTable`, driven by the feed's `page` metadata, with page sizes 10/20/50.
- The empty state says "no notifications" without a filter, and "no notifications of this type" with one.

"Označit vše jako přečtené" keeps calling `markAllNotificationsRead`, which marks every notification of the user regardless of the filter.

## API

| Endpoint | Change |
|---|---|
| `GET /api/notifications/feed?page&size&type` (`getNotificationFeed`) | New optional query parameter `type` (string, notification type key). Response unchanged except the new link `notificationTypes` → `getNotificationTypes`. The paging links keep `type`. |
| `GET /api/notifications/types` (`getNotificationTypes`) | New. Response: a HAL collection `_embedded.notificationTypes[]` of `{ type, label }` in display order, with link `self`. Requires authentication only. |

The existing links and templates of the feed (`self`, `first`/`prev`/`next`/`last`, `notificationSettings`, `markAllNotificationsRead`, item `markNotificationRead`) are unchanged.

## Domain changes

The only domain change is that `NotificationFilter` gains an optional type. No aggregate changes.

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
- [The change depends on `introduce-notification-feed`, which is still unarchived] → Archive that change first. This change's MODIFIED requirement targets the `notifications` spec created by it.

## Glossary

| Term | Meaning |
|---|---|
| Notification type catalogue | The list of notification types known to the system, with their display labels, used to offer the type filter. |
