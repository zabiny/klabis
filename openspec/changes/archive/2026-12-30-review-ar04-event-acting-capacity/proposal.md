## Why

The `events` module asks "may the current user act for other members at this event?" in eight places, and every place composes `EVENTS_REGISTER_MEMBER` and `EVENTS_MANAGE_REGISTRATIONS` by hand in its own shape (`has(A) || isAllowed(List.of(B), event)`, `isAllowed(REGISTRATION_ACCESS_AUTHORITIES, event)`, `isAllowed(List.of(A), member) || isAllowed(List.of(B), event)`). There are only three distinct questions behind them, but nothing names them, so a reader must work out the evaluator rule (ADR-010) to learn that two different-looking calls are the same question. The unit tests mock `AuthorizationEvaluator` by call shape, so rewriting one call into an equivalent form breaks tests that should not care.

## What Changes

- Add one deep module in `events.application`, `EventActingCapacity`, whose interface names the two questions the specifications already use, plus one list:
  - **acts for everyone at the event** — the registrations manager or a coordinator of the event (late registration window, registration-time sorting, event-wide lists and roll-call, shared services summary, changing anyone's car, all members on "Správa přihlášek");
  - **acts for this member at the event** — whoever manages the member's registrations, or a coordinator of the event (seating and unseating);
  - plus **the members acted for at the event** (`Everyone` / `Only(ids)`) for "Správa přihlášek".
- Move every hand composition behind it: `EventTransportService.maySeat`/`mayManage`, `RegistrationManagementQuery.managesAllMembers`/`grantedMembers`/`grantedOthers`, `RegistrationEligibility.windowFor`, `EventRegistrationService` (sorting flag), `EventManagementService.sharedServicesSummary`, `EventAffordanceSupport.canOverviewRegistrations`.
- Delete `RegistrationEligibility.REGISTRATION_ACCESS_AUTHORITIES`; `RegistrationEligibility` loses its `AuthorizationEvaluator` dependency.
- Replace evaluator mocks in the events application tests with the real evaluator over a test snapshot (`TestSnapshots`, `SecurityContextAuthorizationEvaluator`), and test the questions once at the new interface. `registrationDefaults` keeps its one-line `has(EVENTS_REGISTER_MEMBER, member)` check with its comment (a single caller, no spec name).

**Fixes included:**
- `getRegistration` serves a registration of a DRAFT event to the registrations manager (it passes `has(EVENTS_REGISTER_MEMBER)` as "may view draft"), while `getEvent` hides the draft from them. After the change `getRegistration` never serves a DRAFT event, as "Registrations List Not Accessible for DRAFT Events" in `event-registrations` requires. Members cannot register for a DRAFT event and an event never returns to DRAFT, so no registration becomes unreachable; only the kind of "not found" changes for the registrations manager.

The scope differences (member-scoped for seating, over-everyone for car management and event-wide data) were checked against the specifications and the `auta-02` design and are intentional; each becomes a named question instead of an accident of call shape.

## No Behavior Change Justification

Every new method returns exactly what the expression it replaces returns for every snapshot (the equivalences are spelled out in design.md). No endpoint, status code, link, affordance, error type or `x-klabis-authority` changes. Reviewed and unaffected: `event-registrations/spec.md` (Managing Another Member's Registrations, Register/Unregister/Edit, Accommodation List, Registration Management Page), `event-carpooling/spec.md` (Driver Manages Their Car, seating requirement), `events/spec.md`, `attendance-overview/spec.md`, `users/spec.md`, `member-permissions-dialog/spec.md`. ADR-010 and ADR-013 stay as they are: the module is a view over `AuthorizationEvaluator`, not a new mechanism.

## Impact

- Backend `events` module only: `application` (`EventActingCapacity` new; `EventTransportService`, `RegistrationManagementQuery`, `RegistrationEligibility`, `EventRegistrationService`, `EventManagementService` simplified), `infrastructure.restapi` (`EventController.EventAffordanceSupport`, `EventRegistrationController`).
- Tests: `EventTransportServiceTest`, `RegistrationEligibilityTest`, `RegistrationManagementQueryTest`, `EventRegistrationServiceTest`, `EventManagementServiceTest` lose evaluator mocks; new `EventActingCapacityTest`.
- No API, schema, frontend or `common.authorization` change.
