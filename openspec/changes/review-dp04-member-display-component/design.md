## Context

Existing building blocks: `components/members/formatPersonName.ts` (joins first and last name), `MemberName` / `MemberNameWithRegNumber` (read the member from `HalRouteContext`, so callers wrap them in `HalRouteProvider routeLink`), `GroupMembersTable` (known name or link, optional router `<Link>`), `MemberRowWithRemove`, and the hand-made clickable names listed in the proposal. `HalRouteProvider` caches (5 min `staleTime`, deduplication), so loading per row is acceptable.

## Decisions

### D1 — One component, two input shapes

`MemberDisplay` takes `member?` (known data: no request) or `link?` (HAL link: loads via `HalRouteProvider` and the existing hook). A place that already has the data must pass it; the refactor never switches such a place to loading through a link (avoids a request per row and "—" for users who may not read the member). The input is a member link or member data; a non-member legal guardian (`_links.legalGuardian`) passes the same data shape.

### D2 — One formatter

`formatPersonName` gets the variants (`firstName`, `lastName`, `fullName`, `fullNameWithRegNumber`, `regNumber`) and the "—" fallback; the component and every string-only place use it. Components are not forced into string props; string places stay strings.

### D3 — Link element

`linkToDetail` renders a router `<Link>` to the path of the member link (as `GroupMembersTable` does), with `onClick` stopping propagation. Styling is one shared class. When no link is available the name is plain text.

### D4 — Table columns

Sortable plain-field columns rendered by the table from the column key stay as they are (a `dataRender` with the component would add code without benefit). Columns that compose a name by hand (e.g. coordinator, driver, recorded-by) use the component.

### D5 — Rollout in module slices

Slices: events, members and legal guardians, groups/training groups/fees/attendance, finance/notifications; each slice is committable on its own, and the old components are deleted in the last slice.

## Risks / Trade-offs

- [Visible cosmetic changes (links instead of buttons, icon removed, "—" fallback)] → accepted by the product owner; listed in the proposal; E2E steps updated.
- [Collision with dp01/dp02 in the same files] → implement after them; inventory in task 1.1 includes the components they add.
- [A request per row where a link is used] → fine for the expected load; known-data input avoids it where the data exists.
