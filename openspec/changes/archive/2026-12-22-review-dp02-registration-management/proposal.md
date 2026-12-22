# Proposal

## Why

The application review (2026-12-20) found that the "Správa přihlášek" page is harder to use than it needs to be. The training group filter lists groups that mean nothing to the user and ignores the ways the user actually manages members (their trainees, their children, free groups that delegate registrations). There is no quick way to see only the members already registered. The table also shows transport and accommodation columns on events that do not offer these services, which contradicts the specification.

## What Changes

- The filter "Tréninková skupina" is renamed to **"Skupiny"** and offers only the items through which the user manages members:
  - one item per training group the user trains,
  - one item **"Děti"** when the user is a legal guardian of at least one member,
  - one item per free group that delegates registrations and that the user leads, named after the group.
  Users who manage everybody (registrations manager, event coordinator) get the same personal items only, not every group of the club. The filter is hidden when the user has no item.
- New filter **"Pouze přihlášení"**: when ticked, the table shows only the members currently registered for the event. It is unticked by default.
- **Bug:** the columns for shared transport, shared accommodation and SI card rental are shown on events that do not offer the service. The spec already requires them only when the event offers them. The cause is the page deciding from the row templates, which always contain these fields by design; the page must decide from the event's settings, like the registration form does. Scenarios for transport and SI rental are added.
- **Already implemented, now covered:** the transport field is a "Chci využít společnou dopravu" tick box and offering a car is not possible in "Správa přihlášek". Only a scenario/test is added.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `event-registrations`: "Správa přihlášek" filters (groups filter with personal items, registered-only filter) and the explicit rule that the transport column is hidden without transport.

## Impact

- Backend: `RegistrationManagementQuery` and the management resource expose the filter items for the acting user and, per row, the items the member belongs to; the management resource gets `sharedAccommodationEnabled` and `siRentalAllowed` (it already has `transportMode`). The row field `trainingGroup` and its HAL link are replaced. OpenAPI `docs/openapi/spec/events.yaml`, regenerated bundle and frontend types. Row templates are not changed (they are shared with the member's own registration form).
- Frontend: `RegistrationManagementPage.tsx` (filter rename and items, new checkbox filter, columns decided from the event settings), labels; unit test `RegistrationManagementPage.test.tsx`.
- E2E: no step uses the training group filter on this page; optional scenario for "Skupiny".
- Related: `review-dp01-event-detail-layout` moves the "Správa přihlášek" action onto the "Přihlášky" tab; independent of this change.
