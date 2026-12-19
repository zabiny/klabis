# Proposal

## Source

- **GitHub issue:** https://github.com/zabiny/klabis/issues/330 — "Kapacita společného ubytování / dopravy + notifikace koordinátorovi" (transport part only)
- **Related:** https://github.com/zabiny/klabis/issues/445 (carpooling, covered by `auta-02-carpooling`)
- **Milestone:** review-6
- **Labels:** enhancement, vedoucí akce, Events, Notifications
- **Last synced:** 2026-12-11T01:26:27Z
- **Issue updated_at at sync:** 2026-11-18T21:24:45Z

## Why

Shared transport on an event is a plain yes/no offer today. A club bus has a limited number of seats, but the system neither knows the limit nor tells members whether they got a seat, so the coordinator sorts it out by hand ([#330](https://github.com/zabiny/klabis/issues/330)). This change also replaces the yes/no offer with a transport mode, which the next change (`auta-02-carpooling`) extends with private cars.

This is the first of three changes:

```mermaid
flowchart LR
  A["auta-01-transport-modes-bus<br/>modes + bus capacity"] --> B["auta-02-carpooling<br/>cars (#445)"]
  A --> C["auta-03-accommodation-capacity<br/>accommodation capacity + notification"]
```

## What Changes

- **Transport mode replaces the shared transport offer.** **BREAKING** (API): the yes/no offer on an event becomes a transport mode with two values in this change: "Bez dopravy" and "Společná" (club bus). `auta-02-carpooling` adds "Sdílená" (cars) and "Kombinovaná" (bus and cars). The manager and the event coordinator set the mode under the same conditions as the offer today (DRAFT or ACTIVE).
- **Bus capacity and substitutes.** In "Společná" mode the event has an optional capacity and an optional number of substitutes. An empty value means no limit. Both can be changed while the event is DRAFT or ACTIVE.
- **Seat status of each member who wants transport.** Members who asked for transport are ordered by the time they asked for it (#330). Within the capacity a member has a seat; beyond it, within the number of substitutes, the member is "náhradník"; beyond both the member sees "již není kapacita pro dopravu". The status is only shown, it never blocks a registration.
- **Where the status is shown.** In the registration form before submitting, on the registration detail and in the registrations list, to everyone who already sees the member's transport choice there.
- **Status is recalculated on every change.** When a member with a seat unticks transport, unregisters or is excused, or the capacity grows, the next substitute moves up. Excused members are not counted in the order.
- **Transport list and count summary** take the capacity and seat status into account (exact presentation in specs).
- **Out of scope:** notification to the coordinator when the capacity is reached (in `auta-03-accommodation-capacity`, one mechanism for bus and accommodation), cars, accommodation capacity.

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `events`: "Shared Transport And Shared Accommodation Options On An Event" (transport mode, bus capacity, substitutes), "Shared Transport And Accommodation Count Summary On The Event Detail Page" (capacity in the summary), "Event List Rows Expose Shared-Offer Flags" (mode instead of flag).
- `event-registrations`: transport choice in the registration and edit form shown per mode, seat status in the form, the registration detail and the registrations list, "Transport List" with seat status, ordering by the time transport was asked for.

## Impact

- **Backend (events module):** `Event` aggregate (transport mode, capacity, substitutes), `EventRegistration` (time transport was asked for), seat status derivation, mementos and the schema (flag replaced by mode), event and registration controllers, transport list service and CSV.
- **API:** `docs/openapi/spec/events.yaml` — event and event list representations, create/update forms, registration representations (seat status). Regenerate bundle and frontend types.
- **Frontend:** event create/edit form and inline edit, registration dialog, registrations list, "Správa přihlášek" table (transport column per mode), transport list page, count summary.
- **ORIS synchronisation:** unaffected, transport is Klabis-only data.

## Decisions

- The count summary line is renamed from "Společná doprava:" to "Doprava:" (it also covers cars in `auta-02`) and shows "Doprava: N z K míst[, S náhradníci]" with a capacity and "N členů" without; the transport list shows the members with a seat, then a section "Náhradníci" (details in the specs).
- A member who withdraws the transport request and asks again goes to the end of the order.
- A member whose excuse is withdrawn goes to the end of the order too; members who moved up meanwhile keep their seat.
