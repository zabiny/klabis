## Why

The frontend renders member names in about 30 places, each its own way: `MemberName` and `MemberNameWithRegNumber` (plain text from `HalRouteContext`), template strings, hand-made clickable names (a `<button>` in `EventsPage`, plain text plus an icon button in `EventDetailPage`, a `<button>` in `LegalGuardiansSection`, a router `<Link>` in `GroupMembersTable`) and different fallbacks for a missing name ("—", "- -", member id, user id). The application review (2026-12-20) asked for one consistent way to show a member, so that making a name clickable somewhere later is a single prop.

## What Changes

- New component `MemberDisplay` in `frontend/src/components/members/`:
  - input: HAL link to the member (`HalResourceLinks`) **or** the already known data (`member?: {firstName, lastName, registrationNumber}`) so that places that have the data never trigger a request;
  - `variant`: `firstName` | `lastName` | `fullName` | `fullNameWithRegNumber` | `regNumber`;
  - `linkToDetail` (optional, default off): a real link (`<Link>`) to the member detail; it stops click propagation, so it works inside clickable table rows;
  - one fallback for a missing name: "—".
- The name text is built by one shared formatter (the existing `formatPersonName.ts`, extended with the variants); string-only places (dialog titles, `aria-label`, search text, `heading` props, comma-joined guardian names) use the formatter, JSX places use the component. The logic of `GroupMembersTable` and `MemberRowWithRemove` moves into the component instead of being re-invented.
- `MemberName` and `MemberNameWithRegNumber` are replaced and removed.
- Every place that displays a member name uses it, keeping each place's current text format and **clickable/non-clickable** status. Deliberate cosmetic unification (accepted by the product owner): every clickable name becomes a real link with the same styling; the icon button next to the coordinator name in `EventDetailPage` is replaced by clicking the name; the missing-name fallback is "—" everywhere.
- Out of scope: dropdowns, pickers, autocompletes and other input fields; the `Layout` user menu label (current user from authentication, not a HAL member); server-provided display strings (`SuspensionWarningDialog` `dependent.memberName`); table columns that are plain sortable fields (`firstName`/`lastName`/`registrationNumber` in `MembersPage`, `AttendanceOverviewPage`, `RegistrationsTable`) rendered by the table from the column key.
- Included, without links: printable list pages (`TransportListPage`, `AccommodationListPage`, `RegisteredListPage`, `RollCallPage`).
- The hover with contacts from the review is dropped; contacts stay on the member detail per existing rights.
- Order: implement after `review-dp01-event-detail-layout` and `review-dp02-registration-management`, which rebuild `EventDetailPage`, `EventTransportTab` and `RegistrationManagementPage` and add the accommodation tab with member names.

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/members/spec.md` — member list/detail show the same names; contact visibility ("Effective Contact Of A Member") untouched, the component never shows contacts.
- `openspec/specs/legal-guardians/spec.md` — guardian names stay clickable where they are today.
- `openspec/specs/events/spec.md` ("Get Event Detail": coordinators listed by full name, each a link to the member detail), `event-registrations/spec.md`, `event-carpooling/spec.md` — coordinator names remain links; registration, transport and driver names keep their text.
- `openspec/specs/user-groups/spec.md`, `member-accounts/spec.md`, `membership-fees/spec.md`, `attendance-overview/spec.md` — member names keep their format.

**Why no spec update is needed:**
No requirement states how a name looks, which element is used, or what is shown for a missing name; every requirement that mentions a link to the member detail is still satisfied. The unification is cosmetic (element type, styling, fallback text). Making a name clickable where it is not clickable today is a functional change and is not part of this change.

## Impact

- Frontend only: `components/members/` (new component, extended formatter, two components removed), about 30 call sites in `pages/` and `components/`.
- Tests: unit tests of call sites need selector updates where a `<button>` became a link; E2E `frontend/e2e/steps/legal-guardians.steps.ts:19` (`getByRole('button', …guardian)`) and steps relying on the coordinator icon button are updated to links.
- No backend or API change.
