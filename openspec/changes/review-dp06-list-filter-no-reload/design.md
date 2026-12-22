## Context

`main.tsx` wraps the app in `HalRouteProvider` without `routeLink`; it reads `useLocation()` and fetches `pathname + search + hash` with `useAuthorizedQuery`. The query key contains the whole URL, so `?q=n` and `?q=no` are different queries. `HalPageGate` renders `Skeleton` while `isLoading`, which unmounts the page including its filter bar. The table fetches its rows with its own query (`useHalTableQuery` → `useHalCollection` → `useAuthorizedQuery`) from the page's self link plus `extraParams`; the backend puts all request parameters into the self link.

## Goals / Non-Goals

**Goals:**
- Typing in a list filter does not reload the page, unmount the filter or lose typed text and focus.
- One rule for every page that keeps state in the URL query.

**Non-Goals:**
- No change of filter semantics, URL format or backend.
- No redesign of the loading states of other (different path) navigation.

## Decisions

### D1 — Keep previous data only within the same path

`placeholderData` is a function that returns the previous data only if the path (without `?` and `#`, normalised the same way as the query key) of the previous query equals the current one. It must be a closure over the current path, not a stable function reference: TanStack reuses the previous placeholder for an identical function reference, so a stable function would show members data under `/events` when the user navigates while a filter request is still pending. The rule is always on in `HalRouteProvider` (a different `routeLink` is a different path) and replaces the provider's `keepPreviousData` prop; the boolean option of `useAuthorizedQuery` stays only if another caller needs it.

Rejected: unconditional keeping (shows another page's data); stripping the query from the page resource (the calendar content really depends on its query).

### D2 — Table request from the self path

When `extraParams` are given, `HalEmbeddedTable` takes the path of the self link without its query and appends the current `extraParams`; the href no longer depends on the age of the page resource, so a removed filter parameter does not linger and a changed multi-value parameter does not turn into a union. Callers with `extraParams`: `MembersPage`, `EventsPage`, `SyncOverviewPage`; `TransactionsTable` builds its own href and is checked, not changed.

The callers must therefore pass every URL parameter the list needs. `useEventsFilterState` also passes `status`, `organizer`, `deadlineWithin` and `notRegisteredBy`, which the filter bar does not manage but links into the page use (dashboard "show all deadlines"); until now they reached the table only through the self link.

### D3 — Table keeps the previous rows

Same-path rule as D1, applied through a new option of `useHalCollection`, so the table shows the last rows instead of the empty-state message while a filter request is pending.

### D4 — FulltextSearchInput

The field resynchronises from `value` only when `value` differs from the last value the field emitted itself (a ref). External resets (clear button, URL change from elsewhere) still update the field.

### D5 — Gate unchanged

With placeholder data the query reports `status: 'success'` and `isLoading: false`; `HalPageGate` needs no change.

## Risks / Trade-offs

- [Previous list visible for a moment after changing the filter] → expected UX; a subtle loading indicator is out of scope.
- [Calendar: `prev`/`next` links stay old until the new month loads, a quick double click moves one month] → acceptable for 10–20 concurrent users.
- [Calendar: those old links also carry the section flags from before a toggle] → `CalendarPage` lets the section flags in the URL override the flags of the link.
- [Different-path navigation while a filter request is pending] → covered by a test (D1).
- [Page and table both load, as before] → no change in request count.
