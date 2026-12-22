# Design

## Context

All template-driven forms go through `HalFormDisplay`, which renders the error of the rejected request, and `HalFormsForm`, which binds field errors into Formik. Every form layout ends with its buttons.

## Goals / Non-Goals

**Goals:**
- One place for the message, without changing individual form layouts.

**Non-Goals:**
- Errors found by the browser before submitting (required fields) are shown only at the fields, as today.
- Forms that do not use `HalFormDisplay` (password dialogs) are unchanged.

## Decisions

- **The message is rendered after the form, not inside the button row.** Layouts place their buttons themselves; a slot inside each layout could be forgotten and the error lost. The message is scrolled into view only when it is off-screen.
- **Rejected values take part in Formik validation.** Formik replaces all errors on each validation, so the server errors are returned from `validate` while their values are unchanged. They are dropped on submit so they never block it.
- **Event form labels come from the template prompts**, so the message uses the same labels as the fields.

## Risks / Trade-offs

- [A rule spanning two fields, e.g. a deadline after the event date, stays at the deadline when the user fixes the event date] → it disappears with the next submit, which is not blocked.

## Glossary

No new domain terms.
