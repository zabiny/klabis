# Proposal

## Why

When the system rejects a long form, such as the event form, the message appears above the form while the user is at the submit button at its end. The user sees no reaction and does not learn why the form was not saved.

## What Changes

- The message about a rejected form is shown right below the form buttons instead of above the form. This applies to all forms rendered from server templates.
- The message also lists the problems of individual fields, each introduced by the field label. The messages next to the fields stay.
- A message next to a field stays until the user changes the rejected value or submits the form again. Leaving another field no longer removes it.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `non-functional-requirements`: the requirement "Form Errors Are Shown Next to the Related Field" is replaced by "Form Errors Are Shown at the Field and at the Form Buttons", which changes the place and content of the form-level message and defines how long field messages stay.

## Impact

- Frontend: `HalFormDisplay`, `HalFormsForm`, `ErrorDisplay`, field labels of the event form.
- No backend or API change.
