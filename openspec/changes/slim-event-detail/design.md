# Design

## Context

See `proposal.md` for the motivation. Current state after `lock-concurrent-event-changes`:

- `getEvent` returns the event, `sharedServicesSummary` and the embedded `registrationDtoList`.
- The embedded list has one reader: the warning in the edit form, which counts registrations of removed categories. The tab "Přihlášky" reads the resource `registrations`.
- The summary has one reader: the block "Společné služby". The same numbers are in `totals` of the transport and accommodation overviews, which every member who sees the tabs may read.
- The `ETag` of an event is a fingerprint of the values of the update command.

## Goals / Non-Goals

**Goals:**

- The event detail contains only data of the event.
- The `ETag` identifies all these data, without a separate selection.

**Non-Goals:**

- A common resource for the state of all services (considered and rejected, see D2).
- Changing what the "Doprava" and "Ubytování" tabs or the overviews contain.
- Changing the `ETag` of a registration, whose detail also contains seating and free places, or of a member, which uses the version.

## Decisions

### D1: Registrations are read from their own resource

The edit form loads the list through the link `registrations` of the event when it opens. Until the list is loaded, or when it cannot be loaded, no warning is shown; the warning never blocks saving. A DRAFT event has no such link and no registrations.

Alternative: a number of registrations in each category of the event detail. Rejected, because it would again change the event detail with every registration.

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

Each sentence appears when its overview is loaded. The block itself appears with the first loaded sentence. An overview which cannot be loaded leaves out its sentence and does not break the page.

This rule only decides what is displayed. The numbers are not secret: all members see them on the tabs.

Alternatives:

- One resource with the state of all services, used by the block and the tabs. One request for the block instead of two, but a new resource with numbers which already exist, and the tabs would need two requests. To be considered again when the rental of SI cards is finished.
- Removing the block. The coordinator would lose the overview above the tabs.

### D3: The `ETag` is a fingerprint of the event detail

The fingerprint is made from the data of the event detail as built from the event, before links, templates and fields hidden by permissions are applied. All users therefore get the same `ETag`, and saving compares it with the same calculation from the event loaded in the saving transaction. The comparison stays in the REST adapter.

- Coordinators and categories have no stored order, so they are ordered before the calculation: categories by name and then by id, as now, and coordinators by id. The order in the response does not change.
- A new value of the event detail becomes part of the `ETag` by itself. A new value of the edit form has to be in the event detail anyway, because the form is filled from it; a test checks it for every value of the update command.
- Besides the edited values, the detail contains only the state of the event and the reason of its cancellation. Publishing, cancelling and finishing the event therefore newly cause a refusal. This is wanted: the manager decided about an event in another state.

Alternative: keep the fingerprint of the update command. It works, but the `ETag` then does not identify the returned data and needs an explanation.

### D4: What is removed

The calculation of the summary in the application layer has no other use, so loading the event detail becomes plain loading of the event. The support for embedding a list next to a single resource stays, because the membership fee group uses it.

## REST API

`GET /api/events/{id}`

| Part | Change |
|---|---|
| `sharedServicesSummary` | removed |
| `_embedded.registrationDtoList` with its links and templates | removed |
| other fields, `_links`, `_templates` | unchanged |
| header `ETag` | made from all fields of the response body except `_links` and `_templates` |

`PATCH /api/events/{id}`: the request is unchanged. `If-Match` is refused with 412 also after publishing, cancelling or finishing the event.

`GET /api/events/{eventId}/registrations`, `/transport` and `/accommodation` are unchanged.

## UI wireframes

None. Nothing changes in the appearance of the page or the form.

## Glossary

No new domain terms. The domain model does not change.

## Risks / Trade-offs

- [The block appears slightly later than the rest of the page] → Accepted; it can move the tabs below it once after loading.
- [A manager is refused after somebody published the event, although no edited value changed] → Rare, and the refusal tells what to do. The dashboard shows the number of outdated event forms.
- [Amounts written differently, such as 100 and 100.00, would give a different `ETag` for the same event] → Both sides of the comparison come from a stored event; a test compares the `ETag` after loading the event again.
- [Another client reads the removed data] → None is known. Frontend and backend are deployed together; a page opened before the deployment has to be reloaded.

## Migration Plan

Merge after PR #547. Deploy backend and frontend together; no data migration. Rollback means deploying the previous version.
