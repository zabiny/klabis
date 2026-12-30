# Proposal

## Why

The mobile bottom navigation holds five everyday destinations ("Domů", "Kalendář", "Akce", "Finance", "Členové"). Everything else, groups and all administrative pages included, has no menu entry on mobile, so a user on a phone cannot get to those parts of the application from the menu. The mobile top bar is crowded at the same time: the page title shares it with the notification bell, theme switch, admin mode switch and logout.

## What Changes

- The mobile bottom navigation ends with a "Více" item. It opens a panel with every menu destination the user is authorized for that has no item of its own in the bar.
- Administrative destinations are included, under their own "Administrace" heading. The documented gap "administrative pages are reachable only on desktop" is closed.
- "Domů" leaves the mobile bottom navigation, so the bar stays at five items: "Kalendář", "Akce", "Finance", "Členové", "Více". The home page is reached through the club logo in the top bar, which is present on every page.
- The theme switch and logout move from the mobile top bar into "Více".
- The desktop sidebar and the desktop top bar do not change.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `application-navigation`: the mobile bottom navigation loses "Domů" and gains "Více"; administrative pages become reachable on mobile; the theme switch and logout are in "Více" on mobile; "Nastavení" is reachable from "Více" in addition to the "Notifikace" page.

## Impact

- Frontend: `BottomNavigation`, a new "Více" panel, `Layout` (mobile top bar), `Modal` (optional closing by a tap outside), labels.
- Backend and API: no change. The menu is driven by authorization-gated links that already exist.
- Documentation: `docs/smoke-test.md` (NAV-3 mobile navigation, AUTH-2 logout).
- Wireframes: [App Frame Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-App-Frame-Page-Wireframes), section 2.
