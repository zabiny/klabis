# Proposal

Follows the change `lock-concurrent-event-changes` (PR #547) and has to be merged after it.

## Why

The event detail carries data which do not belong to the event itself: the whole list of registrations and the counts of shared transport and accommodation. Both are already available from their own resources, which the event page reads for its tabs. Because these data change with every registration, the `ETag` of the event cannot be made from the event detail and needs its own selection of values. Without them, the event detail describes only the event and its `ETag` identifies all of it.

## What Changes

- **BREAKING (API):** the event detail no longer contains the list of registrations or the summary of shared services. The links to the registrations, the transport overview and the accommodation overview stay.
- The block "Společné služby" reads its numbers from the transport overview and the accommodation overview. It looks the same and is still visible only to the event coordinator and the registrations manager.
- The warning about removing a category with registrations reads the list of registrations of the event.
- The `ETag` of an event is made from all data of the event detail. Links and offered actions are left out, because they depend on the user and on time.
- **Changed behaviour:** saving an event edit is refused also when the event was published, cancelled or finished after the form was opened. Until now publishing did not cause a refusal. Registrations, cars, excuses and tags still do not.

Not included: a common resource with the state of all services, the rental of SI cards in the block, and the `ETag` of a member and of a registration, which stay as they are.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `events`: an event edit is refused also when the state of the event changed after the form was opened.

## Impact

- **API:** `docs/openapi/spec/events.yaml` – smaller response of `getEvent`, description of the `ETag` and `If-Match`. The only known client is the Klabis frontend, deployed together with the backend.
- **Backend:** module `events` – the event detail, its `ETag`, and the calculation of the summary, which loses its only use.
- **Frontend:** the event detail page (block "Společné služby") and the event edit form (category warning).
- **Tests:** checks of registrations in the event detail are removed or moved to the list of registrations.
- **Documentation:** ADR-026 and the descriptions which use the event detail as an example of an embedded list.
- **Database:** no change.
