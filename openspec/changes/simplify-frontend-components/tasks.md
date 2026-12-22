Every group ends with green lint, type check and frontend tests (test-runner). Existing assertions stay unchanged unless a task says otherwise.

## 1. Unused code and packages

- [x] 1.1 Delete `MultiStepFormModal.tsx`, `MULTI_STEP_FORM.md`, `components/events/EventType.tsx` and `theme/index.ts`. Verify: no reference remains, type check passes.
- [x] 1.2 Delete `api/setup.ts` with its test, the client hooks and unused type aliases in `api/index.ts`, `KlabisAction*`, `KlabisHateoasObject` and `EntityModel` in `api/types.ts`, and `OrisRegionKey` (D1). Verify: type check passes.
- [x] 1.3 Delete unused exports: `ToastContainer`, `HalFormsFormInput`, `textStyles`, `modalStyles`, `HAL_CONTENT_TYPES`, `HAL_PROPERTY_FILTERS`, `HAL_PROPERTIES`, `getSelfLink`, `getDefaultTemplate`, `isKlabisFormResponse`; and those used only by tests, together with their tests: `getNavLabel`, `getTimeWindowFromParams`, `yearToDateParams`, `getYearFromParams`. Verify: grep each name.
- [x] 1.4 Replace `@heroicons/react` in `LoginPage` and `Layout` by `lucide-react` and delete `components/UI/icons/`. Verify: login page and logout button look right in the browser.
- [x] 1.5 Uninstall `formik-mui`, `formik-mui-x-date-pickers`, `openapi-fetch`, `openapi-react-query`, `@heroicons/react`. Verify: `npm ci`, build and tests pass.
- [x] 1.6 Update `.claude/rules/frontend-ui.md`, `DESIGN_TOKENS.md` and `page-inventory.md` of the developer manual. Verify: no mention of removed items.

## 2. ORIS synchronisation dialogs

- [x] 2.1 Write failing tests: a failed bulk synchronisation shows a Czech error and a close button; a result with status `FAILED` lists the event name and reason; events waiting for a decision and stopped by failures are listed separately; one click sends one request in StrictMode. Correct the status values in the existing test data. Verify: new tests fail.
- [x] 2.2 Introduce `OrisSyncDialog`, start the request in the click handlers of `EventsPage` and `MembersPage`, type the result by the generated schema and remove both old modals (D5). Verify: tests from 2.1 pass, no `exhaustive-deps` suppression remains there.

## 3. Tables and accessible names

- [ ] 3.1 Write failing tests for `aria-sort` on the column header and for the accessible names of sort buttons, rows, and the modal and toast close buttons (D11). Verify: tests fail.
- [ ] 3.2 Implement D11 and update the selectors in `TransactionHistory.test.tsx`, `Modal.test.tsx` and `e2e/support/ui.ts`. Verify: tests from 3.1 pass.
- [ ] 3.3 Simplify `KlabisTable`: remove memoisation over `children`, pass-through handlers and unused props; extract header cell and row. Verify: its tests pass.
- [ ] 3.4 Merge the variants in `KlabisTableWithQuery` by an optional `tableId` in `useTableSort`. Verify: sort persistence tests pass.
- [ ] 3.5 Add `RowActionButton` (D3) and use it in the action columns of events, members, event detail, disciplines, event types and category presets. Verify: tests pass, clicking an action does not open the row.

## 4. Shared page parts

- [ ] 4.1 Add `useEventSubresource` with its gate and `PrintTable` (D2); convert the transport, accommodation and registered lists and the roll call. Verify: their tests pass, print preview is unchanged.
- [ ] 4.2 Type `HalFormDisplay.resourceData` as `object` and remove the `as unknown as Record` casts of resources. Verify: type check passes.
- [ ] 4.3 Add `fieldsFactory` to the overrides of `useTemplateDialog` with a test (D4); reduce `GroupDetailPage` and `TrainingGroupDetailPage` to one dialog each, remove their id-list memo chains and extract the parts they share. Verify: tests of both pages pass.
- [ ] 4.4 `Layout`: read the user directly instead of through state and effect; extract `SidebarLink`, the sidebar and the bottom navigation. Verify: `Layout` tests pass.
- [ ] 4.5 `MembershipFeeGroupDetailPage` and `MembershipFeeTypeDetailPage`: replace inline styles and hand-made buttons and badges by Tailwind tokens, `Button` and `Badge`. Verify: visual comparison in light and dark mode.
- [ ] 4.6 `HalRouteContext`: use `selfHref`, `parseHalHref`, `serializeHalHref` and the shared `isLink`; add a test for a URL with a hash. Simplify value conversion in `useHalFormOptions`. Verify: tests pass.
- [ ] 4.7 `CalendarPage`: extract date parsing and the month grid. Verify: its tests pass.

## 5. Forms and dialogs

- [ ] 5.1 Split `HalFormsForm`, merge the render callbacks and drop the context memo (D9); add a test that a changed `submitButtonLabel` is shown. Verify: form tests pass.
- [ ] 5.2 Mount `PermissionsDialog`, `ReverseConfirmModal` and the ORIS import dialog on open and remove their reset code (D6). In the import dialog use the mutation state instead of `isSubmitting`. Verify: tests pass; reopening shows no leftover state.
- [ ] 5.3 Convert `FinanceTransactionDialog` (D6, D10), with a test for a failed account load. Verify: its tests and the member account E2E features pass.

## 6. Event registration dialog

- [ ] 6.1 Split `EventRegistrationDialog` by mode and mount it on open (D6, D7) in `EventsPage`, `EventDetailPage`, `HomePage` and `UpcomingDeadlinesWidget`; share the server field error mapping with `HalFormsForm`. Verify: its tests and registration E2E features pass.
- [ ] 6.2 Reduce `EventDetailPage` to one dialog instance. Verify: new registration, edit and unregister work from the detail page.

## 7. Large pages

- [ ] 7.1 Split `EventDetailPage` into sections and an edit form (D8). Verify: tests pass; browser check as manager, coordinator and member, in read and edit mode.
- [ ] 7.2 Split `MemberDetailPage` into sections (D8). Verify: tests pass; browser check of own profile, another member and administrator, in read and edit mode.
- [ ] 7.3 Split `RegistrationManagementPage` into `RegistrationRow` and `useRegistrationDrafts` (D8). Verify: tests pass, including partial save failure.

## 8. Texts and completion

- [ ] 8.1 Move hard-coded texts of `MemberDetailPage`, `KlabisFieldsFactory`, group pages, fee pages and other components touched above to `labels`, wording unchanged. Verify: tests pass.
- [ ] 8.2 Update the component reference of `hal-navigator-patterns` (new `useTemplateDialog` override, `RowActionButton`, table props). Verify: it matches the code.
- [ ] 8.3 Update the developer manual (`docs/developerManual`) to the final state of the frontend: removed code and packages, new shared components, split pages. Verify: no mention of removed items, source paths exist.
- [ ] 8.4 Run all frontend tests, build and the full E2E suite, then a code review of the whole branch. Verify: green, findings resolved.
