Visual reference: Klabis Design System 2.0 (https://claude.ai/artifact/4vi94gMDiaGXCKtpMvuHjN) — component cards with READMEs and sample screens. Layout reference: the wireframe of each screen in Klabis Wireframes, mapped in `pages.md`; the spec wins over both. Token values: `tokens.css` in this change folder (snapshot of the design system; its `[data-theme]` selectors map to the app's `.dark` class).

Every group ends green: `npm run lint`, unit tests and `npm run build`. One commit per group.

## 1. Tokens, brand file and font

- [x] 1.1 Rewrite `colorContrast.test.ts` for the new token pairs (text on `bg`/`surface`/`surface-sunken`/`*-subtle`, `on-primary` on `primary` and `primary-hover`, `border-strong` and `focus-ring` 3 : 1) in light and dark mode; it fails against the current variables
- [x] 1.2 Replace the variables in `index.css` with the design-system tokens (light under `:root`, dark under `.dark`), move brand colours to `src/theme/brand.css`, make 1.1 pass
- [x] 1.3 Rename the colour keys in `tailwind.config.ts` to the token names (design D1), add radius, shadow, control-height and `num` (tabular numerals) utilities, drop the unused spacing aliases; keep temporary aliases for the old keys so pages still build
- [x] 1.4 Add `@fontsource-variable/inter`, remove the three Google Fonts imports and the `display`/`mono` families
- [x] 1.5 Update `colorClasses.test.ts` and `src/theme/designTokens.ts` / `DESIGN_TOKENS.md` to the new names

## 2. Component kit (`src/components/UI`)

- [x] 2.1 Button and RowActionButton: variants primary, secondary, ghost, danger, danger-ghost; sizes sm/md/lg; loading state
- [x] 2.2 Badge, Alert, Toast, Skeleton, Spinner, Tooltip, InfoHint per their design-system cards
- [x] 2.3 Card, DetailRow (DescriptionList look), TabButton and PillGroup (Tabs / SegmentedControl look)
- [x] 2.4 Form fields (`forms/*`: TextField, SelectField, CheckboxField, RadioGroup, SwitchField, FieldWrapper), FilterSelect, FilterCheckbox, FulltextSearchInput: label above, help or error below with icon, `border-strong`, focus ring, compact size
- [x] 2.5 `MoneyInput`: tone (success/danger) and sign prefix, compact size, read-only with lock (MoneyInput card)
- [x] 2.6 Write failing tests for `Modal`: Esc calls `onClose`, focus moves into the dialog and returns to the trigger; polyfill `showModal`/`close` in `setupTests.ts`
- [x] 2.7 Rebuild `Modal` on `<dialog>` + `showModal()` with the same props (design D4), bottom-sheet styling below the mobile breakpoint; make 2.6 pass
- [x] 2.8 HAL+FORMS field rendering (`KlabisFieldsFactory`, `HalNavigator2/halforms/*`, `HalFormsMultiSelect`) picks up the kit look; form grid one column on mobile, two on desktop

## 3. Layout and navigation

- [x] 3.1 Sidebar and SidebarLink per the App Frame wireframe: club logo and name from `src/theme/brand.ts`, sections, active state; entries and their gating unchanged
- [x] 3.2 AppBar / top bar and Layout per the App Frame wireframe: content width, page padding; notification bell, theme switch, user name and logout keep their places
- [x] 3.3 BottomNavigation: BottomNav card look with exactly „Domů, Kalendář, Akce, Finance, Členové“; groups leave the bar (`align-spec-contradictions` item 1)
- [x] 3.4 Page header (title, breadcrumbs or BackLink, meta, actions) used by `HalFormsPageLayout` and detail pages
- [x] 3.5 ThemeToggle as a Světlý / Tmavý segmented control, behaviour unchanged
- [x] 3.6 `KlabisTable`: header, rows, sort, pagination, empty and loading states; mobile `CardView` as list items (DataTable and ListItem cards)
- [x] 3.7 PWA theme colour, `index.html` theme-color, favicon and PWA icons in club colours

## 4. Pages by area

Rebuild each screen to its wireframe (`pages.md`): design-system patterns and controls, same content and actions; replace raw palette classes and old token names with tokens. Desktop and mobile variants as drawn.

- [x] 4.1 Přehled (screen 5)
- [x] 4.2 Kalendář and detail položky kalendáře (screens 6–7; mobile day list)
- [x] 4.3 Akce list (screen 8)
- [x] 4.4 Detail akce with inline edit, registration dialog / bottom sheet and excuse/unregister dialogs (screen 9)
- [x] 4.5 Správa přihlášek, Prezenčka (mobile first, presence toggle only) and the three print lists (screens 10–14)
- [x] 4.6 Nastavení akcí tabs (screen 15)
- [x] 4.7 Členové, Detail člena with edit mode and its dialogs (screens 16–17)
- [x] 4.8 Účet člena with transaction and reversal dialogs, Historie příspěvků, Detail zákonného zástupce (screens 18–19, 26)
- [x] 4.9 Skupiny, tréninkové skupiny, skupiny zákonných zástupců with details and dialogs (screens 20–25)
- [x] 4.10 Členské příspěvky and their detail pages, Přehled účasti, Štítky (screens 27–32)
- [x] 4.11 Notifikace, Nastavení notifikací, Synchronizace, Správa aplikace, Obecná HAL stránka, přihlášení a chybové stránky (screens 1–4, 33–37)
- [x] 4.12 Remove the temporary aliases from 1.3; confirm no raw palette class and no old token name remains (grep in `src/`)

## 5. Spec alignment, texts and fixes

- [x] 5.1 Failing backend test: editing a fee group of a published campaign without sending `rules` keeps the snapshot rules; fix the null handling in `FeeSelectionCampaignManagementService.editGroupSnapshot` / `MembershipFeesRequestMapper` and the `rules` vs `rulesSnapshot` mismatch in the edit form
- [x] 5.2 Failing test: `LoginPage` shows the success message passed from password setup and link request; make it pass
- [x] 5.3 Failing test: the raw-data toggle is hidden for non-administrators; restore the role check in `RawDataViewToggle`
- [x] 5.4 Failing test: a reversed transaction shows „Stornováno“ and a link to its reversal even when the reversal is on another page of the table; reversal shows a link to the original
- [x] 5.5 Event detail shows the fee next to each category; training group list shows trainers; trainees do not see the member section; calendar item links to its event; mobile dashboard shows „Můj profil“; member detail shows legal guardians in the left column; member edit mode shows the „Admin — editace všech polí“ badge the members spec requires (each with a page test)
- [x] 5.6 Confirmation dialogs use explicit verb labels; add the missing Czech labels for `trainers`, `startDate`, `endDate`
- [x] 5.7 Texts decided in `align-spec-contradictions`: „Správa oprávnění“ (item 5); „Vklad“ / „Platba“ in the transaction dialog title, tabs, buttons, history types and type filter (item 6); „správce skupiny“ in all free-group texts, „trenér“ for training groups (item 8); „Uzávěrka výběru“ and „Změnit uzávěrku“ incl. error messages (item 9); update the affected unit and E2E tests

## 6. Verification

- [x] 6.1 Lint, all unit tests and `npm run build` pass; tests changed only mechanically (class names → roles/texts)
- [ ] 6.2 Playwright walk over every page on `localhost:3000` as `ZBM9000`, `ZBM9500` and `EXT0001`, light and dark, 1280 px and 390 px; fix visual defects found
- [ ] 6.3 Keyboard pass: Tab order and visible focus ring on every page type, dialogs close with Esc and return focus
- [x] 6.4 Run the **E2E Tests** workflow on an image built from the branch; all feature files pass unchanged (run locally 2026-12-29 against the branch: 112/112 passed; the CI workflow needs a published image)

## Handoff (2026-12-29)

Done: groups 1–5, 6.1, 6.4 (local), whole-branch review with fixes. Open: 6.2 Playwright walk over all pages (users ZBM9000 / ZBM9500 / EXT0001, light/dark, 1280/390 px) and 6.3 keyboard pass; then sync/archive this change together with `align-spec-contradictions` (its bottom-nav and text items are implemented here; its own backend items 3 neutral activation response and 4 „Nahradit klíč“ are not implemented yet). `add-mobile-more-navigation` is a proposal only.
