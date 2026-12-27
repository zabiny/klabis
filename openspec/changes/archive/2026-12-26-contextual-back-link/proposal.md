# Proposal

## Why

Detail pages are opened from many places: lists, the calendar, the home page, notifications, groups or the synchronisation overview. Their back link "← Zpět na seznam" always leads to one fixed list, so the user loses the place they came from, including its filters. On the fee group page it even skips the fee type the group belongs to.

## What Changes

- The back link leads to the page the user came from, in the state they left it (filters, tab, month).
- The link is named after that page, for example "← Kalendář" or "← Jan Novák", instead of "← Zpět na seznam".
- Returning, by the back link or by the browser, does not create a new origin. The user therefore never circles between two pages.
- Opening a page from the main menu, or the own profile by the user name in the page header, forgets the origin: the page does not lead back to the one the user left.
- When the origin is not known (link from an e-mail, new tab, page reload), the link leads to the parent page and is named after it. For a fee group the parent is its membership fee type.
- Applies to every page that has a back link today. The breadcrumb of the membership fee type page, whose two links lead to the same place, is replaced by the back link.

```mermaid
flowchart LR
    K[Kalendář] -->|opens| E[Event detail]
    E -->|opens| M[Member detail]
    M -->|"← Event name"| E2[Event detail]
    E2 -->|"← Kalendář"| K2[Kalendář]
```

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `application-navigation`: adds requirements for the target, name and fallback of the back link.

## Impact

- Frontend only; no backend or API change. The fee group resource already offers the link to its fee type.
- Pages with a back link: event detail (read and edit), roll call, registered, transport and accommodation lists, member detail, free, training and legal guardian group detail, fee selection campaign, fee group, fee type, member fee history.
- Pages the user can come from have to provide their name.
- Existing requirements stay valid: "Returning from a campaign detail goes back to the membership fees page", "Returning from the fee page" (`membership-fees`) and "Removing The Viewed Resource Returns To Its List" (`application-navigation`).
- Builds on the split pages of `simplify-frontend-components` (PR #513, which also contains this proposal).
