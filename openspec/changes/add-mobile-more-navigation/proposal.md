# Proposal

## Why

The mobile bottom navigation holds five everyday destinations ("Domů", "Kalendář", "Akce", "Finance", "Členové"). Everything else, groups and all administrative pages included, has no menu entry on mobile, so a user on a phone cannot get to those parts of the application from the menu. The mobile top bar is crowded at the same time: the page title shares it with the notification bell, theme switch, admin mode switch and logout.

## What Changes

- The mobile bottom navigation ends with a "Více" item. It opens a panel with "Domů" and every menu destination the user is authorized for that is not in the bar.
- Administrative destinations are included, under their own "Administrace" heading. The documented gap "administrative pages are reachable only on desktop" is closed.
- "Domů" leaves the default items of the bar, so the bar stays at five items: "Kalendář", "Akce", "Finance", "Členové", "Více". The home page is reached through the club logo in the top bar and through "Více".
- The bar always contains the current page: a page opened from "Více", or the home page, takes the first place in the bar and the replaced item ("Kalendář") moves to "Více" until the user leaves that page.
- The main menu marks the right entry also on tabs and detail pages where none is marked today (other tabs of event settings, fee selection campaigns, fee groups). This applies to the desktop sidebar too.
- The theme switch and logout move from the mobile top bar into "Více".
- Apart from that, the desktop sidebar and top bar do not change.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `application-navigation`: the mobile bottom navigation loses "Domů", gains "Více" and always shows the current page; the active entry is marked on all pages of a destination; administrative pages become reachable on mobile; the theme switch and logout are in "Více" on mobile; "Nastavení" is reachable from "Více" in addition to the "Notifikace" page.

## Impact

- Frontend: `BottomNavigation`, a new "Více" panel, `useActiveMenuHref` (also used by the desktop sidebar), `Layout` (mobile top bar), `Modal` (optional closing by a tap outside), labels.
- Backend and API: no change. The menu is driven by authorization-gated links that already exist.
- Documentation: `docs/smoke-test.md` (NAV-3 mobile navigation, AUTH-2 logout).
- Wireframes: [App Frame Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-App-Frame-Page-Wireframes), section 2.
