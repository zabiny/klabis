## Why

The question "which registration actions may member M take on event E right now" has no owner. `Event` enforces the registration window, `EventRegistrationService` enforces the sanction, and four HAL postprocessors re-derive the same rule to decide which affordances to offer — the sanction is checked three times, "already registered" twice, and `shouldOfferRegistration` repeats an ACTIVE check `areRegistrationsOpen()` already contains. The rule can only be tested through `@WebMvcTest`. Events is the most active backend area, so every new registration rule today means touching up to five places.

## What Changes

```mermaid
flowchart LR
  subgraph today["today"]
    EA["EventAffordanceSupport"] -->|open + ACTIVE, blocked?| X1[" "]
    RS["RegistrationSummaryPostprocessor"] -->|open| X1
    RD["RegistrationDetailsPostprocessor"] -->|open + ACTIVE, blocked?| X1
    SVC["EventRegistrationService"] -->|blocked?| X1
  end
  subgraph after["after"]
    EA2["EventAffordanceSupport"] --> RE
    SVC2["EventRegistrationService"] --> RE
    RE["RegistrationEligibility<br/>window + sanction + registered"]
  end
```

- **New module `events.application.RegistrationEligibility`** — a concrete class with one query, `of(Event, MemberId)`, returning `RegistrationOptions`: the allowed actions (`REGISTER`, `EDIT`, `UNREGISTER`) and a refusal reason for each refused one. It composes `Event.areRegistrationsOpen()`, `MemberRegistrationSanctionPort.isMemberBlocked` and the member's existing registration. The rules are taken over unchanged:
  - `REGISTER` — registrations open, member not registered, member not blocked
  - `EDIT` / `UNREGISTER` — registrations open, member registered (the sanction plays no role)
- **`EventRegistrationService.registerMember` enforces through the module** instead of its own sanction check; the `Event` aggregate keeps its invariants (window, duplicate) as before and stays unaware of sanctions.
- **One affordance builder in `EventAffordanceSupport`** turns `RegistrationOptions` into the register / edit / unregister affordances, the `newRegistration` prefill link and the `categoryId` inline options. `EventDetailsPostprocessor`, `EventSummaryPostprocessor`, `RegistrationDetailsPostprocessor` and `RegistrationSummaryPostprocessor` call it and say which actions they render (a registration row renders `EDIT` only, as today). `shouldOfferRegistration` and the postprocessors' own sanction checks are removed.
- **Tests move to the module's interface**: a new unit `RegistrationEligibilityTest`; the rule-level web-slice tests in `EventControllerTest` / `EventRegistrationControllerTest` shrink to wiring tests, each deleted test first mapped onto a unit case.
- **`GLOSSARY.md`** carries the term *Registration eligibility* (already added).

No REST call, response shape, affordance, link, error type or status changes for any request a client can make.

## No Behavior Change Justification

**Specs reviewed:**

- `openspec/specs/event-registrations/spec.md` — *Register for Event*, *Unregister from Event*, *Edit Own Registration*, *Registration form driven by the registration representation* (incl. *Blocked member does not receive the register action*), *Registration Edit Dialog Offers Unregistering*: they describe exactly the rules the module takes over — open window for all three actions, the sanction blocking only registering. Who may act for which member (EVENTS:REGISTER_MEMBER, legal guardians, coordinators) stays with the declared authorization (ADR-010) and is untouched. *Registrations Entered In ORIS Appear In Klabis* (*Entry of a sanctioned member is brought in*) goes through `Event.syncRegistrationFromOris`, which does not pass the service or the module.
- `openspec/specs/events/spec.md` — unaffected: event lifecycle and management affordances (update / publish / cancel) are out of scope.
- `openspec/specs/non-functional-requirements/spec.md` — unaffected: no response format or link changes.

**Why no spec update is needed:** the change moves where an existing rule is decided, not what it decides. Every affordance and error the specs describe is produced for the same inputs as today.

## Impact

**Affected code (backend, `events` module):**

- New `events/application/RegistrationEligibility.java`, `RegistrationOptions` (with action and reason types).
- `events/application/EventRegistrationService.java` — sanction check replaced by the module.
- `events/infrastructure/restapi/EventController.java` (`EventAffordanceSupport`, `EventDetailsPostprocessor`, `EventSummaryPostprocessor`) and `EventRegistrationController.java` (`RegistrationDetailsPostprocessor`, `RegistrationSummaryPostprocessor`).
- Tests: new `RegistrationEligibilityTest`; `EventRegistrationServiceTest`, `EventControllerTest`, `EventRegistrationControllerTest` adjusted.

**Excluded:** authorization (ADR-010/013), the status-to-management-operations switch, DRAFT visibility, frontend deadline display, and `LocalDate.now()` in `Event` (follow-up change for `Clock`, ADR-006).

**Overlap:** the active change `event-registration-pricing` will also extend the registration affordances; implemented in parallel it would conflict in `EventAffordanceSupport`.

**APIs:** none. **Frontend:** none. **Build/dev workflow:** unchanged.
