# Design

## Context

See `proposal.md` for the motivation. Current state:

- `getEvent` returns the event, `sharedServicesSummary` and the embedded `registrationDtoList`.
- The embedded list has one reader: the warning in the edit form, which counts registrations of removed categories. The tab "Přihlášky" reads the resource `registrations`.
- The summary has one reader: the block "Společné služby". The same numbers are in `totals` of the transport and accommodation overviews, which every member who sees the tabs may read.

## Goals / Non-Goals

**Goals:**

- The event detail contains only data of the event.
- The numbers of the shared services have one source.

**Non-Goals:**

- A common resource for the state of all services (considered and rejected, see D2).
- Changing what the "Doprava" and "Ubytování" tabs or the overviews contain.
- Changing the `ETag` (see D4).

## Decisions

### D1: Registrations are read from their own resource

The edit form loads the list through the link `registrations` of the event when it opens. Until the list is loaded, or when it cannot be loaded, no warning is shown; the warning never blocks saving. A DRAFT event has no such link and no registrations.

Alternative: a number of registrations in each category of the event detail. Rejected, because the event detail would again contain data of registrations.

### D2: The block "Společné služby" reads the two existing overviews

```mermaid
flowchart LR
    Page[Event page] --> Detail[Event detail]
    Page --> Block[Společné služby]
    Block -- link transport --> T[Transport overview: totals]
    Block -- link accommodation --> A[Accommodation overview: totals]
    TabT[Tab Doprava] --> T
    TabA[Tab Ubytování] --> A
```

The block and the tab use the same loaded data, so they cannot show different numbers. The page sends at most two more requests.

The block is shown when all of this holds, which is the same as the rule on the server today:

| Condition | Source |
|---|---|
| The event is ACTIVE | `status` |
| The user is the event coordinator or the registrations manager | link `registeredList` |
| The offer is turned on | link `transport` or `accommodation` |

Each sentence appears when its overview is loaded. The block itself appears with the first loaded sentence. An overview which cannot be loaded leaves out its sentence and does not break the page. When only a later reload fails, the last known numbers stay, the same as on the tab.

This rule only decides what is displayed. The numbers are not secret: all members see them on the tabs.

Alternatives:

- One resource with the state of all services, used by the block and the tabs. One request for the block instead of two, but a new resource with numbers which already exist, and the tabs would need two requests. To be considered again when the rental of SI cards is finished.
- Removing the block. The coordinator would lose the overview above the tabs.

### D3: What is removed

The calculation of the summary in the application layer has no other use, so loading the event detail becomes plain loading of the event. The support for embedding a list next to a single resource stays, because the membership fee group uses it.

### D4: The `ETag` of an event stays made from the update command

With the smaller event detail the `ETag` could be made from all its data. Rejected:

- An event and a registration now make the `ETag` the same way, from their edit commands, without a separate selection of values. There is nothing left to simplify.
- The ordering of categories would have to return from the update command to the REST adapter.
- The detail also contains the state of the event, so a form would be refused after publishing although no edited value changed.

## REST API

`GET /api/events/{id}`

| Part | Change |
|---|---|
| `sharedServicesSummary` | removed |
| `_embedded.registrationDtoList` with its links and templates | removed |
| other fields, `_links`, `_templates`, header `ETag` | unchanged |

`GET /api/events/{eventId}/registrations`, `/transport` and `/accommodation` are unchanged.

## UI wireframes

None. Nothing changes in the appearance of the page or the form.

## Glossary

No new domain terms. The domain model does not change.

## Risks / Trade-offs

- [The block appears slightly later than the rest of the page] → Accepted; it can move the tabs below it once after loading.
- [Another client reads the removed data] → None is known. Frontend and backend are deployed together; a page opened before the deployment has to be reloaded.

## Migration Plan

Merge after PR #547. Deploy backend and frontend together; no data migration. Rollback means deploying the previous version.
