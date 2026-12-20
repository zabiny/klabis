# Proposal

## Why

The event detail page mixes the event overview, the event settings, the member's own registration and the shared services into one long page with all actions crammed into the top bar. The application review (2026-12-20) asked for a clearer page: a short overview on top, the member's own registration next to it, and the registrations, transport and accommodation each on their own tab together with the actions that belong to them. The coordinator also needs the shared services summary to answer one question at a glance: does everybody have a place, and if not, how many places are missing.

## What Changes

- The top of the event detail page becomes an overview without tabs: "Informace o akci", "Uzávěrky přihlášek" and "Společné služby".
- The event settings rows disappear from "Informace o akci": transport mode, bus capacity, number of substitutes, shared accommodation offer, accommodation capacity, SI usage and SI card rental. They are shown only in the event edit form. Date, place, organiser, website, categories (and the other informational rows) stay.
- A member registered for the event sees a second column "Moje přihláška" next to the overview, also after the registration deadline: their registration, the state "omluven" and the actions "Upravit přihlášku", "Odhlásit", "Omluvit" and "Zrušit omluvenku" (each when allowed), moved there from the top bar. A member who is not registered sees one column as today.
- The header keeps the actions on the whole event: "Upravit", "Zrušit akci", "Upravit štítky", "Publikovat", "Přihlásit se", "Prezenčka".
- Under the overview a tab bar offers:
  - **"Přihlášky"** (renamed from "Detail akce"): the registrations table and the actions "Správa přihlášek", "Seznam přihlášených" and "Načíst přihlášky z ORIS" moved from the top bar.
  - **"Doprava"** (only when the event offers transport): the transport overview and the action "Seznam na dopravu" moved from the top bar.
  - **"Ubytování"** (new, only when the event offers shared accommodation): the members who have a bed, then the substitutes and the members over the limit, and the action "Seznam pro ubytování" moved from the top bar.
- The registrations table drops the columns "Doprava" and "Nabídnout společné ubytování"; transport and accommodation details live on their tabs. Whether a member has a place follows from the list they appear in (car / bus / accommodated vs. substitutes).
- The "Doprava" tab shows the bus (club transport) first, as one more "car" with the members seated in it, then the cars, then the members without a place and the substitutes. In the "Společná" mode it shows the bus and the members without a place.
- The tab bar is shown only when at least two tabs are available; with a single tab the registrations are shown directly.
- The "Společné služby" block uses one sentence per turned-on service. "Chybí" means really missing physical places (interested members minus all places); members who only have not been seated yet while places are free are reported separately ("zatím neusazeno"). Examples: "⚠ Doprava: zajištěno 2 z 3 zájemců, chybí 1 místo", "ℹ Doprava: zajištěno 4 z 5 zájemců, zatím neusazeno 1 (volných míst 1)", "✔ Ubytování: zajištěno všech 5 zájemců (bez omezení)". The number of waiting substitutes is no longer in the sentence; it is shown on the tabs.
- Visibility is unchanged in substance: "Společné služby", "Seznam na dopravu" and "Seznam pro ubytování" stay limited to the event coordinator and users with the EVENTS:REGISTER_MEMBER authority; the "Doprava" and "Ubytování" tabs are shown to everyone who can see the event's registrations.

```mermaid
flowchart TB
    H[Header: name, status, Upravit, Zrušit akci, Upravit štítky]
    subgraph Overview
        direction LR
        L[Informace o akci<br/>Uzávěrky přihlášek<br/>Společné služby]
        R[Moje přihláška<br/>Upravit přihlášku, Odhlásit]
    end
    subgraph Tabs
        T1[Přihlášky<br/>table, Správa přihlášek, Seznam přihlášených]
        T2[Doprava<br/>bus, cars, unseated, Seznam na dopravu]
        T3[Ubytování<br/>beds, substitutes, Seznam pro ubytování]
    end
    H --> Overview --> Tabs
```

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `events`: event detail page layout (overview + header actions), tab bar, event settings removed from the information section (including the SI policy display), new shared services block and sentences.
- `event-registrations`: own registration block with its actions (edit, unregister, excuse), registrations table without shared-service columns, new "Ubytování" tab, placement of the list and management actions on the tabs, seat and bed status shown on the tabs instead of the registrations list.
- `event-carpooling`: bus shown as the first block of the "Doprava" tab followed by cars and members without a place; the tab bar requirement moves to `events`.

## Impact

- Frontend: `EventDetailPage.tsx` restructured (overview grid, own registration column, tab bar with three tabs), `EventTransportTab.tsx` gains the bus block, new accommodation tab component, registrations table loses two columns, labels in `localization/labels.ts`.
- Backend/API (`docs/openapi/spec/events.yaml` + regenerated bundle and frontend types): the shared services summary gets `interested` (and `free`) so the frontend can render the sentences; a new link `ownRegistration` on the event (present for a registered member of a non-DRAFT event, also after the deadline); a new accommodation overview for the "Ubytování" tab, mirroring the transport overview.
- E2E: scenarios touching the event detail top bar actions, the "Detail akce" tab and the registrations table columns need updating.
- Related review proposals: `review-dp02-registration-management` changes the "Správa přihlášek" page (not this page); `review-dp04-member-display-component` may later replace the member names shown on these tabs.
