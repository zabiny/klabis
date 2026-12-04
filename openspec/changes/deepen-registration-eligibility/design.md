## Context

Three facts decide which registration action a member is offered and allowed:

- **Registration window** — `Event.areRegistrationsOpen()` (ACTIVE, deadline not passed, event not started). `Event.registerMember` / `editRegistration` / `unregisterMember` enforce it themselves and throw `RegistrationNotOpenException` with the specific reason.
- **Sanction** — `MemberRegistrationSanctionPort.isMemberBlocked(memberId)` (cached). Enforced only by `EventRegistrationService.registerMember`, before the event is loaded.
- **Existing registration** — `Event.findRegistration(memberId)`. `registerMember` throws `DuplicateRegistrationException`; edit/unregister throw `RegistrationNotFoundException`.

Four postprocessors re-derive the combination:

| Caller | Register offered when | Edit / unregister offered when |
|---|---|---|
| `EventAffordanceSupport.addRegistrationAffordances` (event detail, event list row) | ACTIVE ∧ open ∧ member ∧ not registered ∧ not blocked, plus `newRegistration` link | ACTIVE ∧ open ∧ registered |
| `RegistrationDetailsPostprocessor`, prefill | ACTIVE ∧ open ∧ not blocked | — |
| `RegistrationDetailsPostprocessor`, existing | — | open |
| `RegistrationSummaryPostprocessor` (registration row) | — | open (edit only) |

The rule is tested through `EventControllerTest` and `EventRegistrationControllerTest`; `EventRegistrationServiceTest` has no sanction test at all.

## Goals / Non-Goals

**Goals:**
- One place answers "which registration actions may M take on E, and why not".
- Offered and enforced sanction come from that one place.
- Affordance building for registration actions lives in one function.
- The rule is unit-tested at the module's interface; web-slice tests verify wiring only.

**Non-Goals:**
- Changing any rule, affordance, link, error type or status.
- Authorization — who may act for which member stays with `@HasAuthority`/`klabisAfford` (ADR-010/013), including the inline `EVENTS_REGISTER_MEMBER` check in `getRegistration` (ADR-013).
- Management affordances (update / publish / cancel), DRAFT visibility, coordinator handling.
- Replacing `LocalDate.now()` in `Event` with `Clock` — a separate follow-up change.
- Exposing refusal reasons in the API.

## Decisions

**D1 — Application-level module, not an aggregate method.** `RegistrationEligibility` lives in `events.application` and composes the `Event` and `MemberRegistrationSanctionPort`; the aggregate stays unaware of sanctions. Rejected: a query on `Event` taking the sanction as a parameter (would pull a cross-aggregate concern into `Event`'s interface and into its 159 registration call sites); leaving the rule in `EventAffordanceSupport` (stays web-slice-only).

**D2 — Concrete class, one query, no interface.**

```java
@Component
public class RegistrationEligibility {
    public RegistrationOptions of(Event event, MemberId memberId) { ... }
}

public record RegistrationOptions(Map<RegistrationAction, Refusal> refused) {
    public boolean allows(RegistrationAction action) { ... }
    public Optional<Refusal> refusalOf(RegistrationAction action) { ... }
}

public enum RegistrationAction { REGISTER, EDIT, UNREGISTER }
public enum Refusal { REGISTRATIONS_CLOSED, MEMBER_BLOCKED, ALREADY_REGISTERED, NOT_REGISTERED }
```

Only the `events` module uses it, so it is not a `@PrimaryPort` and needs no named interface; one adapter would make an interface a hypothetical seam. It takes the loaded `Event`, not an `EventId`, because every caller already holds it. Exact names of the record's accessors are left to implementation; the shape (allowed set + one refusal per refused action) is fixed.

**D3 — Rules and refusal priority, taken over unchanged.**

- `REGISTER`: refused `MEMBER_BLOCKED` if blocked, else `REGISTRATIONS_CLOSED` if the window is closed, else `ALREADY_REGISTERED` if registered.
- `EDIT`, `UNREGISTER`: refused `REGISTRATIONS_CLOSED` if the window is closed, else `NOT_REGISTERED` if not registered. The sanction is not consulted.

The sanction comes first for `REGISTER` because the service checks it first today, so a blocked member keeps getting `MemberRegistrationBlockedException` regardless of the window. `of` consults the sanction port once per call; the port is cached, so the cost per event row is the same as today.

**D4 — Enforcement: the service throws only what the aggregate cannot.** `EventRegistrationService.registerMember` loads the event, asks `of(event, memberId)` and throws `MemberRegistrationBlockedException` on `MEMBER_BLOCKED`. For every other refusal it calls `event.registerMember(...)` as today, so the aggregate throws the precise `RegistrationNotOpenException` variant (`eventNotActive` / `deadlinePassed` / `eventStarted`) or `DuplicateRegistrationException`. This keeps `Event.registrationsOpenViolation()` private and avoids mapping refusals back to exceptions the aggregate already owns. `editRegistration` and `unregisterMember` keep calling the aggregate directly: the module would add nothing the aggregate does not already enforce.

**D5 — One affordance builder.** `EventAffordanceSupport` gets one function that, from `RegistrationOptions`, the event, the member and the set of actions the caller renders, adds:

- `REGISTER` → `registerForEvent` affordance with `categoryId` inline options, and the `newRegistration` link when the caller asks for it (event detail and event list row)
- `EDIT` → `editRegistration` affordance with `categoryId` inline options
- `UNREGISTER` → `unregisterFromEvent` affordance

Callers: event detail / list row render `{REGISTER, EDIT, UNREGISTER}` (+ `newRegistration`); registration detail renders `{REGISTER}` for prefill and `{EDIT, UNREGISTER}` otherwise; registration row renders `{EDIT}`. `shouldOfferRegistration` and the postprocessors' `MemberRegistrationSanctionPort` fields are removed; the postprocessors inject `RegistrationEligibility` instead. The "no member profile → no registration affordances" rule stays in the event postprocessors (`currentMemberId == null` → module not asked).

**D6 — Tests at the module's interface.**

- `RegistrationEligibilityTest` (plain JUnit): real `Event` built in each state, fake `MemberRegistrationSanctionPort`. Covers every action × {window open/closed by each reason} × {registered/not} × {blocked/not} and the refusal priority of D3. Deadlines are set relative to today (see Risks).
- `EventRegistrationServiceTest`: blocked member → `MemberRegistrationBlockedException` and the event is not saved; non-blocked member with closed window / duplicate → the aggregate's exception propagates.
- `EventControllerTest` / `EventRegistrationControllerTest`: before deleting, each rule-level test is listed against the unit case that now covers it (kept in the PR description). What stays per postprocessor: one test that an allowed action renders its affordance (incl. `categoryId` options / `newRegistration` where relevant) and one that a refused action renders none. `sanctionedMemberIsStillBlocked` (the 4xx on submit) stays as the end-to-end proof of enforcement.

## Risks / Trade-offs

- **Blocked member on a non-existent event.** Today the sanction is checked before the event is loaded, so this answers `MemberRegistrationBlockedException`; after D4 the event is loaded first and the answer is `EventNotFoundException`. No spec, test or client path depends on it (the frontend only offers registration on events it has loaded); accepted.
- **Prefill for an already registered member.** The `newRegistration=true` prefill used to offer `registerForEvent` to a member who is already registered (submitting it ended in a 409); it now offers nothing, because the module refuses `REGISTER` with `ALREADY_REGISTERED`. The SPA opens the prefill only through the `newRegistration` link, which is sent only to a member who is not registered, so the case is reachable only by a direct API call; accepted.
- **Deadline boundary not deterministic.** `Event` still uses `LocalDate.now()`, so unit tests set deadlines to yesterday / tomorrow and cannot pin the deadline day itself. → Follow-up change introduces `Clock` (ADR-006).
- **Deleting web-slice tests can drop coverage silently.** → The test-to-unit-case mapping is a task of its own and must be complete before a test is removed.
- **Parallel work on registration affordances.** `event-registration-pricing` will add to the register/edit affordances. → Implement one after the other; the builder from D5 is where that change's form options would go.
