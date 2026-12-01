# Design

## Context

`refine-notification-feed` (archived) built the feed page like this:

- `NotificationFeedPage` expands the templated root link `notificationFeed{?type,unread}` with `page`, `size`, `type` and `unread` taken from the URL (`useUrlFilters`).
- It loads that one feed page through `HalRouteProvider` with `keepPreviousData`, so the old cards stay on screen while the next request runs.
- The shared table `Pagination` control sits below the cards.
- `getNotificationFeed` is a paged HAL collection: `page`, `size` (default 20, spec `maximum: 100`), the `page` metadata with `totalElements`, and `first`/`prev`/`next`/`last` links.

See proposal.md for why the control changes.

## Goals / Non-Goals

**Goals:**
- Replace the table paging control with "Načíst další" and a "Zobrazeno X z Y" count.
- Keep the number of shown notifications in the URL, so reload and back navigation restore it (spec "Notification Feed Loads More Notifications").
- Keep the existing filters, the URL handling of filters, and the request pipeline.

**Non-Goals:**
- Infinite scroll, which loads automatically while scrolling.
- Restoring the scroll position after back navigation or reload.
- Changes to the bell, the unread count or "Označit vše jako přečtené".

## Decisions

### D1: One request returns all shown notifications

The URL holds `count`, the number of shown notifications. It defaults to 20 and is always a multiple of 20. The page requests the feed with `page=0&size=<count>`. "Načíst další" raises `count` by 20, and the page requests the larger first page again.

- **Why:**
  - The page keeps today's pipeline: one request through `HalRouteProvider`, with `keepPreviousData` keeping the shown cards on screen while the larger page loads.
  - Reload and back navigation need no special handling. `count` in the URL gives exactly one request that returns the same notifications.
  - Mark-read and mark-all-read keep refreshing the one cached feed query, so a read notification updates in place and the unread filter keeps working.
- **Cost:** each click loads the already shown notifications again. With at most a few hundred short notifications per member within the 90-day retention, this is negligible.
- **Alternative considered:** an infinite query that follows the `next` link and appends pages.
  - It loads only the new batch per click, but it needs a new infinite-query mechanism next to `HalRouteProvider` and its own refresh after mark-read.
  - Restoring `count` from the URL would also take several sequential requests, or a first page of a different size that breaks the batch alignment of the following `next` links.
  - Rejected under KISS.

```mermaid
sequenceDiagram
    participant U as User
    participant P as Feed page
    participant A as API
    U->>P: open /notifications
    P->>A: GET feed?page=0&size=20
    A-->>P: 20 items, totalElements 45
    U->>P: click Načíst další
    P->>P: URL count=40
    P->>A: GET feed?page=0&size=40
    A-->>P: 40 items (previous cards stay visible meanwhile)
```

### D2: The feed accepts larger pages

The spec `maximum` of `size` on `getNotificationFeed` rises from 100 to 500. The page caps `count` at 500 and offers no "Načíst další" beyond it.

- 500 is far above what a member collects in 90 days at the club's volumes, so the cap is not reached in practice.
- The spec `maximum` alone is not enforced: the generated interface carries no validation, so the old limit of 100 was documentation only. The feed endpoint therefore rejects `size` above 500 with 400, which protects the API from unbounded page sizes.
- No other endpoint changes.

### D3: The count and the button come from the response

- The count text is "Zobrazeno {shown} z {totalElements}", where `shown` is the number of items in the response.
- "Načíst další" is shown while `shown < totalElements` and `count < 500`.
- The text and the button are hidden when the list is empty, where the existing empty-state texts apply.
- A `count` value in the URL that is not a positive multiple of 20 falls back to the nearest valid value. A missing or invalid value means 20.
- Changing a filter removes `count` from the URL, so the list starts again with the 20 newest matching notifications.
- The `page` and `size` URL parameters introduced by `refine-notification-feed` are no longer read. An old bookmark with them shows the first 20.

### D4: Frontend pieces removed

- The table `Pagination` control, the page-size select and the label "Notifikací na stránku:" are removed from the feed page.
- The shared `Pagination` component itself stays, because it is used by the tables.

## API

| Endpoint | Change |
|---|---|
| `GET /api/notifications/feed` (`getNotificationFeed`) | The maximum of the `size` query parameter rises from 100 to 500 and is enforced: a larger `size` gives 400. Parameters, response, links and templates are otherwise unchanged. |

## Domain changes

None.

## Risks / Trade-offs

- [A member reaches 500 notifications within the retention] → "Načíst další" disappears at 500 and older notifications cannot be shown. Raise the maximum if it ever happens.
- [Clicking "Načíst další" quickly several times] → Each click raises `count` from the value currently in the URL. The newest request wins, and `keepPreviousData` keeps the list stable meanwhile.
- [A notification arrives between two clicks] → The larger first page shifts by one item. The list stays newest first and has no gaps, because every request starts again from the newest notification.

## Glossary

| Term | Meaning |
|---|---|
| Shown count | How many of the user's matching notifications the feed page currently lists. It is kept in the page address. |
