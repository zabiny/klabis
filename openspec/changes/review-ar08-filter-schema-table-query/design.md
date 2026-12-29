## Context

### How a filtered list request is built today

1. `HalRouteProvider` fetches the page resource from the browser location, query included (`contexts/HalRouteContext.tsx:24`, `createPath(location)`). The backend echoes every request parameter into the self link. This comes from the design of the archived change `review-dp06-list-filter-no-reload`, D2.
2. While a filter change reloads the page resource, the previous data is kept, so the self link is **stale** for that moment. For this reason `HalEmbeddedTable` replaces the self link's query completely with `extraParams` whenever they are given (`components/HalNavigator2/HalEmbeddedTable.tsx:102-115`: `url.search = ''` plus the comment "The self link may still carry the previous filter while the page resource reloads"). That was introduced in commit 3083049.
3. Each page therefore holds its own translation from URL filter values to request parameters.

### Evidence check

| Claim | Verified? | Where |
|---|---|---|
| HalEmbeddedTable discards the self link query and rebuilds it from `extraParams` | **Holds**, but only when `extraParams` is given. Tables without it still use the full self href | `HalEmbeddedTable.tsx:102-115` |
| `useEventsFilterState` lists 11 params 4× | **Mostly holds.** 11 in the schema (l.29-42), 9 destructured (l.54), 7 in `filterValue` (l.56-64), 7 in `handleFilterChange` (l.66-76), 11 in `extraParams` plus 11 in its deps array (l.80-94). The four link-only params appear 4×; bar-managed params up to 6× | `pages/events/useEventsFilterState.ts` |
| Commit 3083049 had to add pass-through for `status/organizer/deadlineWithin/notRegisteredBy`; the bug lived in a caller | **Holds.** The diff adds them to the schema, the destructure, `extraParams` and its deps. The archived design D2 says: "until now they reached the table only through the self link" | `git show 3083049 -- frontend/src/pages/events/useEventsFilterState.ts` |
| 4 pages have 4 different `toQuery` implementations | **Holds**: `pages/members/membersQuery.ts:5` (always `status`, `q` ≥ 2), `pages/sync/syncAttemptsQuery.ts:11` (skips empty values, `dateFrom/dateTo` → `from/to` instants), `pages/finances/MemberAccountManagePage.tsx:37-40` (inline: drops `''` values), `useEventsFilterState.ts:80-94` (dates derived from year + time window, `q` ≥ 2). `TransactionsTable.tsx:75-83` is a fifth href builder (merges with `set` instead of replacing) | as listed |
| Commit eb19986 ("Doporučeno pro" filter) shows how many places a filter change touches | **Does not hold.** eb19986 only renamed a label and removed the year default (1 line in `useEventsFilterState.ts`, plus labels and tests). It is no evidence of shotgun surgery. The real example is 3083049 | `git show --stat eb19986` |
| `useHalTableQuery` resets the page when the href changes | **Holds** (`hooks/useHalTableQuery.ts:30-35`). This is the reason any new query must stay value-stable | |
| `MembersPage` l.68-74, `SyncOverviewPage` l.85-93 | **Hold**; both cast `values as <FilterValue>` | |
| Fulltext minimum length duplicated | **Holds**: `membersQuery.ts:3` (`MIN_SEARCH_LENGTH = 2`) and `useEventsFilterState.ts:84` (`q.length >= 2`). It is not in any spec; it is a frontend rule only | |

Links into a list are hand-written paths, for example `components/dashboard/UpcomingDeadlinesWidget.tsx:13` (`/events?status=ACTIVE&deadlineWithin=P7D&notRegisteredBy=me`). The list page must accept every parameter such a link sets.

## Goals / Non-Goals

**Goals:**
- The filter schema is the single place that decides which URL parameters a list reads and which request parameters its table sends (locality).
- One implementation of "URL values → request query → table href" (leverage: four pages and two tables share it).
- Keep the 3083049 behaviour: the request query comes from the current URL state, not from the possibly stale self link. Rows and page content stay while the next request loads. Typed text stays. The page goes back to 0 when the filter changes.

**Non-Goals:**
- No change of URLs, request parameters, defaults or filter-bar components.
- No backend change. The backend does not learn the UI-only parameters `when`/`year` (see Alternative B).
- `NotificationFeedPage` (URL filter without a table) and `CalendarPage` (link-driven months) are left alone.
- No fix for the double request (page resource plus table both fetch the list). It is acceptable at our load, as recorded in dp06 "Risks".
- No reshaping of `EventsFilterValue` (see open question 3).

## Decisions

### D1 — The list filter module: `useListFilter`

```ts
// hooks/useListFilter.ts
type ListFieldDef =
    | {type: 'string';   param?: string; default?: string;  send?: false}
    | {type: 'boolean';  param?: string; default?: boolean; trueValue?: string; send?: false}
    | {type: 'string[]'; param?: string; send?: false}
    | {type: 'search';   param?: string};                 // sent only from MIN_SEARCH_LENGTH (2) characters

export interface ListFilterSchema<F extends Record<string, ListFieldDef>> {
    fields: F;
    /** Request parameters derived from several fields; `undefined` values are skipped. */
    derive?: (values: ListFilterValues<F>) => Record<string, string | string[] | undefined>;
}

/** Request query of a list. Value-stable: equal filters give an equal `key`. */
export interface ListQuery {
    readonly key: string;                 // canonical serialised query, e.g. "q=nov&status=ACTIVE"
    readonly params: URLSearchParams;     // copy, read-only by convention
}

export function toListQuery<F>(schema: ListFilterSchema<F>, values: ListFilterValues<F>): ListQuery;  // pure

export function useListFilter<const F>(schema: ListFilterSchema<F>): {
    values: ListFilterValues<F>;
    setValues: (next: Partial<ListFilterValues<F>>) => void;
    query: ListQuery;
    isFiltered: boolean;                  // query differs from the query of the defaults (sync "emptyFiltered")
};
```

**Sending rule (the default for every field without `send: false`).** A field is sent under its URL parameter exactly as `useUrlFilters` writes it to the URL. A string is sent when it is non-empty or has a default (members `status` is always sent). A boolean is sent as `trueValue` or `'true'` when it is not its default. A `string[]` is sent as multiple values. Then `derive` adds its parameters. With this rule, the current behaviour of every page is reproduced:

- **members:** `{status: string default ACTIVE, q: search, incomplete: boolean}`. No `derive`.
- **sync attempts:** `{entityType, outcome: string, includeUnchanged: boolean, dateFrom/dateTo: string send:false}` plus `derive` → `from`/`to` (`startOfLocalDayInstant`). Invalid dates give `undefined`.
- **finance:** `{type, occurredAtFrom, occurredAtTo: string}`. No `derive`.
- **events:** `{year, when: send:false; q: search; registeredByMe: boolean→registeredBy=me; eventTypeIds: string[]→eventTypeId; coordinator, tag, status, organizer, deadlineWithin, notRegisteredBy: string}` plus `derive` → `dateFrom`/`dateTo` from `combineYearAndTimeWindowToDateParams` (closure over `useTodayIso()`). A parameter that a link sets becomes **one schema line**.

**Invariants.** `query.key` is canonical: parameters are sorted, and multi-values keep their order. It changes only when the sent values change, so `useHalTableQuery`'s reset on href change fires exactly on a filter change. `setValues` ignores keys that are not in the schema (as it does today).

**Error modes.** None at runtime. A field name that is not in the schema is a TypeScript error (`const` generic). Malformed URL values fall back to the default (as `useUrlFilters` does today).

**Who calls it.** The four list pages. `useUrlFilters` remains the inner URL layer: `useListFilter` = `useUrlFilters(fields)` + `toListQuery`. The serialisation helpers are shared, so "how a field is written to the URL" and "how it is sent" cannot drift apart.

### D2 — Tables take a `ListQuery`; one href helper

```ts
// api/hateoas.ts
/** The href's path with exactly the given query; the href's own query is dropped. */
export function withQuery(href: string, query: ListQuery): string;
```

- `HalEmbeddedTable`: `query?: ListQuery` replaces `extraParams?: Record<string, string | string[]>`. Without `query`, the self href is used unchanged (as today). With `query`, it is `withQuery(selfHref, query)`, the same rule as today.
- `TransactionsTable`: `query?: ListQuery`. It replaces instead of merging. That is equivalent, because the `transactions` link (`/api/members/{id}/account/transactions`) has no query. This is checked by the existing `TransactionHistory.test.tsx`.

**What moves behind the seam:** fulltext threshold, empty/default skipping, multi-value encoding, param renames, derived dates, href building.
**Deletion test:** `membersQuery.ts` (+ test), the `toQuery` of `syncAttemptsQuery.ts` (+ test; the type moves into the schema), the inline `Object.fromEntries` in `MemberAccountManagePage.tsx:37-40`, the `extraParams` block and deps in `useEventsFilterState.ts:80-94`, the param loop in `HalEmbeddedTable.tsx:102-115` and in `TransactionsTable.tsx:75-83`, the `values as …` casts, and `Object.keys(extraParams).length` in `SyncOverviewPage`. About 70 lines of page code go; about 60 lines of module code come in. The gain is locality, not size.

**Dependency category:** in-process. `toListQuery` is a pure function, tested without a router. `useListFilter` is tested with `MemoryRouter`, as `useUrlFilters.test.tsx` does today. No adapters are needed.

### D3 — The table still does not read the router

`HalEmbeddedTable` keeps getting its query from the caller, not from `useLocation()`. It also renders inside `HalSubresourceProvider` contexts (`EventRegistrationsTable`, transactions), where the location query belongs to a different resource.

## Alternatives considered

### A — Pass the route query through (default allow-list instead of a declared schema)

The table query is the *current* location query (the fresh version of what the self link will echo), minus UI-only parameters (`when`, `year`, `tab`, `sort`, `page`), plus derived ones. Any parameter a link sets reaches the backend without the page knowing about it. This is the closest thing to "follow the self link" that stays correct while the page resource reloads.

*Rejected (recommended against, but open, see Q1).* It works only for pages whose route resource **is** the list. It needs an exclude list per page, which is the same restatement problem turned around, and leaks become silent: `tab=attempts`, and the 1-character `q` that today is deliberately not sent. A typo'd parameter on a link is forwarded without notice. Today's bug class (a link sets a parameter the page does not declare) is instead covered by D1 plus a contract test (see Testing), which keeps the parameter list readable in one place.

### B — Truly follow the self link (backend understands the filter)

Drop client-side query building. The table waits for the reloaded page resource and uses its self link. The backend accepts `when`/`year`, computes the dates and echoes only API parameters.

*Rejected.* It brings back the stale or serial loading that 3083049 fixed: the table waits a full page-resource round trip after each keystroke. It also moves "today"-relative time-window semantics to the backend, which is an OpenAPI change (spec-driven) for no user gain. KISS.

## Testing

Replace, don't layer:

- **New** `hooks/useListFilter.test.tsx` plus `toListQuery` cases: search threshold, default-valued string always sent, boolean `trueValue`, multi-value order, `send: false`, `derive` skipping `undefined`, key stability for equal values, `isFiltered`. URL read/write cases move from `useUrlFilters.test.tsx` only where they now duplicate. `useUrlFilters.test.tsx` keeps the URL-layer cases.
- **Delete** `pages/members/membersQuery.test.ts` (3 cases → schema test in `MembersPage` filter schema or the cases above) and `pages/sync/syncAttemptsQuery.test.ts` (4 cases → one `derive` test file next to the sync schema; the date conversion stays tested).
- **Rewrite mechanically** `pages/events/useEventsFilterState.test.ts` (39 cases): `extraParams.x` → `query.params.get('x')`. No cases are dropped; the date math stays covered in `components/events/eventsFilterUtils.test.ts`.
- **Shrink** `components/HalNavigator2/HalEmbeddedTable.test.tsx`: the 4 `extraParams` cases (relative href, multi-value, absolute href, empty query) become 2 `withQuery` unit tests plus 1 table test that "query replaces the self query".
- **Keep unchanged** as the behaviour guard: `pages/events/eventsTableRequests.test.tsx` (the 3083049 scenario), `hooks/useHalTableQuery.test.tsx` (page reset), `MemberAccountManagePage.test.tsx`, `TransactionHistory.test.tsx`, `SyncOverviewPage.test.tsx`, `MembersPage.test.tsx`.
- **New contract test:** every parameter of `SHOW_ALL_DEADLINES_PATH` (dashboard) is a field of the events list filter schema, and is sent. This is the direct regression test for the 3083049 bug class.

## Migration / slicing

Each phase is committable with green tests:

1. `useListFilter` + `toListQuery` + `withQuery`, and `HalEmbeddedTable` accepts `query` (keeps `extraParams` for now). Members page migrated; `membersQuery.ts` deleted.
2. Sync attempts tab migrated (schema plus `derive`); `toQuery` deleted.
3. Finance: `TransactionsTable` `query` prop; inline filter in `MemberAccountManagePage` deleted.
4. Events: `useEventsFilterState` on `useListFilter`; `extraParams` block deleted; dashboard contract test added.
5. Remove `extraParams` from `HalEmbeddedTable`; update `hal-navigator-patterns/references/component-api.md` and the skill's `HalEmbeddedTable` description.

## Risks / Trade-offs

- [`query.key` not stable → page reset on every render] → covered by the key-stability test and the existing `useHalTableQuery` page-reset test.
- [A sending rule that is subtly different from today's per-page code, for example the finance `''` handling or the members `status` default] → per-page phases, each with the existing page tests unchanged.
- [The module looks heavier than four 10-line functions] → the gain is one place for the rules that were already duplicated (search threshold, link pass-through) and that already produced one bug.

### Open questions for the user

1. **Declared schema (D1) or pass-through of the route query (Alternative A)?** With D1, a new link parameter still needs one schema line, and the contract test catches a missing one. With A, it needs no line, but UI parameters leak and typos are silent.
2. **Link-only filters on the events list** (`status`, `deadlineWithin`, `notRegisteredBy`, `organizer`) are invisible in the filter bar and stay while the user changes other filters. The bar cannot clear them. Keep that as is (this change preserves it), or open a separate spec-driven change (a chip that shows and clears them)?
3. **`EventsFilterValue` adapter.** `filterValue`/`handleFilterChange` (7 params each) still translate the schema values (`year: string`, `when`) to the filter bar's shape (`selectedYear: number|null`, `timeWindow`). Make the bar consume the schema values directly (touches `EventsFilterBar` and its tests), or leave the adapter (recommended, smaller)?
4. **Should `search` trim?** Today `q` is sent untrimmed when it is ≥ 2 characters (`"  "` is sent). Keeping that is behaviour-preserving. Trimming would be a tiny behaviour change; the backend already trims `q` and treats blank as no filter (`MemberFilter.java:22`, `EventFilter.java:53`).
5. Is `NotificationFeedPage` worth moving to `useListFilter` too (no table, but the same URL layer), or keep it on bare `useUrlFilters`?

## Proposed glossary terms

- **List filter**: the filter state of a list page. It is kept in the page URL and alone decides the query of the list's table request. _Avoid:_ extra params, toQuery, filter params.

(Frontend-technical. Propose adding it only if `GLOSSARY.md` takes technical terms; otherwise record it in the `hal-navigator-patterns` skill.)

## Relationships

- **review-ar02-registration-write-and-transport-mode**: also edits `pages/events/EventsPage.tsx` (row registration actions). There is no design conflict, only a possible merge conflict in the same file. Either order works.
- **review-ar07-edit-in-place-module**, **review-ar03-server-field-errors-single-path**: different frontend modules; independent.
- Backend changes (ar01, ar04, ar05, ar06, ar09): independent. This change needs no API change.
