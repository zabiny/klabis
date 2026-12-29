## Context

The frontend (React 19, Tailwind 3, own component kit in `src/components/UI`) already has semantic colours as CSS variables, light and dark mode, a Světlý / Tmavý theme switch, a sidebar plus mobile bottom bar, and the `MoneyInput` with currency-in-text rules. What it lacks is one consistent look: the palette is generic blue/teal, three fonts are loaded from Google, ~30 files use raw palette classes, and `Modal` has no Esc, focus trap or focus return.

The target look is **Klabis Design System 2.0** (https://claude.ai/artifact/4vi94gMDiaGXCKtpMvuHjN): tokens (`tokens.css` / `tokens.json`), component cards with READMEs, and sample screens for desktop (1280 px) and mobile (390 px). It is the visual reference for this change. The layout of every screen is drawn as a wireframe in Klabis Wireframes (see UI wireframes below).

## Goals / Non-Goals

**Goals:**
- Every page and component uses design-system tokens only; no raw palette classes remain.
- Components and layout match the design-system cards and screens in light and dark mode, desktop and mobile.
- Brand (club colours, logo) is defined in one place.
- Text contrast meets WCAG 2.2 AA for every token pair, guarded by a unit test.
- Dialogs get Esc, focus trap and focus return through the native `<dialog>` element.

**Non-Goals:**
- Any change in what a page shows or lets the user do: no new fields, actions, filters, global search or mobile "Více" menu, beyond bringing pages up to their specs and to the decisions of `align-spec-contradictions` (see `proposal.md`).
- Runtime brand configuration per club.
- Tailwind 4, Radix or any other UI library.
- Restyling e-mail templates or printed lists beyond inheriting the new font.

## Decisions

### D1 Token names follow the design system
Tailwind colour keys are renamed to the design-system token names and the CSS variables to the same names, so a class reads like the README (`bg-surface`, `text-text-muted`, `bg-primary-subtle text-primary-subtle-text`).

| Old (Tailwind key / variable) | New token |
| --- | --- |
| `bg-base` / `--color-bg-base` | `bg` |
| `bg-elevated`, `surface`, `surface-raised` | `surface` |
| `bg-subtle` | `surface-sunken` |
| (none) | `surface-hover` |
| `text-primary` | `text` |
| `text-secondary`, `text-tertiary` | `text-muted` (one muted level, checked for 4.5 : 1 on `surface` and `bg`) |
| `border-subtle`, `border-light`, `border` | `border` |
| `border-strong` | `border-strong` (form controls, 3 : 1) |
| `primary`, `primary-hover`, `primary-solid-hover`, `primary-active` | `primary`, `primary-hover` |
| `primary-subtle`, `primary-on-subtle`, `primary-subtle-hover` | `primary-subtle`, `primary-subtle-text` |
| `secondary-*` | removed (secondary buttons are neutral: `surface` + `border-strong`) |
| `accent-*` | `brand` (decoration only: logo, active nav marker) or `link` (text links) |
| `success`, `success-bg` | `success`, `success-subtle` |
| `warning*`, `error*`, `info*` | `warning`/`danger`/`info` + `-subtle` |
| (none) | `focus-ring`, `overlay`, `on-primary`, `on-danger` |

Radius (`sm 4`, `md 8`, `lg 12`, `xl 16`, `full`), shadows (`sm`, `md`, `lg`) and control heights (`control-sm 32`, `control-md 40`, `control-lg 48`) come from the same file. The unused named spacing aliases (`p-md` …) are dropped; Tailwind's default 4 px scale equals the design-system spacing.
*Alternative:* keep old names and only change values. Rejected: names like `text-tertiary` or `accent` no longer mean anything, and the mixed vocabulary would outlive the migration.

### D2 One brand file
`src/theme/brand.css` holds `--brand`, `--primary`, `--primary-hover`, `--primary-subtle`, `--primary-subtle-text`, `--link` for light and dark mode; `src/theme/brand.ts` holds the logo path and club name for the sidebar and login page. Everything else (neutrals, status colours) is club-neutral in `tokens.css`. Another club changes two files. Runtime configuration waits for a real second club.

### D3 Inter via @fontsource
`@fontsource-variable/inter` (latin + latin-ext) is bundled, so the PWA works offline and no visitor IP goes to Google. `font-feature-settings: "tnum"` through a `num` utility for amounts, dates and registration numbers. `font-display` and `font-mono` uses are replaced by Inter weights / `tnum`.

### D4 Dialog on native `<dialog>`
`Modal` keeps its props, but renders `<dialog>` opened with `showModal()`. The browser provides the top layer, inert background, focus trap and Esc (mapped to `onClose`); the component returns focus to the trigger on close. A click outside the dialog does not close it, as today (the old full-screen wrapper never let a backdrop click through, and closing would lose typed input). Toasts and the token-renewal overlay are placed in the top layer above an open dialog. On small screens the same dialog is styled as a bottom sheet (CSS only).
*Alternative:* Radix Dialog. Rejected by the product owner to keep dependencies minimal; the native element covers the same behaviour.

### D5 Keyboard support stays as it is
The only popup widget today is the HAL+FORMS multi-select (`HalFormsMultiSelect`, combobox/listbox roles). It keeps its keyboard handling and only gets the design-system look. No positioning library is added. If a later change adds menus, it follows the WAI-ARIA patterns by hand.

### D6 Big-bang on one branch, vertical slices inside
The old look is removed in the same PR. Inside the branch the work goes in slices that each leave the app consistent and green: tokens + font first (old class names aliased temporarily to the new variables so nothing breaks), then component kit, then layout, then pages area by area, and the temporary aliases are deleted last. Each slice is one commit.

### D7 Page layouts follow the wireframes, the spec wins
Each screen is rebuilt to its wireframe: same data and actions as today, arranged in design-system patterns. Where the design-system samples show something the spec does not describe (roll-call search and filter, „Více“ menu, balance card on the dashboard, global search), it is left out. Where they contradict a spec (roll-call states „Omluven“ / „Nepřítomen“), the spec wins. Where today's page misses something the spec requires, the wireframe shows the spec and this change brings the page up to it (list in `proposal.md`).

### D8 Verification
- Unit tests, lint and `npm run build` after each slice.
- `colorContrast.test.ts` rewritten to check every text/background token pair in both modes (4.5 : 1 text, 3 : 1 controls and focus ring).
- A Playwright walk over every page on `localhost:3000` as admin, member and guardian, in light and dark mode, at 1280 px and 390 px, screenshots compared by eye against the design-system screens.
- The manual **E2E Tests** workflow on an image built from the branch; feature files change only where `align-spec-contradictions` changed a text.

## Risks / Trade-offs

- [Large diff touching most `.tsx` files] → slices per area, mechanical renames done by script and reviewed per area; temporary aliases keep each slice green.
- [Tests asserting old class names] → update them to roles/texts where possible instead of new class names.
- [`<dialog>` differences across browsers] → supported by all evergreen browsers since 2022; jsdom lacks `showModal()`, so the test setup polyfills it.
- [Dark-mode contrast regressions] → contrast test on every token pair plus the screenshot walk in dark mode.
- [Pages the design system has no sample for (sync, fee campaigns, print lists)] → they are composed only from restyled kit components and checked in the screenshot walk; no bespoke styling.
- [Brand red used for primary and danger] → product owner decision: primary stays red; solid danger buttons only in confirmation dialogs with an explicit verb.

## UI wireframes

Klabis Wireframes: https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx — one wireframe page per screen, all 37 screens mapped in `pages.md`. Shared pieces: App Frame (sidebar, top bar, bottom navigation with Finance, dialog, bottom sheet, toast) and Money Input (amount field states). Each wireframe has desktop and, for screens members use on the phone, mobile variants, key dialogs and empty states; blue notes name the design-system component and every place where a spec won over the design system.

## Decisions taken with the product owner (2026-12-28)

- Pages that miss something their spec requires are brought up to the spec in this change (list in `proposal.md`).
- Confirmation dialogs get explicit verb labels instead of „Odeslat“.
- The bugs found while drawing the wireframes are fixed here, each test first.
- Contradictions between specs (navigation scenarios, activation link validity, ORIS club key, naming of operations and roles, …) are decided one by one and handled by a separate proposal; this change implements the frontend texts and the bottom navigation decided there (tasks 3.3 and 5.7).
