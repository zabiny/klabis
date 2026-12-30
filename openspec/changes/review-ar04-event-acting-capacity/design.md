## Context

See proposal.md for the motivation. Authorization in Klabis is relationship-based over a per-request permission snapshot (ADR-010): `has(A, t) = A ∈ overAll ∨ t ∈ overTargets[A]`, and `isAllowed([A1..An], t)` checks each authority over the target of its own kind, falling back to "held over everything" when the given target is of another kind. Owner access is a self-grant (ADR-013). Two authorities carry "acting for others" at an event:

- `EVENTS_REGISTER_MEMBER` (target `MEMBER`, `ALL` + `SPECIFIC`): held over everyone by the **registrations manager**; over specific members by the member themself (self-grant), legal guardians, trainers and leaders of a free group that delegates it.
- `EVENTS_MANAGE_REGISTRATIONS` (target `EVENT`, `SPECIFIC` only): held over an event by its **coordinators** (`EventCoordinatorRelationshipSource`).

### Evidence check

Verified in the code on the current branch (line numbers as of this draft):

| Place | Expression | Question it actually asks |
|---|---|---|
| `EventTransportService.maySeat` (`EventTransportService.java:154-160`) | driver branch `‖ isAllowed([REGISTER_MEMBER], member) ‖ isAllowed([MANAGE_REGISTRATIONS], event)` | Q2 *acts for this member at the event* (+ driver rule) |
| `EventTransportService.mayManage` (`:201-206`) | `isDrivenBy ‖ has(REGISTER_MEMBER) ‖ isAllowed([MANAGE_REGISTRATIONS], event)` | Q1 *acts for everyone at the event* (+ driver rule) |
| `RegistrationManagementQuery.managesAllMembers` (`RegistrationManagementQuery.java:173-177`) | `has(REGISTER_MEMBER) ‖ isAllowed([MANAGE_REGISTRATIONS], event)` | Q1 |
| `RegistrationManagementQuery.grantedMembers`/`grantedOthers` (`:179-187`), used by `managedMembers` (`:162-171`) and `mayChangeRegistrationOfOthers` (`:107-110`) | `targetIdsOf(REGISTER_MEMBER, MEMBER)` | Q4 *members acted for* |
| `RegistrationEligibility.windowFor` (`RegistrationEligibility.java:36-40`) | `isAllowed(REGISTRATION_ACCESS_AUTHORITIES, event)` | Q1 (the `MEMBER`-typed authority finds no member target, so it counts only when held over everyone) |
| `EventRegistrationService.listRegistrations` sorting flag (`EventRegistrationService.java:137-138`) | same as `windowFor` | Q1 |
| `EventRegistrationService.registrationDefaults` (`:147-153`, with explanatory comment) | `has(REGISTER_MEMBER, member)` | Q3 *acts for this member* (no coordinator — ADR-013 consequence) |
| `EventManagementService.sharedServicesSummary` (`EventManagementService.java:163-169`) | same as `windowFor` | Q1 |
| `EventAffordanceSupport.canOverviewRegistrations` (`EventController.java:516-523`), called at `EventController.java:438, 477, 742` and `EventRegistrationController.java:212` | same as `windowFor` | Q1 |

Also found, outside the event-scoped questions:

- `EventRegistrationService.getRegistration` (`:162`) passes `has(REGISTER_MEMBER)` (registrations manager) as `mayViewDraft`, while `getEvent` lets only `EVENTS_MANAGE` holders and coordinators see a DRAFT (`DraftVisibility`, `EventManagementService.java:223-229`; `events.yaml` `getEvent`). Covered on purpose by `EventRegistrationServiceTest` ("lets a caller with EVENTS:REGISTER_MEMBER see a draft event"). An event never returns to DRAFT (`Event.java`: only `ACTIVE`/`CANCELLED`/`FINISHED` transitions), so the rule can matter only for registrations created while DRAFT. See open question 2.
- `AttendanceOverviewAccess.mayOpen` (`AttendanceOverviewController.java:160-163`): `FINANCE_MANAGE ‖ has(REGISTER_MEMBER)` — "registrations manager", not event-scoped.
- `Event.registerMember` (`Event.java:917-919`): `driver.equals(actor)` → "only own registration may offer a car". This is a domain rule (a car is always driven by the user who offers it), stated as such in `auta-02` design.md D2. Not authorization; stays.

Corrections to the review's evidence:

- The scope differences are **intentional**, not drift. `event-carpooling/spec.md` says seating is open to "whoever manages the passenger's registrations … the driver … the event coordinator and the registrations manager", while changing or cancelling a car is open to "the driver, and the event coordinator or the registrations manager" — a guardian may seat their child but may not cancel another parent's car. `auta-02` design.md D3 tabulates exactly these rules. `event-registrations/spec.md` (Managing Another Member's Registrations; Accommodation List; Register/Edit/Unregister "after the deadline only the registrations manager and the event's coordinator") gives Q1 and Q2.
- `mayManage` and `managesAllMembers` are not "composed differently" from `windowFor` in meaning: by the evaluator rule all four are the same Q1, written in two shapes. So there are three event questions (plus the member list), written in five shapes.
- `EventTransportServiceTest` has 6 `when(authorizationEvaluator…)` stubs and no `verify`, not ~13. The point stands: they stub call shapes (`isAllowed(List.of(MANAGE_REGISTRATIONS), …)` vs `has(REGISTER_MEMBER)`), so an equivalent rewrite breaks them. Similar stubs: `RegistrationEligibilityTest` (`isAllowed(anyCollection(), any())`), `EventRegistrationServiceTest` (6), `EventManagementServiceTest` (1 for the summary).
- No behaviour bug was found in this area, so there are no fixes to fold in.

## Goals / Non-Goals

**Goals:**

- One module in `events` that names each distinct "acting for others at an event" question once, with the reason in its Javadoc (locality).
- Callers read as the specification does ("registrations manager or coordinator"), not as authority algebra.
- Tests of the questions at one interface; caller tests stop mocking `AuthorizationEvaluator` by call shape.
- Stay inside ADR-010 / ADR-013: every answer still comes from `AuthorizationEvaluator` over the request snapshot.

**Non-Goals:**

- No change to who may do what, to `x-klabis-authority` in `events.yaml`, to link/affordance visibility, or to error types.
- No change in `common.authorization` (no new evaluator method, no new authority, no new `RelationshipSource`).
- Declaratively guarded operations (`registerForEvent`, `editRegistration`, `unregisterFromEvent`, `getRegistration`) keep their `@HasAuthority`/`@TargetId` guard; the module does not duplicate method security.
- The driver rules (`Car.isDrivenBy`, the "own registration offers a car" domain rule) stay in `EventTransportService` / `Event`.
- `UnregisterReasonPolicy` (reason required unless self or guardian) is a business rule, not authorization; untouched.
- `DraftVisibility` and `AttendanceOverviewAccess` stay as they are; only `getRegistration` stops serving DRAFT events (fix).

## Decisions

### D1: `EventActingCapacity` — the deepened module (recommended)

A public `@Component` in `events.application`, an in-process module over `AuthorizationEvaluator`:

```java
/**
 * Whom the current user may act for at an event, over the permission snapshot of the request (ADR-010).
 * The registrations manager holds EVENTS_REGISTER_MEMBER over every member; whoever manages a member's
 * registrations (the member, a legal guardian, a trainer, a delegating free-group leader) holds it over that
 * member; a coordinator holds EVENTS_MANAGE_REGISTRATIONS over the event.
 */
@Component
public class EventActingCapacity {

    EventActingCapacity(AuthorizationEvaluator authorizationEvaluator) { … }

    /** The registrations manager or a coordinator of the event: event-wide registration data, the late
     *  registration window, any car, every member on "Správa přihlášek". */
    public boolean actsForEveryoneAt(EventId event);
        // = has(EVENTS_REGISTER_MEMBER) || has(EVENTS_MANAGE_REGISTRATIONS, event)

    /** Manages the member's registrations, or coordinates the event: seating and unseating the member. */
    public boolean actsForMemberAt(EventId event, MemberId member);
        // = has(EVENTS_REGISTER_MEMBER, member) || has(EVENTS_MANAGE_REGISTRATIONS, event)

    /** The members acted for at the event: everyone (actsForEveryoneAt) or the members held over through
     *  specific grants, the user's own member included when self-granted. */
    public ActedFor actedForAt(EventId event);

    public sealed interface ActedFor {
        enum Everyone implements ActedFor { INSTANCE }
        record Only(Set<MemberId> members) implements ActedFor {
            public boolean includesOthersThan(@Nullable MemberId self) { … }
        }
    }
}
```

- **Invariants:** pure function of the request snapshot; no I/O, no exceptions (the snapshot is memoized, ADR-010). Without an authenticated user every answer is `false` / `Only(∅)`. `actsForEveryoneAt(e) ⇒ actsForMemberAt(e, m)` for every `m`
- **Error modes:** none; callers keep throwing `AccessDeniedException` / `AccommodationListAccessDeniedException` themselves, so status codes and error types stay.
- **Shape follows `DraftVisibility`** (`All` / `Only(ids)`), an existing precedent in the same package.
- **Callers after the change:**

| Caller | Becomes |
|---|---|
| `EventTransportService.maySeat` | `(car.isDrivenBy(actor) && …) ‖ capacity.actsForMemberAt(event, member)` |
| `EventTransportService.mayManage` | `car.isDrivenBy(actor) ‖ capacity.actsForEveryoneAt(event)` |
| `RegistrationManagementQuery.managedMembers` / `mayChangeRegistrationOfOthers` | switch over `capacity.actedForAt(event)`; `managesAllMembers`, `grantedMembers`, `grantedOthers` deleted |
| `RegistrationEligibility.windowFor` | `capacity.actsForEveryoneAt(event)`; the `AuthorizationEvaluator` dependency goes |
| `EventRegistrationService.listRegistrations` | sorting flag `capacity.actsForEveryoneAt(event)` |
| `EventRegistrationService.registrationDefaults` | unchanged: keeps `has(EVENTS_REGISTER_MEMBER, member)` and its comment (one caller, no spec name; decided with the user) |
| `EventRegistrationService.getRegistration` | never serves a DRAFT event (`getEvent(eventId, false)`) — the fix |
| `EventManagementService.sharedServicesSummary` | `capacity.actsForEveryoneAt(event)` |
| `EventAffordanceSupport.canOverviewRegistrations` | deleted; the four controller call sites ask `capacity.actsForEveryoneAt(eventId)` |

- **Deletion test:** deleting `EventActingCapacity` would scatter the same expressions back into seven places — the module earns its keep. Deleted by this change: `RegistrationEligibility.REGISTRATION_ACCESS_AUTHORITIES`, `RegistrationManagementQuery.managesAllMembers`/`grantedMembers`/`grantedOthers`, `EventAffordanceSupport.canOverviewRegistrations`, the `AuthorizationEvaluator` field of `RegistrationEligibility` and `EventTransportService` (the latter keeps only the capacity).
- **Dependency category:** in-process. The only collaborator is `AuthorizationEvaluator`, itself in-process over the snapshot in the `SecurityContext`. Tests use the real thing: `SecurityContextAuthorizationEvaluator.create()` plus an authentication built from `TestSnapshots.of(overAll, overTargets)` (pattern already used in `ViewableAccountsServiceTest`). No mock, no new adapter.
- **Controllers** may call it directly: ADR-017 keeps "HAL link visibility decided by a domain predicate or a primary-port query" in infrastructure, and `EventRegistrationController` already depends on the application component `UnregisterReasonPolicy`. Decided with the user (decision 5).

### D2: Name the questions after the actors, not the authorities

Method names speak about whom the user acts for, matching the spec wording ("registrations manager", "the coordinator of an event", "manages a member's registrations"). The authority constants appear only inside the module. This is the reason the module exists; naming it `RegistrationAuthorities` or exposing `isAllowed`-style parameters would rebuild the shallow interface.

## Alternatives considered

- **A. Named predicates in `common.authorization`** (e.g. `AuthorizationEvaluator.hasOverAllOrOver(A, B, target)`). Rejected: `common` knows nothing of registrations managers or coordinators, so the names would stay authority algebra and every event caller would still compose them; locality stays in the events module either way. It would also widen the evaluator's interface for one module.
- **B. A per-event value object `ActingCapacity of(Event)` computed once** (record with `everyone`, `members`, and `forMember(m)`), passed down into `RegistrationEligibility.of`, transport views etc. More leverage for list views (one computation per request), but it changes the signatures of `RegistrationEligibility` and the transport views and has to be threaded through callers that today ask once; with the expected load the repeated snapshot lookups cost nothing (KISS). Kept as a possible later step if ar01's shared-service view wants it.
- **C. Make the imperative checks declarative** (`x-klabis-authority` on `seatPassenger`, `updateCar`, `getAccommodationList`). Rejected: the driver branch and "the event offers the service" cannot be declared, and the `events.yaml` comments explain why `getRegistrationManagement` cannot be guarded declaratively. The imperative checks are legitimate per `backend-patterns` `authorization.md`; they just need one home.

## Testing

Replace, don't layer:

- **New `EventActingCapacityTest`** (plain unit test, real evaluator, `TestSnapshots`): a table over actors — registrations manager, coordinator of this event, coordinator of another event, legal guardian (grant over the child), self-granted member, member without grants, unauthenticated — × the three questions (`actsForEveryoneAt`, `actsForMemberAt`, `actedForAt`). This is the only place that asserts which grant opens which question.
- **`EventTransportServiceTest`**: the 6 evaluator stubs go; the authorization cases ("the registrations manager and the event coordinator manage any car", member-scoped seating) shrink to one case per branch (driver / capacity yes / capacity no) using the real capacity over a test snapshot.
- **`RegistrationEligibilityTest`**: the two `isAllowed(anyCollection(), any())` stubs become a real capacity with/without the registrations-manager grant; window logic tests stay.
- **`RegistrationManagementQueryTest`**, **`EventRegistrationServiceTest`** (stubs at ~725, 868, 881, 910-936, 1010), **`EventManagementServiceTest`** (summary stub at ~96): stubs replaced by a test snapshot; the `EventRegistrationServiceTest` case "lets a caller with EVENTS:REGISTER_MEMBER see a draft event" is inverted to "does not serve a registration of a draft event, also not to the registrations manager".
- **Unchanged** regression net: `@WebMvcTest` controller tests with `@WithKlabisMockUser(targetGrants=…)` and E2E carpooling/registration scenarios — they must pass without edits, which is the behaviour-preservation check.

## Migration Plan

Vertical, each phase committable with green tests:

1. Add `EventActingCapacity` + `EventActingCapacityTest`; switch `RegistrationEligibility.windowFor` and its test.
2. Event-wide reads: `listRegistrations` sorting, `sharedServicesSummary`, `canOverviewRegistrations` call sites; delete `REGISTRATION_ACCESS_AUTHORITIES` and `canOverviewRegistrations`.
3. "Správa přihlášek": `RegistrationManagementQuery` on `actedForAt`; delete the three private methods.
4. Carpooling: `EventTransportService.maySeat`/`mayManage`; rewrite `EventTransportServiceTest` authorization cases.
5. Fix: `getRegistration` never serves a DRAFT event; invert the service test first (failing), then change the call.

Rollback: each phase is a plain revert; nothing persisted or exposed changes.

## Risks / Trade-offs

- [Equivalence slips during the rewrite, e.g. Q1 written with the member target] → `EventActingCapacityTest` table pins every actor; MockMvc and E2E suites run unchanged.
- [Another shallow helper next to `AuthorizationEvaluator`] → it holds only questions with an event-domain name; anything generic stays in the evaluator. If a question is used once and has no spec name, it does not belong here.
- [Collision with ar01 in `EventTransportService` and `EventManagementService.sharedServicesSummary`] → land ar04 first (smaller, mechanical) or rebase ar01 onto it; the change at each site is one line.

## Open Questions

None open; see the decisions below.

## Decisions taken with the user (2026-12-30)

1. **Name:** `EventActingCapacity` with `actsForEveryoneAt` / `actsForMemberAt` / `actedForAt`.
2. **"Acts for this member" is dropped.** It had one caller (`registrationDefaults`) and no spec name; the one-line check and its comment stay there.
3. **Draft visibility in `getRegistration` is folded in as a fix:** it never serves a DRAFT event, in line with "Registrations List Not Accessible for DRAFT Events". The change stays spec-free, because no registration can exist on a DRAFT event (registering needs ACTIVE, and an event never returns to DRAFT).
4. **`AttendanceOverviewAccess` stays outside** the module, which stays event-scoped.
5. **Controllers** call the module directly, as they already do with `UnregisterReasonPolicy` (ADR-017).
6. **Car rules** that check the driver stay in `EventTransportService` / ar01's `EventTransport`.

## Proposed glossary terms

Added to GLOSSARY.md (Events) by task 6.2.

- **Registrations manager** (správce přihlášek): a user who holds the right to manage the registrations of every member, on every event; may also register, edit and unregister after the deadline until the event date, sees event-wide registration data, may change or cancel any car and sees every member on "Správa přihlášek". _Avoid_: admin, registration admin, global REGISTER_MEMBER.
- **Acting for a member** (správa přihlášek člena): managing a member's registrations — registering, editing, unregistering, seating them in a car and unseating them from it. Held by the member themself, their legal guardians, the trainers of their training group, leaders of a free group that delegates it, and the registrations manager; on one event also by its coordinators. _Avoid_: on behalf of, managed member check, can-register-other.

## Relationships

- **review-ar01-event-shared-service-view** — overlaps in `EventTransportService` (`maySeat`/`mayManage`, `getTransportOverview`) and `EventManagementService.sharedServicesSummary`. No design conflict: ar01's shared-service view and `EventTransport` would call `actsForEveryoneAt` / `actsForMemberAt` instead of composing authorities. Order: ar04 first keeps ar01's diff free of authorization code; otherwise rebase.
- **review-ar02-registration-write-and-transport-mode** (frontend) — none; the HAL affordances it consumes are unchanged.
- **review-ar03, ar05, ar06, ar07** — no dependency or conflict.
