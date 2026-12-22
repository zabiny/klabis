# Design

## Context

- `RegistrationManagementQuery.forEvent` builds the rows: managed members (all active members for the registrations manager / coordinator, otherwise the members granted through `EVENTS:REGISTER_MEMBER` targets), each with one `TrainingGroupSummary` (the member's training group), the registration and options. Wards of the actor come from `LegalGuardians.wardsOf`.
- `RegistrationManagementPage.tsx` derives the training group filter from the rows' `trainingGroup` and filters on the client. Columns for transport/accommodation are shown when any row's write template has the `transportChoice` / `accommodationChoice` property (`offers(...)`).
- The review saw the service columns on an event that offers no service. The row write templates are built by the same helper as the member's own registration form and always contain `transportChoice`, `accommodationChoice` and `wantsToRentSi` (documented in the OpenAPI spec as "always part of the template; the dialog hides it when the event does not offer it"). `EventRegistrationDialog` hides them from the event settings, but the management page decides with `offers(...)` from the template, so it always shows them.

## Goals / Non-Goals

**Goals:**
- Filter items computed by the backend for the acting user, so the client only renders and filters.
- Fix the service column bug at its source.

**Non-Goals:**
- No change of who manages whom (`Managing Another Member's Registrations` is unchanged).
- No change of the member's own registration form or of the transport choices offered there.
- No server-side filtering or paging (≤ 300 members, KISS).

## Decisions

### D1 — Domain model stays unchanged

Filter items are a read model over existing facts (training group trainers, free group leaders and their delegation flag, legal guardianship). No aggregate changes, so the minimal-vs-optimal domain options step does not apply.

### D2 — Filter items computed in the events application layer from existing facts

`RegistrationManagementQuery` already calls other modules directly (`Members`, `LegalGuardians`, `TrainingGroupOfMembers`); no extra port layer is added.
- Trained groups: the training group ids the actor owns come from `authorizationEvaluator.targetIdsOf(Authority.GROUPS_OWNER, TargetType.GROUP)` (as `TrainingGroupViewService` does), intersected with the members' training groups already loaded (`trainingGroupsOf`). A group without managed members is not offered.
- "Děti": synthetic item `children` built from the wards already loaded (`legalGuardians.wardsOf`).
- Free groups: the free group module (`groups.freegroup`) exposes no API today; add a small primary port there ("free groups the member leads that delegate the given authority, with id, name and member ids") exposed as a named interface. `freegroup` does not depend on `events`, so no cycle arises.

The response carries `groupFilters[]` (`{id, name}`: trained groups, "Děti", free groups, each sorted by Czech collation) and per row `groupFilterIds[]`. The client renders the "Skupiny" select only when `groupFilters` is not empty and filters by `groupFilterIds`.
*Alternative:* derive items on the client from the rows – rejected, the client cannot know what the actor trains or leads, and a row can belong to several items.

### D3 — Row `trainingGroup` and its link are replaced

The row field `trainingGroup`, its HAL item link `trainingGroup` (`RegistrationManagementRowPostprocessor`) and schema `RegistrationManagementTrainingGroupDto` served only the old filter and are removed; `groupFilterIds` replaces them. Task 2.1 checks that nothing else uses them.

### D4 — "Pouze přihlášení" is client-only

Rows already carry `registration`. The tick box shows rows with a registration; an excused registration counts as registered. A row marked for unregistering in the unsaved draft stays visible (the draft is local state).

### D5 — Service columns are decided from the event settings, on the client

The page shows the transport column when `resource.transportMode` offers transport, the accommodation column when `sharedAccommodationEnabled`, the SI rental column when `siRentalAllowed`, and additionally only when the template has the field (so rows the user cannot edit stay as today). The management resource gets `sharedAccommodationEnabled` and `siRentalAllowed`; `transportMode` is already there. The shared template helper is not touched, so the member's own registration form and the API contract stay unchanged.

## API changes

| Change | Detail |
|---|---|
| Registration management resource: `groupFilters` (new) | Array of `{id: string, name: string}`; empty when the actor has no item. |
| Registration management row: `groupFilterIds` (new) | Array of item ids the row's member belongs to. |
| Registration management row: `trainingGroup` and its HAL link (removed) | Replaced by `groupFilterIds`; schema `RegistrationManagementTrainingGroupDto` removed. |
| Registration management resource: `sharedAccommodationEnabled`, `siRentalAllowed` (new, boolean) | Event settings used to show the service columns; `transportMode` already exists. |

Spec file: `docs/openapi/spec/events.yaml`; regenerate bundle and frontend types.

## Glossary

| Term | Meaning |
|---|---|
| Filter item ("položka filtru Skupiny") | A group through which the acting user manages members: a training group they train, "Děti" (their wards), or a free group they lead that delegates registrations. A training group without managed members is not offered. |

## Risks / Trade-offs

- [Two groups with the same name appear as two equal items] → accepted; the free group id keeps them apart.
- [Removing `trainingGroup` breaks E2E steps using the training group filter] → update the steps to the "Skupiny" filter.

## Migration Plan

Backend and frontend ship together; no data migration.
