# Design

## Context

- `EventDetailPage.tsx` renders the header with all actions, the information card (including the settings rows for transport, capacities and SI), the deadlines card, the "Společné služby" card and a `RegistrationsTable`. Tabs ("Detail akce" / "Doprava") exist only when transport is offered; the selected tab lives in the `tab` URL search parameter.
- `EventTransportTab.tsx` reads `GET /api/events/{eventId}/transport` (`EventTransportDto`): the cars and every member who wants transport, with `transportStatus` (`PLACE`, `SUBSTITUTE`, …) and `carId`. In the "Společná" mode it is a flat member list.
- `SharedServiceSummaryDto` has `count` (places taken, or all requests without capacity), `capacity` and `substitutesWaiting`. It does not carry the number of members beyond capacity + substitutes, so "zájemci" cannot be derived.
- The registrations collection carries `transportChoice`/`transportStatus` and `accommodationChoice`/`accommodationStatus`, ordered by registration time, not by the time a member asked for accommodation (the bed order).
- Header actions are HAL links/templates on the event resource (`registrationManagement`, `registeredList`, `transportList`, `accommodationList`, edit/unregister on the own registration).

## Goals / Non-Goals

**Goals:**
- Restructure the page into overview + own registration column + tab bar without changing who may do what.
- Give the summary sentence and the accommodation tab the data they need with the smallest API additions.

**Non-Goals:**
- No change of authorization, seat/bed status rules, car seating or the printable lists.
- No change of the "Správa přihlášek" page (see `review-dp02-registration-management`).
- No unified member-name component (see `review-dp04-member-display-component`); existing `MemberName` is used.

## Decisions

### D1 — Domain model stays unchanged

All changes are presentation and read models. Seat and bed statuses, capacities and the bus/car order are already computed in the domain; only what is exposed changes. The domain-options step does not apply.

### D2 — Summary: add `interested` and `free` to `SharedServiceSummaryDto`

`SharedServiceSummaryDto` already has `count` (members with a place) and the transport overview already has `free` (`SeatTotals.free`). Fill `free` in the event's summary too and add `interested` (registered, not excused members who asked for the offer). The frontend derives: places = count + free; missing = max(0, interested − places); not yet seated = interested − count − missing; and picks one of the four sentences. An offer without a limit has no `capacity`, so it uses the "bez omezení" sentence. The numbers match `SeatTotals` of the transport overview, so the sentence and the tab never disagree.
*Alternative:* server returns the finished sentence – rejected, wording belongs to the frontend localization.

### D3 — Accommodation tab: own read endpoint mirroring the transport overview

`GET /api/events/{eventId}/accommodation` (`getEventAccommodation`) returns `EventAccommodationDto`: `members[]` in bed order, each with `allocationStatus` (the existing `AllocationStatus`: `PLACE`, `SUBSTITUTE`, `NONE`) and a link to the member, plus `totals` (`SharedServiceSummaryDto`). Same audience and conditions as `getEventTransport`; linked from the event as `accommodation`. The registrations collection is ordered by registration time, so it cannot show the bed order.

### D4 — Transport tab groups members on the client

The transport response already has every member with `transportStatus` and `carId`, in bus order. The tab renders: card "Autobus" (modes with a bus) with the members seated on it, its capacity and free seats (no capacity line for an unlimited bus); car cards as today; "Bez místa" section with the remaining members, showing their status text. No API change.

### D5 — Tab bar and action placement

Tabs are driven by HAL links: "Přihlášky" by the `registrations` link, "Doprava" by `transport`, "Ubytování" by `accommodation`. The bar is hidden when only one tab exists and while the event is edited inline. URL values stay `transport` (existing) and `accommodation` (new); no alias is needed. On "Přihlášky": `registrationManagement`, `registeredList`, `discoverOrisRegistrations` (from the header); on "Doprava": `transport-list`; on "Ubytování": `accommodation-list`. When there is no tab bar, the "Přihlášky" actions sit above the registrations table. The header keeps `newRegistration` ("Přihlásit se"), `rollCall` ("Prezenčka") and "Publikovat".

### D6 — "Moje přihláška" column

New HAL link `ownRegistration` on the event (to `getRegistration` of the current member), present when the current member is registered and the event is not DRAFT, regardless of the registration window (today only the `editRegistration`/`unregisterFromEvent` templates exist and only while registrations are open). The column fetches the own registration and shows its fields and the excused state. Actions are rendered from the templates present on the own registration resource (`editRegistration`, `unregisterFromEvent`, `excuseRegistration`, `withdrawExcuse`); they must be offered there for the member under the existing rules (the excuse templates already exist on registration rows). Two columns on wide screens, stacked below `lg`. The column is hidden during inline editing.

### D7 — Settings rows removed only from the read view

The rows for transport mode, capacities, substitutes, accommodation offer, SI usage and rental are removed from the read-only rendering of "Informace o akci"; the inline edit form keeps all fields. No API field is removed.

```mermaid
flowchart LR
    E[GET event] -->|sharedServicesSummary + interested + free| S[Společné služby]
    E -->|ownRegistration - new| M[Moje přihláška]
    E -->|registrations| P[Tab Přihlášky]
    E -->|transport| D[Tab Doprava]
    E -->|accommodation - new| U[Tab Ubytování]
```

## UI wireframes

Sketches live in the artifact *Klabis Wireframes*, page [Event Detail Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Event-Detail-Page-Wireframes). They are a visual guide; the specs remain authoritative.

| Variant | Shows | Related decision |
|---|---|---|
| 1a | Coordinator / event manager, Registrations tab: header actions, overview, shared services sentences, tab bar, table without Transport and Accommodation columns | D5, D7 |
| 1b | Registered member: "Moje přihláška" column (edit, unregister, excuse), no shared services block | D6 |
| 1c | Member not registered: single column, "Přihlásit se" in the header | D5 |
| 2a | Transport tab, combined mode: Bus card, cars, "Bez místa" group, "Seznam na dopravu" | D4 |
| 2b | Transport tab, shared mode: Bus and "Bez místa" only | D4 |
| 3a | Accommodation tab: accommodated first, then substitutes / over limit, "Seznam pro ubytování" | D3 |
| 4a | After the deadline: "Moje přihláška" stays, edit and unregister hidden | D6 |
| 4b | "Moje přihláška" for excused and substitute states | D6 |
| 5a | Event without shared services: no tab bar, no shared services block | D5 |
| 5b | Transport only: two tabs | D5 |
| 6a | Mobile: "Moje přihláška" stacks below the overview | Risks |

Assumptions in the sketches: DRAFT is shown only as a note on "Publikovat"; "Načíst přihlášky z ORIS" is visible only with SYNC:MANAGE (hence absent in 1b, 1c, 4a).

## API changes

| Change | Detail |
|---|---|
| `SharedServiceSummaryDto.interested` (new, integer, required) | Registered, not excused members who asked for the offer. |
| `SharedServiceSummaryDto.free` | Also filled in the event's `sharedServicesSummary` (already present in the transport overview totals). |
| `GET /api/events/{eventId}/accommodation` (new, `getEventAccommodation`) | `EventAccommodationDto`: `members[]` (`allocationStatus` = `AllocationStatus`, `_links.member`) in bed order, `totals` (`SharedServiceSummaryDto`). Audience as `getEventTransport`. |
| Event HAL link `accommodation` (new) | Present when the shared accommodation offer is on, the event is not DRAFT and the caller may list registrations. |
| Event HAL link `ownRegistration` (new) | Present when the current member is registered and the event is not DRAFT; points to the member's registration. |

Spec file: `docs/openapi/spec/events.yaml`; regenerate the bundle and frontend types.

## Glossary

| Term | Meaning |
|---|---|
| Zájemce (interested member) | Registered, not excused member who asked for a shared service. |
| Zajištěné místo (member with a place) | Bus seat, car seat or bed within the capacity. |
| Chybějící místa (missing places) | Physical places missing: interested members minus all places (never below zero). |
| Neusazení (not yet seated) | Interested members without a place while places are free; not counted as missing. |

## Risks / Trade-offs

- [E2E scenarios rely on header actions and the "Detail akce" tab] → update the affected feature files in the same change.
- [Own registration after the deadline needs a new link] → `ownRegistration` (D6).
- [Two-column layout on mobile] → stack the columns below the `lg` breakpoint.

## Migration Plan

Frontend and backend ship together; no data migration. Rollback = revert the release.
