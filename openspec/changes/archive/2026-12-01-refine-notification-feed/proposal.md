# Proposal

## Why

The "Notifikace" page shows only the newest 20 notifications, so older ones cannot be reached even though they stay for 90 days. As notification types are added, the user also needs to narrow the list to one kind or to what they have not read yet. The page also looks different from the other list pages: the settings entry is a plain text link and the header does not follow the shared layout.

## What Changes

- The "Notifikace" page gets paging. Below the list the user can move between pages and choose how many notifications a page shows, using the same paging control as the other lists.
- A filter by notification type is added above the list. "Vše" is the default, and one notification type can be picked from the types the system knows.
- A filter "Jen nepřečtené" is added next to it. It shows only unread notifications and can be combined with the type filter.
- Both filters and the current page survive a page reload and the browser's back button.
- The page layout follows the other list pages:
  - the page heading is followed by a toolbar,
  - the settings entry becomes a button "Nastavení notifikací" next to "Označit vše jako přečtené",
  - the filter sits above the list, and the paging control sits below it.
- "Označit vše jako přečtené" keeps marking all of the user's notifications, whatever filter is selected.
- The feed API gets optional notification-type and unread-only filter parameters. The feed response also links to the notification types the type filter can offer, with their labels.

```mermaid
flowchart TB
    H["Notifikace (heading)"] --> T["Toolbar: Nastavení notifikací · Označit vše jako přečtené"]
    T --> F["Filters: Typ notifikace (Vše / …) · Jen nepřečtené"]
    F --> L["List of notifications (one page)"]
    L --> P["Paging control"]
```

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `notifications`:
  - The feed gains paging, a type filter and an unread-only filter.
  - The settings entry on the feed page becomes a button.

  These requirements come from the archived change `introduce-notification-feed`.

## Impact

- **Frontend:** `frontend/src/pages/notifications/NotificationFeedPage.tsx` (layout, filter, paging), `labels.ts`, and the unit tests for the feed page.
- **API:** `docs/openapi/spec/notifications.yaml`, `getNotificationFeed`, which gains the `type` and `unread` query parameters and a link to the notification types.
- **Backend:**
  - `NotificationController` (feed),
  - `NotificationFeedService` and `NotificationFilter`, which gain a filter by type and pass the unread filter through,
  - the JDBC repository adapter.
- **E2E:** `frontend/e2e/features/notifications` scenarios for paging and filtering, plus the settings step, which now clicks a button instead of a link.
- **Dependency:** builds on the change `introduce-notification-feed` (PR #463), now archived.
