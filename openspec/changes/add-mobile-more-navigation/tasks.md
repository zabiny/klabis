# Tasks

Frontend only. Every group ends with green lint, build and frontend tests.

## 1. Active entry known on every page of a destination

- [x] 1.1 Write failing tests for the sidebar: "Nastavení akcí" is active on every tab of event settings, "Členské příspěvky" on a campaign and on a fee group, "Zákonní zástupci" on a legal guardian; nothing is active there for a user without the entry, nor on "Notifikace". Verify: the first four fail.
- [x] 1.2 Add the table of further addresses to `useActiveMenuHref` (D7). Verify: tests from 1.1 and the existing tests of the active entry pass.

## 2. "Více" with everyday destinations

- [x] 2.1 Write failing tests on the event list: the bar shows "Akce, Finance, Členové, Kalendář, Více"; "Více" offers "Domů", "Skupiny" and "Nastavení" and none of the destinations of the bar; choosing one opens its page, closes the panel and starts a new path; the close button, Escape and a tap outside close the panel. Verify: they fail because "Více" does not exist.
- [x] 2.2 Write a failing test of `Modal`: a click outside closes it only when the new property is on; a click inside never does. Verify: it fails.
- [x] 2.3 Implement the `Modal` property, `MorePanel` and the "Více" item, add "Domů" to the menu model instead of the fixed link in the bar (D1–D3, D6), add the labels. Verify: tests from 2.1 and 2.2 pass; the desktop sidebar shows no "Domů" entry.

## 3. Current page in the bar

- [x] 3.1 Write failing tests: the rows of the table in D2, including what "Více" offers in each; leaving the group list for the event list returns "Kalendář"; for a user without some of the default destinations the last one they have is replaced; exactly one item of the bar is active on every page with a menu destination. Verify: they fail.
- [x] 3.2 Implement the replacement of the last default item (D2). Verify: tests from 3.1 pass.

## 4. Administration reachable from "Více"

- [x] 4.1 Write failing tests: a user with administrative destinations sees them under "Administrace" in the order of the sidebar; a user without them sees no heading; a destination with an unknown rel appears in the panel; an open administrative page is in the bar and not in the panel. Verify: they fail, except the guards that the derived list of 2.3 already satisfies (no heading without administrative destinations, an unknown rel of the main section).
- [x] 4.2 Add the "Administrace" part (D4). Verify: tests from 4.1 pass.
- [x] 4.3 Update NAV-3 in `docs/smoke-test.md` to the new bar and "Více". Verify: the steps match the running application at 375 × 812 px.

## 5. Theme and logout in "Více"

- [ ] 5.1 Write failing tests: on mobile the top bar has no theme switch and no logout and the panel has both; changing the theme keeps the panel open; "Odhlásit" logs out; with the menu loading, failed or empty, "Více" is present and offers "Domů" and both; on desktop the top bar keeps both. Verify: they fail.
- [ ] 5.2 Move the theme switch and logout (D4, D5) and remove the code of the mobile top bar that is no longer used, including the `icon` variant of `ThemeToggle` if nothing else uses it. Verify: tests from 5.1 pass.
- [ ] 5.3 Extend AUTH-2 in `docs/smoke-test.md` with logout on mobile. Verify: the steps match the running application.

## 6. Integration check

- [ ] 6.1 Run the full E2E suite. Verify: green.
- [ ] 6.2 In the running application at 375 px and 320 px, in light and dark mode, go through "Více" as `ZBM9000`, `ZBM9500` and `EXT0001` and open every offered page. Verify: every page opens, is shown as the active item of the bar and the panel matches the wireframes; layout problems of the opened pages are listed for separate changes.
