## 1. Page keeps its content while the query changes

- [ ] 1.1 Write failing tests in a new test file with a real `HalRouteProvider`, `MemoryRouter`, `QueryClientProvider` and a mock only at `fetch` level (the second response stays pending): the page content and the filter input stay mounted and keep value and focus while the new query loads; navigating to another path while a filter request is pending shows the loading state, not the previous page's data; the same-path rule itself in `HalRouteContext.test.tsx`. Verify: tests fail.
- [ ] 1.2 Apply the same-path rule (D1) in `HalRouteProvider` and remove its `keepPreviousData` prop; update `NotificationFeedPage` and the assertion in `NotificationFeedPage.test.tsx:232`; drop the boolean option of `useAuthorizedQuery` if nothing else uses it. Verify: tests from 1.1 and `useAuthorizedFetch.test.ts` pass.

## 2. Table and search field

- [ ] 2.1 Write failing tests: after clearing the search or switching the event type no table request contains the old parameter or a union of values; the table does not show the empty-state message while the next rows load; typing "podzim " and pausing keeps the trailing space; deleting down to "n" keeps "n"; an external reset still clears the field (existing "external value prop sync" tests). Verify: tests fail.
- [ ] 2.2 Implement D2 in `HalEmbeddedTable`, D3 in `useHalTableQuery`/`useHalCollection` and D4 in `FulltextSearchInput`. Verify: tests from 2.1 pass; check that `TransactionsTable` is unaffected.

## 3. Other pages and verification

- [ ] 3.1 Check the remaining pages that keep state in the URL — `NotificationFeedPage`, `MemberAccountManagePage`, `SyncOverviewPage`, `CalendarPage` (month, section toggles), `EventDetailPage` (`?tab=`) and the sorting of tables with `tableId` — for dependence on the loading state. Verify: their tests pass; adjust only what breaks.
- [ ] 3.2 Remove the retry in `frontend/e2e/steps/member-accounts.steps.ts` (`recordTransaction`) if no longer needed. Verify: member list E2E features pass without it.
- [ ] 3.3 Run frontend tests (test-runner) and the member/event list E2E features. Verify: green.
- [ ] 3.4 Check on http://localhost:3000: type a multi-word text slowly into the member and event filter (focus, spaces and text stay, the list updates, no "no results" flash), delete the text, switch the event type, move through calendar months, sort a table. Verify: no flicker to a skeleton.
