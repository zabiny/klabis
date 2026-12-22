# Tasks

## 1. Field errors stay visible

- [x] 1.1 Write failing tests in `HalFormsForm.test.tsx`: the error survives leaving another field, disappears after the value changes, and does not block a new submit
- [x] 1.2 Keep server errors in `HalFormsForm` until their value changes; verify the tests from 1.1 pass

## 2. Message at the form buttons

- [x] 2.1 Write tests for the message below the buttons with field labels (`EventCreateForm.test.tsx`, `ErrorDisplay.test.tsx`)
- [x] 2.2 Move the message below the form in `HalFormDisplay` and list field errors by label in `ErrorDisplay`; verify the tests from 2.1 pass
- [x] 2.3 Show error texts in red in dark mode; verify in the browser

## 3. Integration check

- [x] 3.1 Verify lint, build and all frontend tests pass, and check the event edit form in the browser
