# Proposal

## Why

The "Notifikace" page shows notifications as cards, but its paging control is the one used under tables: page arrows, a page-size select and "Stránka 1 / 3". Under a list of cards it looks out of place, and stepping through pages hides the notifications the user has just read. A list of cards reads better when older items are appended below.

## What Changes

- The paging control under the feed is replaced by a button "Načíst další". It appends the next 20 older notifications below the ones already shown.
- Below the list the page states how many notifications are shown out of how many, for example "Zobrazeno 20 z 45". The button disappears once everything is shown.
- The page-size select and the page arrows are removed.
- The number of shown notifications is kept in the page address. Reloading the page or returning to it with the browser's back button shows the same notifications again.
- The filters "Typ notifikace" and "Jen nepřečtené" stay. Changing a filter shows the first 20 matching notifications again.

```mermaid
flowchart TB
    F["Filters: Typ notifikace · Jen nepřečtené"] --> L["Cards: notifications 1–20"]
    L --> C["Zobrazeno 20 z 45"]
    C --> B["Načíst další"]
    B -->|click| L2["Cards: notifications 1–40"]
```

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `notifications`:
  - "Notification Feed Is Paged" (page-by-page paging) is removed and replaced by the new requirement "Notification Feed Loads More Notifications".
  - "Notification Feed Filters By Type" and "Notification Feed Filters Unread Notifications": a filter change shows the first 20 matching notifications, instead of returning to the first page.

## Impact

- **Frontend:**
  - `frontend/src/pages/notifications/NotificationFeedPage.tsx`: the paging control is replaced by the button and the count.
  - `labels.ts` and the feed page unit tests.
- **API:** `docs/openapi/spec/notifications.yaml`. The maximum `size` of `getNotificationFeed` is raised so that one request can return every shown notification.
- **E2E:** `frontend/e2e/features/notification-feed.feature`. The scenario for older notifications moves from page arrows to "Načíst další", and the paging steps are updated.
- **Dependency:** builds on the archived change `refine-notification-feed` (PR #464).
