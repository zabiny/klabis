# Design

## Context

See `proposal.md` for the motivation. Current state:

- `Layout` renders `BottomNavigation` below the `md` breakpoint (768 px) and `Sidebar` from it up. Both get the same `menuItems` from `useRootNavigation`, each with a `section` (`main`, `admin`, `personal`).
- `BottomNavigation` shows "Domů" and a fixed list of rels (`calendar`, `events`, `account`, `members`). Everything else in `menuItems` is dropped.
- The mobile top bar carries the club logo (link to `/`), page title, application time indicator, notification bell, theme switch, admin mode switch and logout.
- `Modal` is already a bottom sheet below `md`, with focus handling and Escape. It deliberately does not close on a click outside, because that would lose typed input.
- The root resource gives every logged-in user the `calendar` and `settings` links.
- `useActiveMenuHref` finds the active entry by comparing the address with the `href` of the entries. It finds none on `/event-settings/*` other than the first tab, `/fee-selection-campaigns/:id`, `/membership-fee-groups/:id` and `/legal-guardians/:id`.

## Goals / Non-Goals

**Goals:**

- The bar tells the user where they are on every page that belongs to a menu destination.
- Every destination of the desktop sidebar is reachable on mobile, including destinations added later, without a list to maintain.
- Logout does not depend on the menu being loaded.

**Non-Goals:**

- Changes in the desktop sidebar beyond the marking of the active entry (D7), or in the desktop top bar.
- Layout changes of administrative pages for small screens. Lists already switch to cards below 640 px; problems found on a particular page get their own change.
- Moving the notification bell, application time indicator or admin mode switch out of the mobile top bar.
- Adding "Můj profil" to "Více". It stays on the home page.

## Decisions

### D1: "Více" replaces "Domů" in the bar

The default bar is "Akce, Finance, Členové, Kalendář, Více". "Kalendář" comes last because it has the lowest priority of the four: upcoming events are also on the home page and in the event list. The order of the desktop sidebar does not change. Six items would leave about 52 px per item on a 320 px phone, less than the 56 px highlight of the active icon. The home page is the one destination that already has another entry on every page: the logo in the top bar.

Alternatives rejected: six items (too narrow); "Členové" moved to "Více" as in the design-system sample (puts an everyday destination one tap further, while "Domů" would duplicate the logo).

### D2: The current page takes the place before "Více"

"Domů" is an item of the mobile navigation only, placed before the items of the root resource; the shared menu data and the desktop sidebar do not contain it. The bar and the panel are both derived from one list and the active destination:

1. The default bar is the items of `BOTTOM_NAV_RELS` the user has.
2. When the active destination is not among them, it replaces the last one, normally "Kalendář", which every user has.
3. "Více" offers "Domů" and all `main` and `admin` items that are not in the bar after step 2, in the order they arrive. `personal` items are left out, as in the sidebar.

| Current page | Bar | Moved to "Více" |
|---|---|---|
| Event list | **Akce**, Finance, Členové, Kalendář, Více | – |
| Home page | Akce, Finance, Členové, **Domů**, Více | Kalendář |
| Group detail | Akce, Finance, Členové, **Skupiny**, Více | Kalendář |
| Notifications | Akce, Finance, Členové, Kalendář, Více | – (no menu destination) |

The bar is a function of the address only. Nothing is remembered: after the user leaves the page, the default returns, and the other items never move. A new link in the root resource appears in "Více" by itself, already filtered by authorization.

Alternatives rejected: replacing the first item (the page would appear at the far end from "Více", where it was opened, and with "Kalendář" first the replaced item would be the most prominent one); marking "Více" as active instead (does not tell the user where they are); keeping the last opened page in the bar (state to store, and the bar would differ between visits); an explicit list of rels for "Více" (forgetting to extend it would bring back the gap this change closes).

Long names ("Tréninkové skupiny", "Členské příspěvky") are cut with an ellipsis in the bar, as `BottomNavigation` does today. The full name is in the title of the top bar and stays the accessible name of the item.

### D3: A bottom sheet built on `Modal`

A new component `MorePanel` in `components/navigation` uses `Modal`, which gives the sheet, focus trap, Escape and return of the focus. The open state is local to `BottomNavigation`. When the viewport grows over the breakpoint, `BottomNavigation` unmounts and the panel goes with it.

`Modal` gains an optional property that closes it by a tap outside, off by default, so that forms keep today's behaviour. "Více" holds no typed input and turns it on.

The panel has no address and adds no entry to the browser history. Browsers that map the system back gesture to closing a dialog close it; elsewhere the gesture leaves the page, as with every other dialog of the application.

Alternative rejected: a page `/more`. The user would leave the current page, and the address would need a meaning on desktop.

### D4: Panel content

| Part | Content | Shown |
|---|---|---|
| Everyday destinations | "Domů" and `main` items that are not in the bar | when there are any |
| "Administrace" | `admin` items that are not in the bar | when there are any |
| "Vzhled" | `ThemeToggle` in its `segmented` variant | always |
| "Odhlásit" | logout button in the danger style, last, separated from the destinations | always |

Rows are at least 44 px high. Icons come from `getNavIcon`. Destination links carry `MENU_NAVIGATION_STATE`, so they start a new path like the rest of the main menu. Choosing a destination closes the panel. Changing the theme leaves it open.

### D5: "Více" is always in the bar

"Více" is rendered next to the loading, error and empty states of the bar, not instead of them. Otherwise a failed menu request would leave a mobile user without logout. In these states the panel shows only "Domů", the theme and logout.

### D6: "Více" is a button

"Více" opens a dialog, so it is a button with `aria-haspopup="dialog"` and `aria-expanded`, not a link. It is never marked as the current page, because the current page is always in the bar. For the same reason the panel has no active row.

### D7: Pages outside the address of their entry

The bar can show the current page only when its destination is known. `useActiveMenuHref` gets a small table of further addresses belonging to an entry, used only when the user has that entry:

| Entry | Further addresses |
|---|---|
| `event-settings` | `/event-settings` |
| `membership-fees` | `/fee-selection-campaigns`, `/membership-fee-groups` |
| `legalGuardianGroups` | `/legal-guardians` |
| `settings` | `/settings` |

"Domů" matches only the addresses of the home page itself, `/` and `/index.html`. The table corrects the desktop sidebar as well, which marks nothing on these pages today.

Alternative rejected: deriving the destination from the back link. It leads to where the user came from, not to the destination the page belongs to.

## UI wireframes

[App Frame Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-App-Frame-Page-Wireframes), section 2 "Mobilní shell":

- 2a: top bar and default bottom bar
- 2b: limited menu, loading and error state, each with "Více"
- 2c: "Více" opened by an administrator on the event list
- 2d: "Více" opened by a regular member on the group list
- 2e: group list with "Skupiny" before "Více"
- 2f: home page with "Domů" before "Více"
- 2g: long name before "Více" at 320 px

The order of administrative destinations in the wireframes is illustrative; the order of the desktop sidebar applies (D2). The menu and the bars are drawn only on this page; wireframes of the other pages contain only their own content.

## Glossary

| Term | Meaning |
|---|---|
| "Více" | Last item of the mobile bottom navigation; opens the panel with the destinations that are not in the bar |
| Default bar | Items of the bottom navigation when the current page belongs to one of them or to no menu destination |

## Risks / Trade-offs

- [Risk] The application opens on the home page, where "Domů" replaces "Kalendář", so the calendar is two taps away right after start. → Accepted by the product owner: the home page and the event list show the upcoming events too.
- [Risk] One item of the bar changes between pages. → It is always the one before "Více"; the other four never move.
- [Risk] Users used to "Domů" in the bar do not find the way home. → It is in "Více" and under the logo on every page.
- [Risk] Logout is one tap further on mobile. → Accepted; it is rarely used on a personal phone and can no longer be hit by mistake next to the bell.
- [Risk] Administrative pages were designed mainly for desktop and some may be awkward on a phone. → Every administrative page is opened at 375 px in the integration check; findings become separate changes.
- [Trade-off] The admin mode switch stays in the mobile top bar, which remains slightly fuller for system administrators.
