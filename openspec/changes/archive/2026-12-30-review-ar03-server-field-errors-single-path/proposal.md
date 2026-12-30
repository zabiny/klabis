## Why

The rule "a field error reported by the server stays at the field until the user changes the rejected value or submits again" (introduced by dc8db08 / #510) has no module of its own. Its implementation is split between `HalFormsForm.tsx` (a `useRef` of rejected values, a Formik `validate` that re-filters them, an `onSubmitCapture` that clears them) and `useApplyServerError.ts` (writes the errors into Formik, marks fields touched). Around it sit four 2–11 line helpers (`serverFieldErrors`, `rootFieldName`, `formErrorText`, `errorsWithoutItem`) imported one by one by field components and even by `UI/ErrorDisplay.tsx`. Because the rule is not reachable through one interface, two callers re-implement it badly: the registration dialog keeps its own copy of the server field errors and shows them until the next submit, and the bulk registration table words server errors without field labels. Per ADR-012 §6 an `ApiError` should be read once and worded centrally; today it is read in four places.

## What Changes

- New engine-internal module `halforms/serverFieldErrors.ts` (replaces `useApplyServerError.ts`) owns the whole lifecycle of server field errors of a `HalFormsForm`: taking them from the `ApiError`, keeping them while the rejected value is unchanged, dropping them on submit, moving item errors when a collection item is removed. `HalFormsForm` calls it once; custom fields read the live server message of a path through one hook, `useServerFieldError(path)`.
- New wording module `localization/formErrors.ts` owns how an `ApiError` is turned into Czech texts per field and into one summary introduced by field labels (`fieldMessages`, `describeFormError`). `UI/ErrorDisplay.tsx` and `useRegistrationDrafts.ts` use it instead of reaching into `HalNavigator2/halforms`; `usePasswordSetup.ts` uses `fieldMessages` instead of its own branching.
- `RegistrationForm.tsx` drops its `fieldErrors` state and `handleSubmitError`; `registrationFieldsFactory.tsx` drops the `serverFieldErrors` option and its fields read `useServerFieldError`.
- Deleted: `useApplyServerError.ts`, `rootFieldName.ts`, `errorsWithoutItem.ts` (folded into the two modules), the `serverFieldErrors` export of `halforms/index.ts`, `describeFormError` inside `ErrorDisplay.tsx`, `describeRowError` in `useRegistrationDrafts.ts`.
- `formErrorText.ts` stays (it reads Formik's nested error shape, not server errors) — out of scope.

**Fixes included:**
- Registration dialog: a server error on the SI card number, category, transport choice or offered car seats stays at the field after the user corrects the value, until the next submit. After the change it disappears when the value changes, as in every other form.
- Collection fields (`HalFormsCollectionField`, `EventCategoriesField`): after an item is removed, the server errors of the following items are moved in Formik but not in the rejected-value list, so the next validation drops them although their values did not change (found by reading the code; phase 1 confirms it with a test first).
- All other HAL forms: a server error at a field disappears only on the next blur after the user corrects the value. After the change it disappears as soon as the value changes, the moment the spec names ("until the user changes the rejected value").
- Bulk registration table: a row error made of field errors is a bare comma-joined list of messages; it is now introduced by the field labels, as below form buttons.

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/non-functional-requirements/spec.md`, *Form Errors Are Shown at the Field and at the Form Buttons* — "The message SHALL stay next to the field until the user changes the rejected value or submits the form again." The registration-dialog and collection fixes bring the code in line with this requirement; no requirement changes.
- `openspec/specs/non-functional-requirements/spec.md`, *Error Messages Refer to Things by Their Names*, scenario "each problem is described with the field label the user sees in the form" — the bulk-table rewording aligns with it.
- `openspec/specs/event-registrations/spec.md`, *Registration Management Table Registers, Edits And Unregisters* ("One failing row does not stop the others") and the registration-form SI/category/car-seat scenarios — unaffected: which errors appear and when submission is allowed stays the same.

**Why no spec update is needed:** the refactor moves existing behaviour behind two interfaces; the three fixes make the code do what the existing requirements already say.

## Impact

- Frontend only: `components/HalNavigator2/halforms/*` (HalFormsForm, collection fields, index), `components/HalNavigator2/HalFormDisplay.tsx`, `components/UI/ErrorDisplay.tsx`, `components/events/{RegistrationForm,registrationFieldsFactory,EventCategoriesField}.tsx`, `pages/events/useRegistrationDrafts.ts`, `hooks/usePasswordSetup.ts`, `localization/`.
- No API, backend, or OpenAPI change. Overlaps file-wise with `review-ar02-registration-write-and-transport-mode` (see design.md, Relationships).
