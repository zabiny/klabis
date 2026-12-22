## 1. Preparation

- [x] 1.1 Inventory every call site that renders a member name (`MemberName`, `MemberNameWithRegNumber`, `firstName`/`lastName` string composition, `navigateToResource`/`<Link>` on member links, incl. components added by dp01 and dp02) in `pages/` and `components/`; record per site: text format, clickable or not, known data vs link, string vs JSX, in/out of scope. Verify: `call-sites.md` added to this change.
- [x] 1.2 For sites where the current text or clickability is not asserted in a unit test, add the assertion before refactoring (only where the data source or the element changes). Verify: tests pass on the current code.

## 2. Formatter and component

- [x] 2.1 Write failing tests: `formatPersonName` variants and the "—" fallback; `MemberDisplay` with known data (no request), with a HAL link (loads), `linkToDetail` renders a link that navigates and does not trigger the row click, plain text without it. Verify: tests fail.
- [x] 2.2 Extend `formatPersonName`, implement `MemberDisplay` (moving the name/link logic of `GroupMembersTable` and `MemberRowWithRemove` into it). Verify: tests from 2.1 pass.

## 3. Call sites (one slice per commit)

- [x] 3.1 Events: `EventDetailPage` (coordinators: name link replaces the icon button), `EventsPage` (`CoordinatorName`), `EventTransportTab`, `TransportChoiceValue`, `RegistrationManagementPage`, `useRegistrationDialogData` (formatter), tabs added by dp01, printable `TransportListPage`, `AccommodationListPage`, `RegisteredListPage`, `RollCallPage` (no links). Verify: unit tests pass (selectors updated where button → link).
- [x] 3.2 Members and legal guardians: `MemberDetailPage`, `LegalGuardiansSection`, `LegalGuardianDetailPage`, `LegalGuardianGroup*Page` (minor names of `LegalGuardianGroupDetailPage` go through `GroupMembersTable` and move in 3.3), `MembersPage` (non-column places), `useMembershipSuspension`, `PermissionsDialog` titles (formatter). Update `frontend/e2e/steps/legal-guardians.steps.ts:19`. Verify: unit tests and the affected E2E steps pass.
- [x] 3.3 Groups, fees, attendance: `GroupMembersTable`, `MemberRowWithRemove`, `GroupDetailPage`, `TrainingGroupDetailPage`, `MembershipFeeGroupDetailPage`, `AttendanceOverviewPage` (non-column places). Verify: as 3.1.
- [x] 3.4 Finance and notifications: `TransactionsTable` (recorded-by), `AccountOwnerHeader`, `FinanceTransactionDialog` title (formatter), notification `SettingsPage` / `NotificationPreferencesTable` headings (formatter). Verify: as 3.1.
- [ ] 3.5 Remove `MemberName` and `MemberNameWithRegNumber`. Verify: `npm run build` and `npm run lint` pass, no references left.

## 4. Verification

- [ ] 4.1 Run the frontend unit tests (test-runner) and the E2E suite. Verify: green; changed assertions are only button → link and the "—" fallback.
- [ ] 4.2 Spot-check on http://localhost:3000 the sites from `call-sites.md`: format and clickability as recorded, plus the deliberate unification. Verify: no other difference.
