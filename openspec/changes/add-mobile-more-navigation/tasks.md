# Tasks

Frontend only. Every group ends with green lint, build and frontend tests.

## 1. Groups and settings reachable from "Více"

- [ ] 1.1 Write failing tests: the bar shows "Kalendář, Akce, Finance, Členové, Více" without "Domů"; "Více" opens a panel offering "Skupiny" and "Nastavení" and none of the destinations of the bar; choosing one opens its page, closes the panel and starts a new path; the close button, Escape and a tap outside close the panel. Verify: they fail because "Více" does not exist.
- [ ] 1.2 Write a failing test of `Modal`: a click outside closes it only when the new property is on; a click inside never does. Verify: it fails.
- [ ] 1.3 Implement the `Modal` property, `MorePanel` and the "Více" item, remove "Domů" from the bar (D1–D3), add the labels. Verify: tests from 1.1 and 1.2 pass; tests of the bar that expected "Domů" are updated to the spec.
- [ ] 1.4 Write a failing test, then implement the active state (D6): a group detail marks "Více" and, in the panel, "Skupiny"; the event list marks only "Akce"; the home page marks nothing. Verify: the test passes.

## 2. Administration reachable from "Více"

- [ ] 2.1 Write failing tests: a user with administrative destinations sees them under "Administrace" in the order of the sidebar; a user without them sees no heading; a destination with an unknown rel appears in the panel. Verify: they fail.
- [ ] 2.2 Add the "Administrace" part (D2, D4). Verify: tests from 2.1 pass.
- [ ] 2.3 Update NAV-3 in `docs/smoke-test.md` to the new bar and "Více". Verify: the steps match the running application at 375 × 812 px.

## 3. Theme and logout in "Více"

- [ ] 3.1 Write failing tests: on mobile the top bar has no theme switch and no logout and the panel has both; changing the theme keeps the panel open; "Odhlásit" logs out; with the menu loading, failed or empty, "Více" is present and offers both; on desktop the top bar keeps both. Verify: they fail.
- [ ] 3.2 Move the theme switch and logout (D4, D5) and remove the code of the mobile top bar that is no longer used, including the `icon` variant of `ThemeToggle` if nothing else uses it. Verify: tests from 3.1 pass.
- [ ] 3.3 Extend AUTH-2 in `docs/smoke-test.md` with logout on mobile. Verify: the steps match the running application.

## 4. Integration check

- [ ] 4.1 Run the full E2E suite. Verify: green.
- [ ] 4.2 In the running application at 375 px and 320 px, in light and dark mode, go through "Více" as `ZBM9000`, `ZBM9500` and `EXT0001` and open every offered page. Verify: every page opens and the panel matches the wireframes; layout problems of the opened pages are listed for separate changes.
