## Why

The rules of the two shared services, shared transport and shared accommodation, are written several times over with small differences. A member's status is shown only against a limited capacity, a hint goes only to a member who is not excused and has not asked yet, and the totals (taken, capacity, free, missing, and null while unlimited) are computed in four places. The transport part is a deep `TransportSeating` module. The accommodation part is spread over `RegistrationDtoMapper` in the REST adapter and two application services. Five callers rebuild the same registration index. On the write side the member's **transport choice** (no transport, wants transport, offers a car) has no domain counterpart: `Event` works it out inline from a flag, a nullable car id and car ownership, and the REST mapper works it out again. Rules are therefore tested mostly through MockMvc (about 48 status, hint and free assertions in `EventRegistrationControllerTest`), and two create paths have drifted from the edit paths (see Fixes included).

## What Changes

- **Phase A (shared-service view):** add one read module per shared service with the same interface: shown status, hint, totals and requesters in order. Transport keeps `TransportSeating`, with its constructors cut down to a single factory. Accommodation gets an `AccommodationAllocation` built around the generic `CapacityAllocation`. `Event.sharedServices()` returns both views at once.
  - Totals use one `ServiceTotals` record. It replaces `SeatTotals`, `EventDetail.ServiceSummary` and the four totals calculations.
  - The rules for when a status is shown and when a hint is given move out of `RegistrationDtoMapper` into the domain (ADR-017).
  - The "asked and not excused" filter is kept in one place.
  - `requesters()` returns registrations together with their status, so callers no longer build their own `toMap(EventRegistration::id)` index.
- **Phase B (transport choice lifecycle):** add a domain `TransportChoice` (`NoTransport` / `WantsTransport` / `OffersCar(seats)`). `EventTransport` owns choosing it: offering, changing or cancelling the member's car, the "only your own car" rule, keeping the current choice when another user edits, and releasing on unregister or excuse. `Event.registerMember`/`editRegistration` delegate to it. `TransportSeating.choiceOf(registration)` replaces `RegistrationDtoMapper.transportChoice`. `MemberId.toUserId()` replaces six inline `new UserId(memberId.uuid())` calls. `mode() == NONE` comparisons are replaced by `offersTransport()`.
- **Fixes included** (one small commit, Phase 0, can be merged on its own):
  - Creating a registration records an accommodation request even when the event's accommodation offer is off (`Event.registerMember` passes `command.wantsSharedAccommodation()` unconditionally). Edit already keeps the current value. After the fix, create records the request only while the offer is on.
  - Creating a registration in transport mode "Bez dopravy" records a transport request (the create path does not check the mode). Edit already keeps the current value. After the fix, create records no request while the event offers no transport.

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/event-registrations/spec.md`: *Member Chooses Shared Transport And Shared Accommodation When Registering* ("the accommodation choice only when the event has the shared accommodation offer turned on"; "the transport choice is offered whenever the event offers transport"), *Seat Status Of Members Who Want Shared Transport*, *Bed Status Of Members Who Want Shared Accommodation*, *Seat Status Is Shown With The Transport Choice*, *Transport List*, *Accommodation Tab On The Event Page*, *Coordinator Is Notified When A Capacity Is Reached*. Phase A and Phase B keep every response field and status code. The two fixes make the create path match the requirement above: a choice that is not offered is not recorded. The form never shows that choice, so only a direct API call could record it.
- `openspec/specs/event-carpooling/spec.md`: *Transport Status In Modes With Cars*, *Cars And Seat Totals On The Transport Tab*, *Registration Changes Release Car Seats*, *Cars Survive Transport Mode Changes*. Unaffected; the same rules move to a different place in the code.

**Why no spec update is needed:** the refactor only moves where rules live. The fixes add no requirement and enforce an existing one on a path that ignored it.

## Impact

- Backend `events` module only: `domain` (`TransportSeating`, `CapacityAllocation`, `AccommodationOffer`, `EventTransport`, `Event`, `EventRegistration`, `SeatTotals` deleted, new `AccommodationAllocation`, `ServiceTotals`, `TransportHint`, `SharedServices`, `TransportChoice`), `application` (`EventManagementService`, `TransportListService`, `AccommodationListService`, `EventTransportService`, `EventAccommodationService`, `EventDetail`, `AccommodationOverview`, `TransportOverview`), `infrastructure.restapi` (`RegistrationDtoMapper`, `EventRegistrationController`, `EventTransportController`, `EventAccommodationController`).
- Tests: status, hint and totals rules move from `EventRegistrationControllerTest` and `EventManagementServiceTest` into domain tests. Transport choice tests target `EventTransport` directly.
- No OpenAPI, frontend, database or migration change.
