## 1. Wording module `localization/formErrors.ts` (no visible change)

- [x] 1.1 Move the wording cases of `components/UI/ErrorDisplay.test.tsx` (form-level texts, validation heading, nested-key prompt, unmatched key, typed field error) into a new `localization/formErrors.test.ts` against `describeFormError` / `fieldMessages` / `describeFormErrorInline`; verify they fail for the missing module. The "custom message ahead" case stays in `ErrorDisplay.test.tsx`, because `customMessage` is a prop of `ErrorDisplay`.
- [x] 1.2 Implement `localization/formErrors.ts` (`fieldMessages`, `fieldOfPath`, `describeFormError`, `describeFormErrorInline`); switch `ErrorDisplay` (delete its private `describeFormError`; it keeps one rendering test) and `usePasswordSetup` (replace its own `field` / `fieldErrors` branching with `fieldMessages`); `halforms/serverFieldErrors.ts` temporarily re-exports `fieldMessages` as `serverFieldErrors`; `useApplyServerError` uses `fieldOfPath`; delete `rootFieldName.ts`; verify `formErrors.test.ts`, `ErrorDisplay.test.tsx`, `usePasswordSetup.test.tsx` (unchanged expectations) and `npm run lint && npm run build` pass.

## 2. Engine module and the registration dialog fix

- [x] 2.1 Write failing tests: `EventRegistrationDialog.test.tsx` — "the SI chip server error disappears when the number is changed" (and the same for category); `HalFormsForm.test.tsx` and `KlabisFieldsFactory.serverErrors.test.tsx` — a default field's server error disappears as soon as its value changes (without blur), comes back to no client error unless the field is invalid on the client, and the remaining server errors of other fields stay. Verify they fail today.
- [x] 2.2 Implement `halforms/serverFieldErrors.ts`: `useServerFieldErrors(template, serverError)` (with `validate`, `forget` and the members the scope needs), `ServerFieldErrorsScope` (applies a new server error, and when the value at a rejected path changes forgets that rejection and calls `validateForm()`; global `validateOnChange` stays off), `useServerFieldError(path)`; `HalFormsForm` uses it; delete `useApplyServerError.ts` and the `serverFieldErrors` export of `halforms/index.ts`; verify the existing "HalFormsForm server errors" tests and the new default-field tests pass.
- [x] 2.3 Switch `SiCardNumberField`, `CategoryField` and `TransportChoiceRadios` to `useServerFieldError(name) ?? clientError`; delete `RegistrationForm`'s `fieldErrors` state and `handleSubmitError` and the `serverFieldErrors` option of `createRegistrationFieldsFactory`; verify the dialog tests from 2.1 and the existing SI server-error tests pass.
- [x] 2.4 Run the frontend suite, `npm run lint` and `npm run build`; verify all pass. `EventCreateForm.test.tsx` "shows the error of a category" now adds the row before the server error arrives (the real order), because adding a row changes the rejected value.

## 3. Collection item shift

Landed together with group 2: re-validation on change dropped a shifted item error unless the rejected values shift with it.

- [x] 3.1 Write a failing `HalFormsForm.test.tsx` case "keeps the error of a later item after an item is removed and another field is changed"; verify it fails today.
- [x] 3.2 Add `useRemoveItemErrors` to the module (shifts Formik errors and the rejected values together); switch `HalFormsCollectionField` and `EventCategoriesField`; delete `errorsWithoutItem.ts`; verify the new case and the existing "server errors of collection items" tests pass.

## 4. Bulk table row wording

- [x] 4.1 Change `RegistrationManagementPage.test.tsx` expectations of a row field error to the labelled text ("Kategorie: Kategorie je povinná"); verify they fail.
- [x] 4.2 `useRegistrationDrafts` builds prompts from the submitted template (`fieldLabel` per property, via `withTemplateFieldPrompts` as `HalFormDisplay` does) and calls `describeFormErrorInline`; delete `describeRowError` (the temporary re-export in `halforms/serverFieldErrors.ts` already went with group 2); verify the table tests pass.

## 5. Integration

- [x] 5.1 Run the full frontend suite, `npm run lint`, `npm run build` and the registration E2E features (`event-registrations`, `events`) against a local run; verify all pass and `grep -r "useApplyServerError\|rootFieldName\|errorsWithoutItem" frontend/src` finds nothing.
- [x] 5.2 Check in the browser (port 3000) one default HAL form and the registration dialog: a server field error disappears while typing the corrected value, and the summary at the form buttons names the fields. The registration templates send no prompts, so `templateFieldPrompts` got entries for `registerForEvent` / `editRegistration` and the bulk table fixtures dropped their `prompt`.
- [x] 5.3 Run code review over the whole branch and put its fixes into a follow-up commit.

## Workflow follow-up

- Whichever of review-ar02 / review-ar03 lands second resolves the textual conflict in `useRegistrationDrafts.ts` and `RegistrationForm.tsx`; ar03 owns the row error wording.
- Archive the change after review.
