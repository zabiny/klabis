# Tasks

Start after PR #513 is merged. Every group ends with green lint, build and frontend tests.

## 1. Readable status colours

- [x] 1.1 List the text and background pairs of the status colours in `frontend/src` and write the contrast test over the tokens (D4) for both modes. Verify: it fails for warning, info and error in light mode.
- [x] 1.2 Change the token values (D1). Verify: the test from 1.1 passes.
- [x] 1.3 Update the colours in `DESIGN_TOKENS.md`, if listed there. Verify: values match `index.css`.

## 2. Primary colour on a tint

- [x] 2.1 Add the primary pairs to the contrast test. Verify: it fails in both modes.
- [x] 2.2 Add `primary-on-subtle` and use it in the places listed in D2. Verify: the test passes; tests of `Badge`, `Button` and the event list are adapted.

## 3. Visible hover

- [x] 3.1 Add the hover pairs to the contrast test and tests that ghost buttons, the primary button, calendar entries and links use the hover tokens. Verify: they fail.
- [x] 3.2 Add the hover tokens (D3), replace opacity modifiers, `primary-light` and the red shades of `danger-ghost`, and give a visible hover to clickable elements whose hover colour equals the resting one. Verify: tests from 3.1 pass, the built CSS contains the hover classes and a search finds no opacity modifier on semantic colours and no `primary-light`.
- [x] 3.3 Remove the unused `.glass` style and add the rule from D5 to `.claude/rules/frontend-ui.md`. Verify: build passes and the rule names both kinds of classes.

## 4. Integration check

- [x] 4.1 Compare event list and detail, calendar, member detail, fee pages, notifications, toasts and form errors in light and dark mode before and after, including hover. Verify: comparison screenshots are prepared for the PR and their findings fixed or listed in it.
- [x] 4.2 Run the full E2E suite. Verify: green.
