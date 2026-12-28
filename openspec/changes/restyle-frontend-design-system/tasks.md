Visual reference: Klabis Design System 2.0 (https://claude.ai/artifact/4vi94gMDiaGXCKtpMvuHjN) — component cards with READMEs and sample screens. Token values: `tokens.css` in this change folder (snapshot of the design system; its `[data-theme]` selectors map to the app's `.dark` class).

Every group ends green: `npm run lint`, unit tests and `npm run build`. One commit per group.

## 1. Tokens, brand file and font

- [ ] 1.1 Rewrite `colorContrast.test.ts` for the new token pairs (text on `bg`/`surface`/`surface-sunken`/`*-subtle`, `on-primary` on `primary` and `primary-hover`, `border-strong` and `focus-ring` 3 : 1) in light and dark mode; it fails against the current variables
- [ ] 1.2 Replace the variables in `index.css` with the design-system tokens (light under `:root`, dark under `.dark`), move brand colours to `src/theme/brand.css`, make 1.1 pass
- [ ] 1.3 Rename the colour keys in `tailwind.config.ts` to the token names (design D1), add radius, shadow, control-height and `num` (tabular numerals) utilities, drop the unused spacing aliases; keep temporary aliases for the old keys so pages still build
- [ ] 1.4 Add `@fontsource-variable/inter`, remove the three Google Fonts imports and the `display`/`mono` families
- [ ] 1.5 Update `colorClasses.test.ts` and `src/theme/designTokens.ts` / `DESIGN_TOKENS.md` to the new names

## 2. Component kit (`src/components/UI`)

- [ ] 2.1 Button and RowActionButton: variants primary, secondary, ghost, danger, danger-ghost; sizes sm/md/lg; loading state
- [ ] 2.2 Badge, Alert, Toast, Skeleton, Spinner, Tooltip, InfoHint per their design-system cards
- [ ] 2.3 Card, DetailRow (DescriptionList look), TabButton and PillGroup (Tabs / SegmentedControl look)
- [ ] 2.4 Form fields (`forms/*`: TextField, SelectField, CheckboxField, RadioGroup, SwitchField, FieldWrapper), FilterSelect, FilterCheckbox, FulltextSearchInput: label above, help or error below with icon, `border-strong`, focus ring, compact size
- [ ] 2.5 `MoneyInput`: tone (success/danger) and sign prefix, compact size, read-only with lock (MoneyInput card)
- [ ] 2.6 Write failing tests for `Modal`: Esc calls `onClose`, focus moves into the dialog and returns to the trigger; polyfill `showModal`/`close` in `setupTests.ts`
- [ ] 2.7 Rebuild `Modal` on `<dialog>` + `showModal()` with the same props (design D4), bottom-sheet styling below the mobile breakpoint; make 2.6 pass
- [ ] 2.8 HAL+FORMS field rendering (`KlabisFieldsFactory`, `HalNavigator2/halforms/*`, `HalFormsMultiSelect`) picks up the kit look; form grid one column on mobile, two on desktop

## 3. Layout and navigation

- [ ] 3.1 Sidebar and SidebarLink: club logo and name from `src/theme/brand.ts`, sections, active state, user block at the bottom (Sidebar card); entries and their gating unchanged
- [ ] 3.2 AppBar / top bar and Layout: content width, page padding; notification bell, theme switch and logout keep their places
- [ ] 3.3 BottomNavigation: BottomNav card look with the current entries
- [ ] 3.4 Page header (title, breadcrumbs or BackLink, meta, actions) used by `HalFormsPageLayout` and detail pages
- [ ] 3.5 ThemeToggle as a Světlý / Tmavý segmented control, behaviour unchanged
- [ ] 3.6 `KlabisTable`: header, rows, sort, pagination, empty and loading states; mobile `CardView` as list items (DataTable and ListItem cards)
- [ ] 3.7 Login, password setup, password expired, error, forbidden and not-found pages (ScreenLogin and EmptyState cards; contour motif only on login)
- [ ] 3.8 PWA theme colour, `index.html` theme-color, favicon and PWA icons in club colours

## 4. Pages by area

Replace raw palette classes (`text-zinc-*`, `bg-red-*`, …) and old token names with design-system tokens; compose from kit components; no content changes.

- [ ] 4.1 Home / dashboard and `UpcomingDeadlinesWidget` (ScreenDashboard, MobileDashboard)
- [ ] 4.2 Calendar month grid and calendar item detail (MonthCalendar card; four event categories stay distinguishable)
- [ ] 4.3 Events list, event detail with tabs, registrations, roll-call, accommodation/transport/registered lists, event types, category presets, print lists (ScreenEvents, ScreenEventDetail, ScreenEventEdit, MobileRegistration, MobileRollCall)
- [ ] 4.4 Members list and member detail, permissions dialog, legal guardians (ScreenMemberDetail, MobileMembers)
- [ ] 4.5 Finances and member accounts, transaction dialog with toned amount (ScreenFinance, Dialog card, MobileFinance)
- [ ] 4.6 Membership fees, groups, training groups, legal-guardian groups, tags, attendance overview
- [ ] 4.7 Notifications feed and settings, sync pages, application management, time travel (NotificationFeed card, ScreenSync)
- [ ] 4.8 Remove the temporary aliases from 1.3; confirm no raw palette class and no old token name remains (grep in `src/`)

## 5. Verification

- [ ] 5.1 Lint, all unit tests and `npm run build` pass; tests changed only mechanically (class names → roles/texts)
- [ ] 5.2 Playwright walk over every page on `localhost:3000` as `ZBM9000`, `ZBM9500` and `EXT0001`, light and dark, 1280 px and 390 px; fix visual defects found
- [ ] 5.3 Keyboard pass: Tab order and visible focus ring on every page type, dialogs close with Esc and return focus
- [ ] 5.4 Run the **E2E Tests** workflow on an image built from the branch; all feature files pass unchanged
