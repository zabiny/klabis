# Design

## Context

See `proposal.md` for the motivation. Current state:

- `Layout` renders `BottomNavigation` below the `md` breakpoint (768 px) and `Sidebar` from it up. Both get the same `menuItems` from `useRootNavigation`, each with a `section` (`main`, `admin`, `personal`).
- `BottomNavigation` shows "Domů" and a fixed list of rels (`calendar`, `events`, `account`, `members`). Everything else in `menuItems` is dropped.
- The mobile top bar carries the club logo (link to `/`), page title, application time indicator, notification bell, theme switch, admin mode switch and logout.
- `Modal` is already a bottom sheet below `md`, with focus handling and Escape. It deliberately does not close on a click outside, because that would lose typed input.
- The root resource gives every logged-in user the `settings` link, so "Více" is never without a destination.

## Goals / Non-Goals

**Goals:**

- Every destination of the desktop sidebar is reachable on mobile, including destinations added later, without a list to maintain.
- Logout does not depend on the menu being loaded.

**Non-Goals:**

- Changes in the desktop sidebar or the desktop top bar.
- Layout changes of administrative pages for small screens. Lists already switch to cards below 640 px; problems found on a particular page get their own change.
- Moving the notification bell, application time indicator or admin mode switch out of the mobile top bar.
- Adding "Můj profil" to "Více". It stays on the home page.

## Decisions

### D1: "Více" replaces "Domů" in the bar

The bar is "Kalendář, Akce, Finance, Členové, Více". Six items would leave about 52 px per item on a 320 px phone, less than the 56 px highlight of the active icon. The home page is the one destination that already has another entry on every page: the logo in the top bar.

Alternatives rejected: six items (too narrow); "Členové" moved to "Více" as in the design-system sample (puts an everyday destination one tap further, while "Domů" would duplicate the logo).

### D2: The content is what the bar does not show

"Více" offers the `main` and `admin` items of `menuItems` whose rel is not in `BOTTOM_NAV_RELS`, in the order they arrive. `personal` items are left out, as in the sidebar. A new link in the root resource therefore appears in "Více" by itself, already filtered by authorization.

Alternative rejected: an explicit list of rels for "Více". Forgetting to extend it would bring back the gap this change closes.

### D3: A bottom sheet built on `Modal`

A new component `MorePanel` in `components/navigation` uses `Modal`, which gives the sheet, focus trap, Escape and return of the focus. The open state is local to `BottomNavigation`. When the viewport grows over the breakpoint, `BottomNavigation` unmounts and the panel goes with it.

`Modal` gains an optional property that closes it by a tap outside, off by default, so that forms keep today's behaviour. "Více" holds no typed input and turns it on.

The panel has no address and adds no entry to the browser history. Browsers that map the system back gesture to closing a dialog close it; elsewhere the gesture leaves the page, as with every other dialog of the application.

Alternative rejected: a page `/more`. The user would leave the current page, and the address would need a meaning on desktop.

### D4: Panel content

| Part | Content | Shown |
|---|---|---|
| Everyday destinations | `main` items without an item in the bar (today "Skupiny", "Nastavení") | when there are any |
| "Administrace" | `admin` items | when there are any |
| "Vzhled" | `ThemeToggle` in its `segmented` variant | always |
| "Odhlásit" | logout button in the danger style, last, separated from the destinations | always |

Rows are at least 44 px high. Icons come from `getNavIcon`. Destination links carry `MENU_NAVIGATION_STATE`, so they start a new path like the rest of the main menu. Choosing a destination closes the panel, also when that page is already displayed. Changing the theme leaves it open.

### D5: "Více" is always in the bar

"Více" is rendered next to the loading, error and empty states of the bar, not instead of them. Otherwise a failed menu request would leave a mobile user without logout. In these states the panel shows only the theme and logout.

### D6: Active state

"Více" is a button that opens a dialog, not a link, so it carries `aria-haspopup="dialog"` and `aria-expanded`. It gets the active look when the active destination given by `useActiveMenuHref` is one of those in the panel. In the panel, that destination is marked with `aria-current="page"`, as in the sidebar. On the home page no item is active.

## UI wireframes

[App Frame Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-App-Frame-Page-Wireframes), section 2 "Mobilní shell":

- 2a: top bar and bottom bar
- 2b: limited menu, loading and error state, each with "Více"
- 2c: "Více" opened by an administrator
- 2d: "Více" opened by a regular member
- 2e: "Více" active on the group list
- 2f: home page, nothing active

The order of administrative destinations in the wireframes is illustrative; the order of the desktop sidebar applies (D2). Mobile artboards of other pages still show the old bars; section 2 takes precedence.

## Glossary

| Term | Meaning |
|---|---|
| "Více" | Last item of the mobile bottom navigation; opens the panel with everything that has no item of its own in the bar |

## Risks / Trade-offs

- [Risk] Users used to "Domů" in the bar do not notice that the logo leads home. → The logo is on every page at the same place; the installed application also opens on the home page.
- [Risk] Logout is one tap further on mobile. → Accepted; it is rarely used on a personal phone and can no longer be hit by mistake next to the bell.
- [Risk] Administrative pages were designed mainly for desktop and some may be awkward on a phone. → Every administrative page is opened at 375 px in the integration check; findings become separate changes.
- [Trade-off] The admin mode switch stays in the mobile top bar, which remains slightly fuller for system administrators.
