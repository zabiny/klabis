# Proposal

## Why

The "Notifikace" page shows only the newest 20 notifications, so older ones cannot be reached even though they stay for 90 days. As notification types are added, the user also needs to narrow the list to one kind. The page also looks different from the other list pages: the settings entry is a plain text link and the header does not follow the shared layout.

## What Changes

- The "Notifikace" page gets paging. Below the list the user can move between pages and choose how many notifications a page shows, using the same paging control as the other lists.
- A filter by notification type is added above the list. "Vše" is the default, and one notification type can be picked from the types the system knows. The filter and the current page survive a page reload and the browser's back button.
- The page layout follows the other list pages:
  - the page heading is followed by a toolbar,
  - the settings entry becomes a button "Nastavení notifikací" next to "Označit vše jako přečtené",
  - the filter sits above the list, and the paging control sits below it.
- "Označit vše jako přečtené" keeps marking all of the user's notifications, whatever filter is selected.
- The feed API gets an optional notification-type filter parameter. The feed response also lists the notification types the filter can offer, with their labels.

```mermaid
flowchart TB
    H["Notifikace (heading)"] --> T["Toolbar: Nastavení notifikací · Označit vše jako přečtené"]
    T --> F["Filter: Typ notifikace (Vše / …)"]
    F --> L["List of notifications (one page)"]
    L --> P["Paging control"]
```

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `notifications`:
  - The feed requirement gains paging and a type filter.
  - The settings entry on the feed page becomes a button.

  These requirements are introduced by the change `introduce-notification-feed`, which must be archived before this change is archived.

## Impact

- **Frontend:** `frontend/src/pages/notifications/NotificationFeedPage.tsx` (layout, filter, paging), `labels.ts`, and the unit tests for the feed page.
- **API:** `docs/openapi/spec/notifications.yaml`, `getNotificationFeed`, which gains a `type` query parameter and a list of notification types in the response.
- **Backend:**
  - `NotificationController` (feed),
  - `NotificationFeedService` and `NotificationFilter`, which gain a filter by type,
  - the JDBC repository adapter.
- **E2E:** `frontend/e2e/features/notifications` scenarios for paging and filtering, plus the settings step, which now clicks a button instead of a link.
- **Dependency:** builds on the unarchived change `introduce-notification-feed` (PR #463).
