# Proposal

Follows the change `lock-concurrent-event-changes` (PR #547) and has to be merged after it.

## Why

The event detail carries data which do not belong to the event itself: the whole list of registrations and the counts of shared transport and accommodation. Both are already available from their own resources, which the event page reads for its tabs. The event page therefore loads the list of registrations twice, and the numbers of the shared services are calculated and described in two places.

## What Changes

- **BREAKING (API):** the event detail no longer contains the list of registrations or the summary of shared services. The links to the registrations, the transport overview and the accommodation overview stay.
- The block "Společné služby" reads its numbers from the transport overview and the accommodation overview. It looks the same and is still visible only to the event coordinator and the registrations manager.
- The warning about removing a category with registrations reads the list of registrations of the event.

Not included: a common resource with the state of all services, the rental of SI cards in the block, and any change of the `ETag`, which stays made from the edit commands.

## No Behavior Change Justification

**Specs reviewed:**

- `openspec/specs/events/spec.md` – unaffected: the requirements "Shared Services Block On The Event Detail Page", "Shared Service Status Sentence", "Warning About Removing A Category With Registrations" and "Outdated Event Edit Is Refused" stay valid as written.
- `openspec/specs/event-registrations/spec.md` – unaffected: the list of registrations and both overviews do not change.

**Why no spec update is needed:** users see the same page, block and warning with the same numbers. Only the place the frontend reads the data from changes. The response of the event detail gets smaller, but its only known client is the Klabis frontend, deployed together with the backend.

## Impact

- **API:** `docs/openapi/spec/events.yaml` – smaller response of `getEvent`.
- **Backend:** module `events` – the event detail and the calculation of the summary, which loses its only use.
- **Frontend:** the event detail page (block "Společné služby") and the event edit form (category warning).
- **Tests:** checks of registrations in the event detail are removed or moved to the list of registrations.
- **Documentation:** the descriptions which use the event detail as an example of an embedded list.
- **Database:** no change.
