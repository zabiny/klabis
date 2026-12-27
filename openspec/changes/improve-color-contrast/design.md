# Design

## Context

Colours are CSS variables in `index.css` (`:root` and `.dark`), mapped to Tailwind names in `tailwind.config.ts`. Two kinds of classes silently generate no CSS:
- opacity modifiers on these colours (`hover:bg-primary/20`), because the variables have no alpha channel,
- `primary-light`, which is not defined in the theme, although primary buttons and about ten links use it for hover.

## Goals / Non-Goals

**Goals:**
- Fix the colours in the tokens, so that the components need few changes.
- Make a drop below the limit fail a test.

**Non-Goals:**
- White text on solid coloured buttons in dark mode and the tertiary grey text. Both may be below 4.5 : 1 too, but changing them affects the look of the whole application.
- A new palette or changes to custom colours of event types.
- Strength of focus rings (`ring-opacity-*`).

## Decisions

### D1: Change token values, not components

One token stays for text, border and solid background of a status. Values are a starting point; the test from D4 decides.

| Token | Mode | Now | Proposed | Contrast on its tint, now → proposed |
|---|---|---|---|---|
| `warning` | light | `#C4912D` | `#85590B` | 2.6 → 5.6 |
| `info` | light | `#3D7FA4` | `#33708F` | 4.0 → 4.9 |
| `error` | light | `#DC2626` | `#C81E1E` | 4.4 → 5.2 |
| `error` | dark | `#FF6B8A` | `#FF718F` | 4.4 → 4.6 (on the warning tint) |

Success and the other dark status colours stay as they are. The test showed that dark `error` is too weak for an error message in a registration row marked for unregistering.

*Alternative:* a separate token for status text, keeping the brighter colour for borders. More tokens and a choice in every component for a small visual gain.

### D2: Own token for primary text on a tint

New `primary-on-subtle`: `#1D4ED8` in light mode, `#60A5FA` in dark mode. Used by the primary `Badge`, `primary-ghost` button, multiselect chips, co-participation badge, calendar entries (resting on the primary tint) and the "unread" label of a notification (its card has the primary tint). The primary colour itself defines the look of the application and does not change in light mode, where it is readable on white. In dark mode it is lightened imperceptibly, because plain primary text on a card has only 4.49 : 1.

### D3: Explicit hover tokens

New `primary-subtle-hover`, `warning-bg-hover` and `error-bg-hover` for both modes. The first two replace the opacity modifiers in `Button` and `CalendarMonthGrid`; `danger-ghost` uses the error tokens with `error-bg-hover` instead of its own red shades. The existing `primary-hover` replaces `primary-light` in links.

Solid buttons hover with `primary-solid-hover`, `error-solid-hover` and `warning-solid-hover`. They are darker than the resting colour in both modes, so white text never gets weaker (`primary-hover` is lighter in dark mode and would drop it to 2.5 : 1). One `hover:` class per button also lets a caller override it.

A stronger `error-bg-hover` would push the text of `danger-ghost` below 4.5 : 1, so the button and the alike remove button of a rule also get an outline in the error colour. A clickable unread notification reacts by its border only, because a stronger tint would lower its grey date further; its body text uses the primary text colour, which stays readable on the tint.

Elements whose hover colour exists but equals the resting one (secondary and ghost buttons, some name links) get a visibly different one as well.

*Alternative:* `color-mix()` in the Tailwind configuration, which would make opacity modifiers work. Rejected: contrast of a mixed colour is not visible in the tokens and cannot be simply tested.

### D4: Contrast test over the tokens

A unit test reads the variables from `index.css`, blends translucent tints with the page and card background and checks the text and background pairs, including hover, against 4.5 : 1 in both modes. White text on solid buttons is checked in light mode (and on the hovered primary button in both); in dark mode the hovered solid button must not be worse than the resting one.

### D5: Prevent the return of classes without effect

The frontend rules state that opacity modifiers and undefined shades must not be used with the semantic colours, and a unit test scans the sources for such classes. The unused `.glass` style, which has the same defect, is removed.

### UI wireframes

None: only colours change, layout stays. The result is checked in the running application.

## Risks / Trade-offs

- [Darker warning looks brown rather than orange] → its light background stays orange; compare screenshots before merging.
- [Error and warning are harder to tell apart] → badges always carry text, the colour is never the only information.
- [A component uses a pair not listed in the test] → the list is made from a search of all uses of the status colours.
