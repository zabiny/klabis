# Proposal

## Why

Badges, buttons and messages in the warning and information colours are hard to read in light mode: their contrast is about 2.6 : 1 and 4.0 : 1, while 4.5 : 1 is the accepted minimum for normal text (WCAG 2.1 AA). Several buttons, links and calendar entries also do not react visibly to the mouse, because their hover colour does not exist.

## What Changes

- Warning and information colours are darkened in light mode so that their text is readable.
- Error and primary blue text on a tinted background is adjusted as well; by calculation it is slightly below the minimum (about 4.4 : 1 and 3.7–4.5 : 1, primary also in dark mode).
- Buttons for registering, publishing and unregistering, calendar entries, primary buttons and text links get a visible hover colour.
- A test guards the contrast of the colour pairs in both modes.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `non-functional-requirements`: adds requirements for readable coloured text and for visible hover of clickable elements.

## Impact

- Frontend only: colour definitions (`index.css`, `tailwind.config.ts`), `Button`, `Badge`, month calendar, text links, their tests and the design token documentation. No API or backend change.
- The new colours show everywhere the status colours are used: badges, toasts, alerts, form errors and notes.
- Builds on the badge backgrounds from PR #513.
- `contextual-back-link` replaces some of the same links; whichever change comes second takes over the hover colour.
