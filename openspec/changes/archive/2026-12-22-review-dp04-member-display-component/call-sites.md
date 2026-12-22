# Call sites rendering a member name

Paths are relative to `frontend/src`. Line numbers are from the state after tasks 1 and 2.

Input: **data** = names already in the resource (pass `member`, no request); **link** = loaded through the member link.
Render: **JSX** = `MemberDisplay`; **string** = `formatPersonName`.
Every missing name ends up as "—" unless noted.

## In scope

| Site | Current format / missing name | Clickable today | Input | Render | Slice |
|------|-------------------------------|-----------------|-------|--------|-------|
| `pages/events/EventDetailPage.tsx:75` coordinators | `First Last` / "—" | icon button next to the name (`:77`), shown once loaded | link | JSX, `linkToDetail`; icon removed | 3.1 |
| `pages/events/EventsPage.tsx:86` `CoordinatorName` (+N badge stays outside) | `First Last` / empty while loading | `<button>`, stops propagation | link | JSX, `linkToDetail` | 3.1 |
| `components/events/EventTransportTab.tsx:36` driver `:51`, passengers `:86`, bus `:117`, unplaced `:183` | `First Last` / "—" | no | link | JSX | 3.1 |
| `components/events/EventAccommodationTab.tsx:18` (dp01) | `First Last` / "—" | no | link | JSX | 3.1 |
| `components/events/TransportChoiceValue.tsx:37` driver ("auto: …"; also used by `OwnRegistrationColumn`, `EventRegistrationDialog`, `RegistrationManagementPage`) | `First Last` / "—" | no | link | JSX | 3.1 |
| `pages/events/RegistrationManagementPage.tsx:299,301` name cells | separate columns, raw value / empty | no | data | JSX `firstName`, `lastName` (see question 3) | 3.1 |
| `pages/events/RegistrationManagementPage.tsx:105,282` checkbox `aria-label` | `First Last` | no | data | string | 3.1 |
| `hooks/useRegistrationDialogData.ts:73` → `EventRegistrationDialog.tsx:131` title, `:350` read-only row | `First Last` / "" hides title suffix and row | no | data | string (see question 1) | 3.1 |
| `pages/events/TransportListPage.tsx:54,56` | separate columns, raw / empty | no | data | `firstName`, `lastName` (question 3) | 3.1 |
| `pages/events/AccommodationListPage.tsx:74,75` | same | no | data | same | 3.1 |
| `pages/events/RegisteredListPage.tsx:78,79` | same | no | data | same | 3.1 |
| `pages/events/RollCallPage.tsx:43,44` | same | no | data | same | 3.1 |
| `pages/events/RollCallPage.tsx:23` checkbox `aria-label` | `First Last` / "" | no | data | string | 3.1 |
| `components/legal-guardians/LegalGuardiansSection.tsx:64` | `First Last` / **userId** | `<button>` when `_links.member` or `_links.legalGuardian`, else text | data + link | JSX, `linkToDetail` | 3.2 |
| `pages/legal-guardians/LegalGuardianDetailPage.tsx:29` `h1` | `First Last` | no | data | JSX or string | 3.2 |
| `pages/legal-guardian-groups/LegalGuardianGroupsPage.tsx:13` comma-joined column | `First Last` / empty names dropped | no (row is clickable) | data | string, keep dropping empty names | 3.2 |
| `pages/legal-guardian-groups/LegalGuardianGroupDetailPage.tsx:45` minors | `First Last (REG)` | router `<Link>` | data + link | JSX `fullNameWithRegNumber`, `linkToDetail` | 3.2 |
| `pages/members/MemberDetailPage.tsx:251` `h1` | `First Last` | no | data | JSX or string | 3.2 |
| `pages/members/MemberDetailPage.tsx:433` `PermissionsDialog` title | `First Last` (+ ` – REG` added by dialog) | no | data | string | 3.2 |
| `pages/members/MembersPage.tsx:174` `PermissionsDialog` title | same | no | data | string (already uses formatter) | 3.2, done |
| `pages/members/useMembershipSuspension.tsx:27` → `SuspensionWarningDialog` guardian name | `First Last` | no | data | string (already uses formatter) | 3.2, done |
| `pages/members/SuspensionWarningDialog.tsx:199` minors | `First Last` | no | data | string (already uses formatter) | 3.2, done |
| `components/groups/GroupMembersTable.tsx:63,66` (used by the three group detail pages) | known `memberName` string, else `First Last (REG)` / "- -" | `<Link>` only with `linkMembers` (legal guardian group) | data or link | JSX | 3.3 |
| `components/groups/MemberRowWithRemove.tsx:22,25` | known string, else `First Last (REG)` / "- -", **memberId** without a link | no | data or link | JSX | 3.3 |
| `pages/groups/GroupDetailPage.tsx:211` owners, `:308` members | `First Last` (no REG); loads by link without a name | no | data, link fallback | via the two components above | 3.3 |
| `pages/groups/GroupDetailPage.tsx:242` pending invitations | `First Last` / **invitationId** | no | data | JSX or string (question 6) | 3.3 |
| `pages/training-groups/TrainingGroupDetailPage.tsx:163` trainers | `First Last (REG)` | no | link | via `MemberRowWithRemove` | 3.3 |
| `pages/training-groups/TrainingGroupDetailPage.tsx:210` trainees | `First Last` / "" | no | data | via `GroupMembersTable` | 3.3 |
| `pages/membership-fees/MembershipFeeGroupDetailPage.tsx:197` | `First Last` / **memberId** unless both names | no | data | JSX (registration number stays in its own column) | 3.3 |
| `components/finance/TransactionsTable.tsx:42` recorded-by | `First Last` / "—" (also without link or on 404) | no | link | JSX | 3.4 |
| `pages/finances/AccountOwnerHeader.tsx:17` | `First Last (REG)` / "- -" | no | link (`accountOwner` subresource) | JSX `fullNameWithRegNumber` | 3.4 |
| `components/finance/FinanceTransactionDialog.tsx:143` header | `First Last`, ` · REG` appended; line hidden without names | no | data | string (question 7) | 3.4 |
| `pages/notifications/SettingsPage.tsx:27` → `NotificationPreferencesTable` heading | `First Last` | no | data | string | 3.4 |

`MembersPage` and `AttendanceOverviewPage` have no other name rendering besides what is listed here or below
(`AttendanceOverviewPage` has none in scope).

## Out of scope

| Site | Reason |
|------|--------|
| `MembersPage`, `AttendanceOverviewPage`, `EventDetailPage.tsx:186-204` (`RegistrationsTable`) name columns | plain sortable column-key columns (proposal, D4) |
| Dropdowns, pickers, `HalFormsMemberId` (incl. read-only mode showing the option prompt), coordinator filter in `EventsFilterBar` | input fields, server-provided prompts |
| `pages/Layout.tsx:150` | current user from authentication |
| `pages/members/SuspensionWarningDialog.tsx:229` `dependent.memberName` | server display string |
| `pages/events/TransportListPage.tsx:31` `driverName` section title | server display string (question 2) |
| `pages/groups/GroupsPage.tsx:58,63` `invitedByName`, `owners` | server display strings (question 2) |
| `pages/members/DisplayContactText.tsx` `guardianName` tooltip | server display string (question 2) |
| `pages/sync/SyncOverviewPage.tsx` `entityLabel`, account switcher link titles | server labels, not necessarily members (question 2) |
| `pages/members/MemberDetailPage.tsx:122,123` first/last name rows | single field values of the member form |
| `pages/events/RegistrationManagementPage.tsx:110` search text | matching, not display (also needs "Last First") |

## Open questions

1. `useRegistrationDialogData` is missing from task 3.1. Its empty string hides the title suffix and the read-only
   row, so it needs a `hasPersonName` guard to stay that way.
2. The proposal names only `dependent.memberName` as a server display string. The table above assumes the same for
   `driverName`, `invitedByName`, `owners`, `guardianName` and `entityLabel`.
3. Separate first/last cells (printable lists, registration management): `MemberDisplay` wraps the text in a
   `text-text-primary` span, which overrides the `print:text-black` of the table (visible when printing from dark
   mode). Use `formatPersonName` there, or let the component inherit the colour.
4. `EventsPage` coordinator shows nothing while loading; `MemberDisplay` shows "—".
5. Partial names: `MemberName` shows "—" and the fee group page shows the member id unless both names exist, `MemberNameWithRegNumber`
   shows "- Last"; the formatter shows the part that exists.
6. The proposal lists member id and user id among the fallbacks to unify, not the invitation id. With "—" several
   nameless invitations cannot be told apart.
7. `FinanceTransactionDialog` hides the name line when the member has no name; the formatter would show "—".

## Decisions on the open questions

1. Added to task 3.1; the title suffix and the row stay hidden without a name.
2. Confirmed: server display strings are out of scope.
3. Separate first/last cells use `formatPersonName` (string), so the table keeps control of the colour.
4. "—" while loading is accepted, as every other link-loaded name already behaves.
5. Partial names show the part that exists.
6. The invitation id stays as the fallback.
7. The name line stays hidden without a name.

## Notes for the slices

- No E2E step uses the coordinator icon button; only `frontend/e2e/steps/legal-guardians.steps.ts:19` needs an update.
- With a `link` only, `MemberDisplay` renders the detail link after the member has loaded, not on 403/404.
- `linkToDetail` styling: `text-primary hover:text-primary-light hover:underline` (today's `EventsPage` style).
