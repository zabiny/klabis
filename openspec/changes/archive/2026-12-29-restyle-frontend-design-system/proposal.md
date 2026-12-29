## Why

The frontend look grew page by page: a blue/teal palette unrelated to the club, three Google-hosted fonts, about 30 files with hard-coded Tailwind colours and a `Modal` without Esc or focus handling. The club agreed on a new design system, **Klabis Design System 2.0** (https://claude.ai/artifact/4vi94gMDiaGXCKtpMvuHjN), with club-red accent, Inter, light and dark mode and WCAG 2.2 AA tokens. This change moves the whole frontend onto it in one switch, before more pages are built on the old look.

## What Changes

- **Tokens.** Replace the colour, radius, shadow, spacing and type variables in `index.css` and `tailwind.config.ts` with the design-system tokens (`bg`, `surface`, `surface-sunken`, `text`, `text-muted`, `border`, `primary`, `primary-subtle`, `success`/`warning`/`danger`/`info` with `-subtle`, `focus-ring`, …), for light and dark mode. Rename the Tailwind colour names to the token names and update every usage. Club colours and logo live in one brand file so another club can swap them later.
- **No hard-coded colours.** Replace raw palette classes (`text-zinc-500`, `bg-red-600`, …) in all components and pages with tokens.
- **Font.** Inter, self-hosted through `@fontsource-variable/inter`; drop Plus Jakarta Sans, Space Grotesk and JetBrains Mono and the Google Fonts imports. Tabular numerals for amounts, dates and registration numbers.
- **UI components** in `components/UI` (Button, Badge, Alert, Toast, Card, Skeleton, Spinner, Tooltip, Toggle, TabButton, PillGroup, form fields, FilterSelect/FilterCheckbox, FulltextSearchInput, DetailRow, InfoHint) restyled to the design-system variants and sizes; `MoneyInput` restyled (tone, prefix, compact size, read-only with lock).
- **Modal** rebuilt on the native `<dialog>` element (`showModal()`), which brings focus trapping, Esc and focus return. Mobile keeps the same dialog content, shown as a bottom sheet.
- **Layout.** Sidebar, app bar, bottom navigation, page header, back link, `KlabisTable` (desktop table and mobile card view, pagination), calendar month grid and the login page restyled to the design-system screens. Sidebar entries, their order and their authorization rules stay as they are; the bottom navigation gets the five entries decided in `align-spec-contradictions`.
- **Page layouts and controls.** Every screen is re-arranged into design-system patterns (page header with actions, cards with description lists, tabs, filter bar, data table on desktop and list rows on mobile, dialog on desktop and bottom sheet on mobile) and uses the design-system controls for the same functions (for example the roll-call becomes a mobile-first list with a large presence toggle). The target layout of each of the 37 screens is a wireframe in Klabis Wireframes, listed in `pages.md`. Where the design system and a spec disagree, the spec wins.
- **Theme switch** restyled as a Světlý / Tmavý segmented control; the behaviour (saved choice, OS preference until chosen) is unchanged.
- **PWA and favicon**: theme colour and icons in the club colours.
- **Tests.** `colorContrast.test.ts` and `colorClasses.test.ts` rewritten against the new tokens; tests that assert old class names updated.

- **Pages brought up to their specs.** Where today's page misses something its spec already requires, the rebuilt page follows the spec: fee next to each category on the event detail (`event-categories`), trainers column on the training group list and no member section for trainees (`user-groups`), link from a calendar item to its event (`calendar-items`), reversal links and the „Stornováno“ mark on every reversed transaction (`member-accounts`), „Můj profil“ on the mobile dashboard (`dashboard`), legal guardians in the left column of the member detail (`members`).
- **Explicit confirm labels.** Confirmation dialogs submit with a verb naming the action („Zrušit akci“, „Smazat skupinu“, „Uzavřít kampaň“) instead of the generic „Odeslat“; missing Czech field labels (`trainers`, calendar item `startDate` / `endDate`) are added.
- **Bug fixes found while drawing the wireframes:** editing a fee group of a published campaign keeps its rules (backend null handling and the `rules` / `rulesSnapshot` mismatch), the login page shows the success message passed from password setup and link request, the raw-data toggle is shown only to administrators.

Not in this change (separate proposals later): the mobile "Více" menu, roll-call search and filter for unmarked members, global search in the top bar and any other design-system sample content no spec describes; contradictions between specs, which are decided one by one and get their own proposal.

## No Behavior Change Justification

The change touches how existing screens look and how their content is arranged. Apart from the additions named below and the texts and bottom navigation specified by `align-spec-contradictions`, no page gains or loses data, actions, fields, navigation entries or permissions, and no API call changes. Design-system sample content that no spec describes (listed at the end of `pages.md`) is left out. The few additions (category fees, trainers column, calendar link, reversal links, mobile „Můj profil“) and the bug fixes only make the app do what its specs already say; button texts and field labels are not specified.

**Specs reviewed:**
- `openspec/specs/application-navigation/spec.md` — the sidebar keeps its entries, order, authorization gating and the desktop/mobile split. The bottom navigation gets the five entries defined by `align-spec-contradictions`; that change owns the spec, this one only implements it.
- Texts decided in `align-spec-contradictions` (items 5, 6, 8, 9) are implemented here, because these screens are rewritten anyway.
- `openspec/specs/non-functional-requirements/spec.md` — unaffected: the 4.5 : 1 text contrast, visible hover and accessible field labels stay required; the new tokens are checked against them by the rewritten contrast test.
- `openspec/specs/events/spec.md` — unaffected: the calendar keeps four distinguishable event categories (the spec leaves the exact colours to the theme).
- `openspec/specs/member-accounts/spec.md`, `membership-fees/spec.md`, `events/spec.md`, `members/spec.md` — unaffected: amounts are entered and shown by the same `MoneyInput` and formatting rules; only their styling changes.
- `openspec/specs/users-authentication/spec.md` — unaffected: the login form keeps its fields and flow.

**Why no spec update is needed:** the specs describe what users can see and do, not colours, fonts or spacing. Esc and focus trapping in dialogs are accessibility defaults of the native `<dialog>` element; no spec describes how a dialog closes, and every existing way of closing (button, backdrop) keeps working.

## Impact

- `frontend/src/index.css`, `tailwind.config.ts`, `src/theme/*`, `index.html`, `vite.config.ts` (PWA colours), `public/` icons.
- `frontend/src/components/**` and `frontend/src/pages/**`: markup and class names of every screen (layout per wireframe), plus the `Modal` internals.
- `package.json`: add `@fontsource-variable/inter`; no other dependency changes (Tailwind stays on 3, no Radix).
- Unit tests that query old class names; E2E tests change only where `align-spec-contradictions` changed a text.
- One big-bang switch: the old look is removed in the same change.
