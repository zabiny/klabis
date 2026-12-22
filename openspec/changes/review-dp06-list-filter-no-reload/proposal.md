## Why

On the member list and the event list, typing into the fulltext filter reloads the whole page: the filter is unmounted and its state is reset, so the filter cannot be used (application review 2026-12-20). The filter of training group members works because it keeps its state locally and does not touch the URL.

Cause: filters live in the URL query. `HalRouteProvider` loads the page resource from the full URL including the query, so every filter change is a new query that starts in the loading state; `HalPageGate` then replaces the page with a skeleton and unmounts the filter bar. Fixing only that exposes three more problems on the same path (the search field overwrites typed text with the URL echo, the table builds its request from a stale self link, the table flashes "no results"), so they belong to this change.

## What Changes

- `HalRouteProvider` keeps the previous page data while only the query of the same path changes; a different path still shows the loading state. The rule is always on and replaces the `keepPreviousData` prop of the provider (used only by `NotificationFeedPage`).
- `HalEmbeddedTable` builds its request from the path of the self link plus the current filter parameters, not from the query of a possibly stale self link, so a filter change causes one table request with no leftover parameters.
- The table keeps its previous rows while the next ones load (same path), so it does not flash the empty-state message.
- `FulltextSearchInput` does not overwrite the field with its own echo from the URL (typed trailing space, deleting down to one character); an external reset still works.
- Applies to every page that keeps filters or state in the URL: members, events, notification feed, member accounts, sync overview, calendar (month and section toggles), event detail (`?tab=`) and table sorting.

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/members/spec.md` and `events/spec.md` (fulltext search scenarios, among them "Multi-word search"), `calendar-items`, `notifications`, `member-accounts`, `data-synchronization`.

**Why no spec update is needed:**
No requirement describes loading states, focus or text retention while filtering; the typed query must give the listed result, which today works only after a lost-text workaround. This is a defect fix in how the page is repainted. If the retention of text and focus should be guaranteed as a requirement, the change would have to be spec-driven.

## Impact

- Frontend only: `contexts/HalRouteContext.tsx`, `hooks/useAuthorizedFetch.ts`, `hooks/useHalTableQuery.ts`, `hooks/useHalCollection.ts`, `components/HalNavigator2/HalEmbeddedTable.tsx`, `components/UI/FulltextSearchInput.tsx`, `NotificationFeedPage` and its test.
- E2E: the retry in `frontend/e2e/steps/member-accounts.steps.ts` (`recordTransaction`) may be removed after the fix; `toPass` in `notificationsPages.ts` waits for asynchronous delivery and stays.
