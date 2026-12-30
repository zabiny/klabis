## Context

### The rule and where it lives today

Requirement *Form Errors Are Shown at the Field and at the Form Buttons* (`openspec/specs/non-functional-requirements/spec.md`, ~l.902): a field problem reported by the server is shown at the field "until the user changes the rejected value or submits the form again", and all problems are listed below the form buttons, each field problem introduced by its label. Commit dc8db08 (#510) implemented it inside the HAL-FORMS engine. The implementation is spread over five files with shallow interfaces, and two callers outside the engine re-implement parts of it.

### Evidence check (verified in code)

| Claim | Verified | Where |
|---|---|---|
| Rejected values kept in a ref owned by `HalFormsForm` | yes | `halforms/HalFormsForm.tsx:291` `useRef<RejectedValue[]>` |
| Formik `validate` re-filters them by value identity | yes | `HalFormsForm.tsx:297-300` (`Object.is(getIn(values, path), value)`) |
| `onSubmitCapture` clears the ref | yes | `HalFormsForm.tsx:253-256` |
| `useApplyServerError` writes errors into Formik and marks fields touched | yes | `halforms/useApplyServerError.ts:24-35` (`setErrors`, `setFieldTouched(path, true, false)`), filtered to template properties via `rootFieldName` (l.28) |
| Helpers are 2–11 lines, imported separately | yes | `serverFieldErrors.ts` (4 lines of code), `rootFieldName.ts` (1), `formErrorText.ts` (7), `errorsWithoutItem.ts` (8). Importers: `HalFormsCheckboxGroup`, `HalFormsMoney`, `HalFormsMultiSelect`, `HalFormsCollectionField`, `events/EventCategoriesField`, `events/EventDeadlinesField` (6 field components) |
| `UI/ErrorDisplay.tsx` reaches into HalNavigator2 internals | yes | `UI/ErrorDisplay.tsx:1` imports `rootFieldName`; l.42-58 `describeFormError` is the form-summary wording |
| `RegistrationForm` keeps its own server field errors | yes | `events/RegistrationForm.tsx:42` `useState`, l.125-130 `handleSubmitError` → `setFieldErrors(serverFieldErrors(submitError))`, l.65-70 passes them into `createRegistrationFieldsFactory` |
| Registration fields use `serverError ?? clientError` and ignore Formik's server errors | yes | `events/registrationFieldsFactory.tsx:60` (SI), `:94` (category), `:181-183` (offered car seats, transport choice). They never read `conf.errorText` / `meta.error`, so the engine's value-tracking has no effect on them; `fieldErrors` is only replaced by the next rejected submit (or the dialog closes on success) → **bug confirmed by reading**. |
| `describeRowError` words row errors without field prompts | yes | `pages/events/useRegistrationDrafts.ts:81-87`: `Object.values(error.fieldErrors).join(', ')`, otherwise `describeError`. A single-field typed error (`error.field`) gets no label either. |
| `usePasswordSetup` keeps its own server field errors | yes | `hooks/usePasswordSetup.ts:26, 56-62`. Not a HAL-FORMS form (own Formik in `auth/PasswordSetupForm.tsx`), clears per field on change via `onClearServerFieldError`. Its branching differs from `serverFieldErrors`: when `error.field` is set it drops `fieldErrors`. |
| Only one engine caller passes `serverError` / `fieldPrompts` | yes | `HalNavigator2/HalFormDisplay.tsx:191` (`serverError={rawError}`) and `:205-208` (`ErrorDisplay fieldPrompts`). |

Additional finding (not in the original evidence): **item errors after removing a collection item**. `HalFormsCollectionField.tsx:45-49` and `EventCategoriesField.tsx:45-49` shift Formik's item errors with `errorsWithoutItem`, but the rejected-value ref in `HalFormsForm` keeps the old indexes. The next validation (any blur) recomputes errors from the ref: entries at the old index now compare against a different value and are dropped, so a still-wrong item loses its message although its value did not change. The test `HalFormsForm.test.tsx` "moves the item errors with their items when an item is removed" only checks right after removal, before any blur, so it does not catch this. Treated as a fix to confirm with a failing test first (phase 1).

Nothing in the given evidence turned out to be wrong; line numbers matched within ±2.

## Goals / Non-Goals

**Goals:**
- One engine module owns the lifecycle of server field errors; `HalFormsForm` uses it through one call, custom fields through one hook.
- One wording module turns an `ApiError` into per-field texts and a labelled summary (ADR-012 §6), used by `ErrorDisplay`, the bulk registration table and the password setup.
- The registration dialog stops keeping a copy of server errors (fix).
- Collection item removal keeps server errors of unchanged items (fix).
- Bulk table row errors are introduced by field labels (fix, aligns with the existing spec).

**Non-Goals:**
- Changing when client (Yup) errors appear, or which messages the registration fields word for client errors (`siCardDisplayError`, category-required, car-seats-required stay).
- Rewriting `PasswordSetupForm` onto `HalFormsForm`.
- Moving server errors out of Formik storage altogether (see Alternative B).
- `formErrorText.ts`: it reads Formik's nested error shape for any error, not only server errors; it stays where it is.
- Registration payload logic (`stripHiddenSharedServices`, `buildPayload`) — sibling `review-ar02`.
- Backend / `ApiError` parsing (`authorizedFetch`) — already single-path per ADR-012 §6.

## Decisions

### D1 — Recommended design: two deep modules

#### Module 1: `localization/formErrors.ts` — wording of a rejected form

Lives next to `describeError` because it is UI language (ADR-012 §1: the frontend words errors; `labels.ts` and `describeError` live in `localization`). `UI/` and `pages/` may import `localization`; neither needs HalNavigator2 any more.

```ts
/** Czech message per request path, including the message of a typed error bound to one field (`ApiError.field`). */
export function fieldMessages(error: ApiError): Record<string, string>;

/** Template property a path such as `rules[0].fixedAmount` or `address.city` belongs to. */
export function fieldOfPath(path: string): string;

export interface FormErrorSummary {
    /** Generic or typed message; absent when validation-failed details say it all. */
    message?: string;
    /** Form-level texts, then field texts introduced by their prompt ("Kategorie: …"). */
    details: string[];
    hasFieldErrors: boolean;
}

/** fieldPrompts: prompt by template property name; paths whose property has no prompt stay unlabelled. */
export function describeFormError(error: unknown, fieldPrompts?: Record<string, string>): FormErrorSummary;

/** One-line form of the summary, for places without room for a list (bulk table row). */
export function describeFormErrorInline(error: unknown, fieldPrompts?: Record<string, string>): string;
```

Invariants: never returns a raw field key or English `detail` (ADR-012 §6, spec *Error Messages Refer to Things by Their Names*); a non-`ApiError` falls back to `describeError`. No error modes — pure functions.

Callers: `ErrorDisplay` (renders `FormErrorSummary`; its private `describeFormError` is deleted), `useRegistrationDrafts` (`describeRowError` is replaced by `describeFormErrorInline(error, promptsOf(action.template))`), `usePasswordSetup` (`fieldMessages` replaces the `if field / else if fieldErrors` branch), and Module 2.

#### Module 2: `halforms/serverFieldErrors.ts` — lifecycle of server field errors in a HAL form

Replaces `useApplyServerError.ts`; absorbs the ref, the `validate` filter, the submit clearing and the item shift that today sit in `HalFormsForm.tsx`, `useApplyServerError.ts` and `errorsWithoutItem.ts`.

```ts
export interface ServerFieldErrors {
    /** Formik `validate`: server messages whose rejected value is still in the form. */
    validate(values: Record<string, unknown>): FormikErrors<Record<string, unknown>>;
    /** Called on submit capture: only the server can tell whether a rejected value is still wrong. */
    forget(): void;
}

/** Owned by HalFormsForm. Keeps errors of `serverError` that belong to template properties. */
export function useServerFieldErrors(template: HalFormsTemplate, serverError?: ApiError | null): ServerFieldErrors;

/** Rendered inside <Formik>: applies a newly arrived server error (errors + touched) and provides the context below. */
export function ServerFieldErrorsScope(props: {errors: ServerFieldErrors; children: ReactNode}): ReactElement;

/** Live server message of a path: present while the value at the path is the rejected one. For fields that word client errors themselves. */
export function useServerFieldError(path: string): string | undefined;

/** Removes item `index` of list `name` from Formik errors AND from the rejected values, keeping later items' errors attached to them. */
export function useRemoveItemErrors(): (name: string, index: number) => void;
```

Invariants:
- A server message is visible at a path iff the last server error named that path (or its typed `field`), the path's root is a template property, the value at the path is `Object.is`-equal to the submitted value, and no submit happened since.
- Server errors never block a submit (`forget()` before Formik's validation on submit).
- A template/Formik-helper identity change does not re-apply the error (today's `eslint-disable` comment in `useApplyServerError.ts:33` is kept as the documented intention).

Who calls it: `HalFormsForm` (one `useServerFieldErrors` + `<ServerFieldErrorsScope>`); `HalFormsCollectionField` and `EventCategoriesField` (`useRemoveItemErrors`); `registrationFieldsFactory` fields (`useServerFieldError`). Default engine fields keep reading `errorText` / `meta.error` unchanged.

Dependency category: **in-process**. Both modules are pure functions plus React/Formik state; no adapter needed. Tests render `HalFormsForm` with a `serverError` prop (as today) or call `localization/formErrors` directly.

What moves behind the seam: rejected-value bookkeeping, `toFormErrors`, `RejectedValue`, template-property filtering, touched marking, submit clearing, item shift.

**Deletion test:**
- Delete `useApplyServerError.ts`, `rootFieldName.ts`, `errorsWithoutItem.ts`; delete the `serverFieldErrors` export from `halforms/index.ts`.
- `HalFormsForm.tsx` loses the `rejectedValues` ref/prop threading, the `validate` lambda body and `onSubmitCapture` body (≈15 lines, plus the `RejectedValue` prop on `HalFormsFormContent`).
- `RegistrationForm.tsx` loses `fieldErrors` state, `handleSubmitError`, the `serverFieldErrors` import and the `onSubmitError` prop; `registrationFieldsFactory.tsx` loses the `serverFieldErrors` option and the `serverError`/`serverErrors` props of three fields.
- `ErrorDisplay.tsx` loses `describeFormError` (~17 lines) and its HalNavigator2 import; `useRegistrationDrafts.ts` loses `describeRowError`; `usePasswordSetup.ts` loses the error-branching.
- If Module 2 were deleted again, the knowledge would reappear in ≥4 places — it earns its keep.

### D2 — Registration fields read the live server message

`SiCardNumberField`, `CategoryField`, `TransportChoiceRadios` change from `serverError ?? clientError` to `useServerFieldError(name) ?? clientError`. Their own client wording stays. Because the hook compares the current value with the rejected one on every render, the message disappears as soon as the value changes (today in default fields it disappears on the next blur, since `validateOnChange` is false). For the registration dialog this is the visible fix; default fields keep their current blur timing (they still read Formik errors), so the rest of the app does not change.

### D3 — Bulk table prompts

`useRegistrationDrafts` builds prompts from the row's write action template (`fieldLabel` per property, as `HalFormDisplay` does) and calls `describeFormErrorInline`. Row text changes from "Kategorie je povinná" to "Kategorie: Kategorie je povinná". See open question Q2.

## Alternatives considered

**A — Keep the engine as is; only fix the registration dialog by making its fields read `conf.errorText` / `meta.error`.** Smallest diff. Rejected: the fields cannot tell a server message from a generic Yup message in `meta.error`, and they need their own wording for client errors (`siCardDisplayError`), so they would show generic Yup texts or need a new "is this from the server" flag — which is the seam of D1 by another name. It also leaves the rule spread over three files, `ErrorDisplay` importing engine internals and the collection-shift bug.

**B — Server errors as a derived view outside Formik.** `useServerFieldErrors` would not write into Formik at all; `renderFieldInternal` and every field would read `clientError ?? serverErrorAt(path)` from the context. No `validate` filter, no touched marking, no submit clearing needed, item shift is trivial. Deeper and arguably cleaner, but every field that reads `meta.error`/`formErrorText(meta.error)` today (Money, MultiSelect, CheckboxGroup, EventDeadlines, EventCategories, collection items, country pickers in `KlabisFieldsFactory`) would have to switch to the context, which multiplies the change surface ~3× for the same user outcome. Kept as a follow-up if more custom fields appear (Q4).

**C — Put the wording module inside `halforms/` and re-export it from `UI`.** Rejected: the bulk table and password setup are not HAL forms; wording is UI language and belongs to `localization` with `describeError` (ADR-012 §1, §6).

## Testing

Replace, don't layer:

- `components/UI/ErrorDisplay.test.tsx`: the wording cases (l.92-157: form-level texts, validation heading, nested-key prompt, unmatched key, typed field error, custom message ahead) move to a new `localization/formErrors.test.ts` against `describeFormError` / `fieldMessages`; `ErrorDisplay.test.tsx` keeps one rendering test of a summary plus its non-form cases.
- `components/HalNavigator2/halforms/HalFormsForm.test.tsx` "HalFormsForm server errors" and "server errors of collection items" stay as the interface tests of Module 2 (they already go through `serverError` prop). Add: "keeps the error of a later item after an item is removed and another field is left" (fails today — confirms the collection fix).
- `components/events/EventRegistrationDialog.test.tsx` (~l.940-978, SI chip server errors): add "the SI chip server error disappears when the number is changed" (fails today). Existing two tests stay.
- `pages/events/RegistrationManagementPage.test.tsx` (~l.265-320): expectations of `'Kategorie je povinná'` become the labelled text.
- `hooks/usePasswordSetup.test.tsx`: unchanged expectations (it only ever receives either `field` or `fieldErrors`); verifies the switch to `fieldMessages`.
- `components/KlabisFieldsFactory.serverErrors.test.tsx`: unchanged, regression guard for default fields.
- No new tests for `fieldOfPath` (covered through `describeFormError` and the engine tests).

## Migration / slicing

Each phase compiles, passes `npm run lint`, tests and `npm run build`, and is committable alone.

1. **Wording module.** Add `localization/formErrors.ts` (+ test moved from `ErrorDisplay.test.tsx`); `ErrorDisplay`, `serverFieldErrors.ts` (temporarily re-exporting `fieldMessages`), `usePasswordSetup` use it. Delete `rootFieldName.ts`. No visible change.
2. **Engine module + registration dialog fix.** Introduce `halforms/serverFieldErrors.ts` (`useServerFieldErrors`, `ServerFieldErrorsScope`, `useServerFieldError`); `HalFormsForm` uses it; delete `useApplyServerError.ts` and the `serverFieldErrors` export. Switch registration fields to `useServerFieldError`, delete `RegistrationForm` state. Failing dialog test first.
3. **Collection item shift.** `useRemoveItemErrors` in the module; `HalFormsCollectionField`, `EventCategoriesField` use it; delete `errorsWithoutItem.ts`. Failing collection test first.
4. **Bulk table wording.** `useRegistrationDrafts` uses `describeFormErrorInline` with prompts. (Can be skipped or handed to review-ar02, see Q2/Q5.)

## Risks / Trade-offs

- [Two timings for "value changed"] Registration fields drop the server message on change, default fields on blur. → Acceptable (both satisfy the spec); Alternative B would unify them. Q3.
- [`Object.is` on composite values] A rejected object/array value compared by identity: any edit of a sub-field yields a new object and drops the error. This is today's behaviour; unchanged.
- [File overlap with review-ar02] Both edit `RegistrationForm.tsx`, `registrationFieldsFactory.tsx`, `useRegistrationDrafts.ts`. → Different lines (error props vs payload logic); land one first and rebase (Q5).
- [Password setup semantics] `fieldMessages` returns `fieldErrors` *plus* the typed field message, where today a typed field error discards `fieldErrors`. The backend never sends both for this endpoint as far as the tests show; if it did, the user would now see more messages, not fewer.

### Decisions taken with the user (2026-12-30)

- **Replace `useApplyServerError`** with `halforms/serverFieldErrors.ts`, as D1 proposes. The interface becomes simpler: the mutable `rejectedValues` ref no longer crosses the seam (`HalFormsForm` neither creates, filters nor clears it), and custom fields read a server message through one hook (`useServerFieldError(path)`) instead of receiving it as a prop. `HalFormsForm` keeps two hookups (`validate` into Formik, `forget()` on submit capture), because Formik's own validation would otherwise wipe the server errors.

### Open questions for the user

- **Q1** Is the hook-based seam (`useServerFieldError` for custom fields, Formik storage kept) the right depth, or do you prefer Alternative B (server errors entirely outside Formik, all fields read one context) and accept the ~3× wider change?
- **Q2** Bulk registration table: introduce row field errors by field label ("Kategorie: Kategorie je povinná")? It is visible wording; I classified it as aligning with *Error Messages Refer to Things by Their Names*. Alternatively keep today's text and only route it through `describeFormErrorInline` without prompts.
- **Q3** Should the server message in default fields also disappear on change (not only on blur), so all forms behave the same as the fixed registration dialog? That would mean `validateOnChange` for server paths or Alternative B.
- **Q4** Include `usePasswordSetup` (outside HAL forms) in this change, or leave it alone since it already behaves correctly?
- **Q5** Order with review-ar02: land ar03 first (smaller, fixes a bug) and let ar02's registration-write module adopt `describeFormErrorInline`, or move phase 4 into ar02?

## Proposed glossary terms (proposal only — GLOSSARY.md not edited)

**Rejected value** (zamítnutá hodnota):
A form value the server refused, together with its message; the message stays at the field until the value changes or the form is submitted again.
_Avoid_: server error state, stale error, backend validation error

## Relationships

- **review-ar02-registration-write-and-transport-mode** — same files (`RegistrationForm.tsx`, `registrationFieldsFactory.tsx`, `useRegistrationDrafts.ts`); ar03 touches only error handling. If ar02 introduces one registration-write module for dialog + bulk table, its row-error wording should call `describeFormErrorInline` (Q5). No logical dependency either way.
- **review-ar07-edit-in-place-module** — if inline editing renders through `HalFormsForm`, it gets the server-error lifecycle for free; if it keeps its own form, it should use `localization/formErrors` rather than a fourth copy. No ordering constraint.
- **review-ar08-filter-schema-table-query** — no overlap.
- Backend changes (ar01, ar04, ar05, ar06, ar09) — independent; ADR-012 error contract is unchanged.
