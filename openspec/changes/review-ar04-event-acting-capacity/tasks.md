## 1. `EventActingCapacity` and the late registration window

- [x] 1.1 Write failing `EventActingCapacityTest` (plain unit test, real `SecurityContextAuthorizationEvaluator` over `TestSnapshots`): a table of actors (registrations manager, coordinator of this event, coordinator of another event, legal guardian with a grant over the child, self-granted member, member without grants, unauthenticated) × `actsForEveryoneAt`, `actsForMemberAt`, `actedForAt` (incl. `Only.includesOthersThan(self)`), and the invariant `actsForEveryoneAt(e) ⇒ actsForMemberAt(e, m)`; verify it fails for the missing class.
- [x] 1.2 Implement `EventActingCapacity` in `events.application` (public `@Component`, Javadoc naming the spec roles; `ActedFor` with `Everyone` / `Only(Set<MemberId>)`); verify `EventActingCapacityTest` passes.
- [x] 1.3 Switch `RegistrationEligibility.windowFor` to `actsForEveryoneAt` and drop its `AuthorizationEvaluator` dependency; replace the evaluator stubs in `RegistrationEligibilityTest` with a real capacity with/without the registrations-manager grant (also the late-window cases of `EventRegistrationServiceTest`, which builds `RegistrationEligibility`; `EventsWebMvcMockitoBeans` imports `EventActingCapacity`); verify the window tests pass unchanged in intent.

## 2. Event-wide reads

- [x] 2.1 Replace the evaluator stubs for the sorting flag in `EventRegistrationServiceTest` and for the summary in `EventManagementServiceTest` with test snapshots; verify they pass on today's code.
- [x] 2.2 Switch `EventRegistrationService.listRegistrations` (sorting flag), `EventManagementService.sharedServicesSummary` and the four `canOverviewRegistrations` call sites in the controllers to `actsForEveryoneAt`; delete `RegistrationEligibility.REGISTRATION_ACCESS_AUTHORITIES` and `EventAffordanceSupport.canOverviewRegistrations`; verify the service tests and the unchanged `@WebMvcTest` controller tests pass.

## 3. "Správa přihlášek"

- [x] 3.1 Replace the evaluator stubs in `RegistrationManagementQueryTest` with test snapshots (registrations manager, coordinator, guardian, self only); verify they pass on today's code.
- [x] 3.2 Switch `RegistrationManagementQuery.managedMembers` / `mayChangeRegistrationOfOthers` to a switch over `actedForAt(event)`; delete `managesAllMembers`, `grantedMembers` and `grantedOthers`; verify `RegistrationManagementQueryTest` and `EventRegistrationManagementControllerTest` pass.

## 4. Carpooling

- [x] 4.1 Rewrite the authorization cases of `EventTransportServiceTest` to one case per branch (driver / capacity yes / capacity no) over a real capacity and test snapshot, removing the 6 evaluator stubs; verify they pass on today's code.
- [x] 4.2 Switch `EventTransportService.maySeat` to `actsForMemberAt` and `mayManage` to `actsForEveryoneAt`, keeping the driver checks in the service; the service drops its `AuthorizationEvaluator` field; verify `EventTransportServiceTest` and `EventTransportControllerTest` pass.

## 5. Fix: no registration of a DRAFT event

- [x] 5.1 Invert the `EventRegistrationServiceTest` case "lets a caller with EVENTS:REGISTER_MEMBER see a draft event" to "does not serve a registration of a draft event, also not to the registrations manager"; verify it fails.
- [x] 5.2 Change `EventRegistrationService.getRegistration` to `getEvent(eventId, false)`; verify the inverted test and the registration controller tests pass.

## 6. Integration

- [ ] 6.1 Run the full backend test suite and the carpooling and registration E2E features against a local run; verify everything passes without edits to controller tests or E2E steps, and `grep -rn "EVENTS_REGISTER_MEMBER\|EVENTS_MANAGE_REGISTRATIONS" backend/src/main/java/com/klabis/events/application` shows them only in `EventActingCapacity`, `registrationDefaults`, declarative guards and `RegistrationManagementQuery.freeGroups` (which selects free groups delegating the authority, not an authorization check).
- [ ] 6.2 Add the glossary terms "Registrations manager" and "Acting for a member" from design.md to `GLOSSARY.md`; verify the definitions match the module's Javadoc.
- [ ] 6.3 Run code review over the whole branch and put its fixes into a follow-up commit.

## Workflow follow-up

- If review-ar01 lands first, rebase its `EventTransportService` / `sharedServicesSummary` edits onto the capacity calls (one line per site); otherwise ar01 rebases onto ar04.
- Archive the change after review.
