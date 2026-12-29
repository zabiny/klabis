## Why

Every filtered list page states its filter twice: once as a URL filter schema for `useUrlFilters`, and once more in its own hand-written translation into the table request (`extraParams`). `HalEmbeddedTable` throws away the self link's query and rebuilds it only from `extraParams`, so a page must restate every request parameter. That is why commit 3083049 had to add four dashboard link parameters (`status`, `organizer`, `deadlineWithin`, `notRegisteredBy`) to `useEventsFilterState` in two more places. The bug was in a caller, not in the table. Four pages now hold four different `toQuery` implementations: members, sync attempts, finance transactions and events. The rule "fulltext only from 2 characters" exists in two of them. The filter schema should be the one place that decides the request query.

## What Changes

- Deepen `useUrlFilters` into a **list filter** module, `useListFilter(schema)`. Each field in the schema says how it reads from and writes to the URL, and also whether and how it goes into the request. The hook returns `{values, setValues, query, isFiltered}`. `query` is a value-stable `ListQuery`: same values give the same query key, so the page reset in `useHalTableQuery` keeps working. A pure function `toListQuery(schema, values)` sits behind it.
- Add a field type `search`, which is sent only from 2 characters. It replaces the two copies of `MIN_SEARCH_LENGTH`. Add `send: false` for fields that only feed derived parameters (events `year`/`when`, sync `dateFrom`/`dateTo`). Add a schema-level `derive(values)` for parameters built from several fields (`dateFrom`/`dateTo` from year and time window; `from`/`to` instants).
- `HalEmbeddedTable` takes `query?: ListQuery` in place of `extraParams`, with the same "replace the self link query" rule. `TransactionsTable` takes the same prop. Both build the href with one helper, `withQuery(href, query)`, in `api/hateoas.ts`.
- Move the four list pages to the module: `MembersPage`, `SyncOverviewPage` (attempts tab), `MemberAccountManagePage`, `useEventsFilterState`. Delete `membersQuery.ts`, the `toQuery` in `syncAttemptsQuery.ts`, the inline `Object.fromEntries` filter in `MemberAccountManagePage` and the `extraParams` block (11 params plus 11 deps) in `useEventsFilterState`.
- `useUrlFilters` stays as the URL-only layer underneath, because `NotificationFeedPage` has no table request.

**Fixes included:** none. The review found no behaviour bug in this area. Commit 3083049 already fixed the pass-through bug; this change removes the shape that allowed it.

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/events/spec.md`: "Filter state is preserved in the page URL", year and time-window scenarios, "Year And Time Window Filters Combine". The URL format and the request parameters stay byte-for-byte the same.
- `openspec/specs/members/spec.md`: member list filtering (status default, fulltext, AND semantics). Unchanged.
- `openspec/specs/data-synchronization/spec.md`: filtering sync attempts. Unchanged.
- `openspec/specs/member-accounts/spec.md`: "History Pagination, Sorting, and Filtering". Unchanged.
- `openspec/specs/dashboard/spec.md`: links from widgets into the events list (`/events?status=ACTIVE&deadlineWithin=P7D&notRegisteredBy=me`). The same parameters reach the table.

**Why no spec update is needed:** only the frontend code that turns URL filter state into the table request changes. URLs, request queries, defaults and the behaviour from 3083049 (page, rows and typed text kept while a filter changes) all stay the same. The existing `eventsTableRequests.test.tsx` and per-page tests guard this.

## Impact

- Frontend only: `hooks/useUrlFilters.ts` (+ new `hooks/useListFilter.ts`), `components/HalNavigator2/HalEmbeddedTable.tsx`, `components/finance/TransactionsTable.tsx`, `api/hateoas.ts`, `pages/members/*`, `pages/sync/*`, `pages/finances/MemberAccountManagePage.tsx`, `pages/events/useEventsFilterState.ts`, and their tests.
- `.claude/skills/hal-navigator-patterns/references/component-api.md`: the `extraParams` description is replaced by `query` (an implementation task, not part of this draft).
- No backend, OpenAPI or URL change.
