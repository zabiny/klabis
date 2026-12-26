# Tasks

Start after `simplify-frontend-components` (PR #513) is merged. Every group ends with green lint, build and frontend tests.

## 1. Event opened from the calendar and the event list

- [x] 1.1 Write failing tests through the router with real pages: calendar → event → back keeps the month, tab switch keeps the link, direct opening leads to "← Akce". Verify: they fail because the link leads to a fixed list.
- [x] 1.2 Add `NavigationOriginProvider`, `usePageTitle` and `BackLink` (D1–D3), use them on the calendar, event list and event detail in read and edit mode. Verify: tests from 1.1 pass.
- [x] 1.3 Describe `BackLink` and `usePageTitle` in the `hal-navigator-patterns` skill. Verify: the description matches the code.

## 2. Members and groups

- [x] 2.1 Write failing tests: filtered member list → member → back keeps the filter; legal guardian group → member shows the group name; calendar → event → member and step-by-step return, by the link and by the browser. Verify: they fail.
- [x] 2.2 Use `BackLink` on member detail and on free, training and legal guardian group detail; announce titles on these pages and their lists. Verify: tests from 2.1 pass.

## 3. Lists of an event

- [x] 3.1 Write failing tests for the link of the transport, accommodation and registered lists and the roll call, opened from the event and directly. Verify: they fail.
- [x] 3.2 Use `BackLink` on these pages; on the printable lists it stays hidden in print. Verify: tests from 3.1 pass.

## 4. Membership fees

- [x] 4.1 Write failing tests: fee type → fee group → back; fee group opened directly leads to its fee type; campaign detail and member fee history return as before. Verify: the first two fail.
- [x] 4.2 Use `BackLink` on the fee group, fee type (instead of the breadcrumb), campaign and fee history pages; remove `backToList` and `backToMember`. Verify: tests from 4.1 pass and no use of the labels remains.

## 5. Other pages the user can come from

- [x] 5.1 Write failing tests: home page → event shows the name of the home page; an error page is skipped as an origin. Verify: they fail.
- [x] 5.2 Announce titles on the remaining pages (home, notifications, synchronisation, attendance overview, finance, calendar item, registration management, legal guardian, settings, tags). Verify: tests from 5.1 pass; every route in `App.tsx` with its own page announces a title.

## 6. Main menu forgets the origin

- [x] 6.1 Write failing tests: a page with a back link opened from the main menu leads to its parent page, not to the page the user left; the same page opened again from the menu loses its origin. Verify: they fail.
- [x] 6.2 Mark the navigation of the main menu (desktop and mobile) and give its entry no origin (D1); describe it in the `hal-navigator-patterns` skill. Verify: tests from 6.1 pass.
- [x] 6.3 The user name in the page header forgets the origin too. Verify: a failing test first (calendar → user name → "← Členové"), then it passes.

## 7. Integration check

- [x] 7.1 Add an E2E scenario calendar → event → step-by-step return and run the full E2E suite. Verify: green.
