## Why

A review of `frontend/src` (2026-12-22) found unused code and dependencies, the same page logic copied into several files, four components of 450–600 lines with several responsibilities, and effects used only to reset state. Each new feature makes the largest components harder to change safely.

## What Changes

- **Unused code and packages are removed:** the multi-step form modal, the generated-client setup (`openapi-fetch`, `openapi-react-query`), the MUI theme file, `formik-mui*`, `@heroicons/react` (replaced by `lucide-react`) and unused exports.
- **Repeated patterns get one implementation:** loading of event list pages, row icon buttons, dialogs of group pages, the two ORIS synchronisation dialogs, field rendering in `HalFormsForm`, sidebar links, badges and buttons of the fee group page.
- **Large components are split:** `EventDetailPage`, `MemberDetailPage`, `EventRegistrationDialog`, `RegistrationManagementPage`, `HalFormsForm`.
- **React practices:** dialogs mount when opened instead of resetting state in effects; requests start in the click handler, not in an effect; ineffective or incorrect memoisation is removed; `FinanceTransactionDialog` uses the project's form and query building blocks.
- **Hard-coded Czech texts** in the touched components move to `localization/labels.ts` with unchanged wording.
- **Four defects are fixed, bringing the UI in line with existing requirements:**
  - The bulk synchronisation dialog is empty when the whole request fails.
  - The same dialog never lists failed events, because it compares the status with `failed` while the API sends `FAILED`, and it leaves out events waiting for a decision or stopped by repeated failures.
  - Table sorting, table rows and the close buttons of dialogs and toasts have English accessible names, and `aria-sort` is on the wrong element.
  - The permissions dialog can be saved after the permissions failed to load, which removes all of them (found in the code review of this change).

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/events/spec.md`: "Bulk Synchronize ORIS-Imported Upcoming Events" already requires the list of failed events and the separate report of waiting and stopped events. The dialog fix implements it.
- `openspec/specs/non-functional-requirements/spec.md`: "Unexpected Errors Show a Generic Czech Message" and "Action Buttons Announced by Their Visible Text" already require the error message and Czech names.
- `openspec/specs/member-permissions-dialog/spec.md`: already requires the save button to be disabled until the permissions are loaded.
- `openspec/specs/event-registrations/spec.md`, `members/spec.md`, `member-synchronization/spec.md`, `member-accounts/spec.md`, `user-groups/spec.md`, `membership-fees/spec.md`: unaffected. The components they describe are only restructured.

**Why no spec update is needed:**
No requirement is added, changed or removed. Everything except the four defects is internal restructuring; the defects are deviations of the code from requirements that already exist. If a step turns out to need different behaviour, it is left out and proposed separately as spec-driven.

## Impact

- Frontend only (`frontend/src`, `frontend/package.json`); no backend, API or data change.
- Tests: only selectors using the old English names, tests of removed code and the wrong status values in `BulkSyncOrisModal.test.tsx` change. E2E helper `frontend/e2e/support/ui.ts` uses `Close modal`.
- Docs: `.claude/rules/frontend-ui.md` (still prescribes `formik-mui`), `hal-navigator-patterns` component reference, `DESIGN_TOKENS.md`, `page-inventory.md` of the developer manual.
