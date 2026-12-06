## 1. Registration eligibility module and service enforcement

- [x] 1.1 Red: `RegistrationEligibilityTest` — every action × window open / closed (not active, deadline passed, event started) × registered / not × blocked / not, with the refusal priority of design D3 (real `Event`, fake `MemberRegistrationSanctionPort`)
- [x] 1.2 Green: `events/application/RegistrationEligibility` with `of(Event, MemberId)`, plus `RegistrationOptions`, `RegistrationAction`, `Refusal` (design D2, D3)
- [x] 1.3 Red: `EventRegistrationServiceTest` — blocked member gets `MemberRegistrationBlockedException` and nothing is saved; non-blocked member with a closed window or an existing registration gets the aggregate's exception
- [x] 1.4 Green: `EventRegistrationService.registerMember` loads the event, asks the module and throws `MemberRegistrationBlockedException` on `MEMBER_BLOCKED`; other refusals fall through to the aggregate (design D4)
- [x] 1.5 Verify: events module tests green (`EventControllerTest`, `EventRegistrationControllerTest` unchanged and green)

## 2. Affordance builder and postprocessors

- [x] 2.1 Map every rule-level test in `EventControllerTest` and `EventRegistrationControllerTest` that covers register / edit / unregister offering (window, sanction, registered state) onto the `RegistrationEligibilityTest` case that covers it; add missing unit cases first
- [x] 2.2 `EventAffordanceSupport` gets the single builder from design D5 (`RegistrationOptions` + event + member + rendered actions → affordances, `categoryId` options, optional `newRegistration` link)
- [x] 2.3 `EventDetailsPostprocessor` and `EventSummaryPostprocessor` switch to the module + builder; `addRegistrationAffordances` and `shouldOfferRegistration` are removed
- [x] 2.4 `RegistrationDetailsPostprocessor` (prefill → `{REGISTER}`, existing → `{EDIT, UNREGISTER}`) and `RegistrationSummaryPostprocessor` (`{EDIT}`) switch to the module + builder; their `MemberRegistrationSanctionPort` dependencies are removed
- [x] 2.5 Thin the mapped web-slice tests to one allowed + one refused wiring test per postprocessor; keep `sanctionedMemberIsStillBlocked`
- [x] 2.6 Verify: events module tests green; `grep` finds no `isMemberBlocked` / `areRegistrationsOpen` call in `events/infrastructure/restapi`

## 3. Verification

- [x] 3.1 Full backend test suite green
- [x] 3.2 E2E smoke of event registration scenarios against the local instance
- [x] 3.3 Code review (Klabis `code-review` skill) before commit
- [ ] 3.4 Create follow-up spec-free change for replacing `LocalDate.now()` in `Event` with `Clock` (ADR-006)
