# Tasks

## 1. Registrations of one event do not overwrite each other

The version check, the repeats in both services and the example data belong to one commit: without the repeats members would see conflict errors, and without the example data the application would not start.

- [ ] 1.1 Write failing test: saving an outdated copy of an event is refused with a version conflict. It replaces `EventJdbcRepositoryTest#shouldEnforceUniqueConstraintOnEventIdAndMemberId`; verify it fails because the save succeeds (precedent: `OptimisticLocking` in `UserJdbcRepositoryTest`)
- [ ] 1.2 Write failing integration test: several members registering for one event at once are all stored, and the same member registering twice at once is stored once and refused once (precedent: `TrainingGroupPlacementConcurrencyIntegrationTest`); verify registrations are lost before the change
- [ ] 1.3 Carry the version in `EventMemento` and verify the test from 1.1 passes
- [ ] 1.4 Repeat register, edit, unregister, excuse, withdraw excuse and mark presence on a version conflict (design D3) and verify the test from 1.2 passes
- [ ] 1.5 Write a test with a forced collision for each carpool change (offer, change and cancel a car, seat and unseat a passenger), including the last free seat taken by two passengers at once; verify it fails with a version conflict, add the repeats to the transport service and verify it passes
- [ ] 1.6 Correct the example data to continue with the saved copy of the event (design D4); verify by starting the application with the `example-data` profile on an empty database and seeing both the member and the admin registered for the first event
- [ ] 1.7 Document the response 409 of the five carpool operations in `docs/openapi/spec/events.yaml` and regenerate what depends on it; verify the specification validation and both builds pass
- [ ] 1.8 Correct tests that save an outdated copy of an event, without bypassing the check; verify the tests of the `events` module pass

## 2. Colliding event changes and background changes

- [ ] 2.1 Write a test that an event edit colliding with a registration is refused, the registration stays stored and the response is 409 `/errors/concurrent-update`; verify it passes without further production code
- [ ] 2.2 Write failing test: the daily completion finishes a past event that is changed at the same moment; repeat the run on a version conflict and verify the test passes
- [ ] 2.3 Write failing test: the sanction for a missed fee selection unregisters the member from an event that is changed at the same moment; repeat it in `MembershipFeeEventListener` and verify the test passes
- [ ] 2.4 Write a test that an ORIS registration synchronisation colliding with another change of the event is postponed to the next run and nothing is lost; verify it passes without further production code

## 3. Event types, disciplines and category presets

- [ ] 3.1 Write failing tests: saving an outdated copy of an event type, a discipline and a category preset is refused with a version conflict
- [ ] 3.2 Carry the version in the three mappings and verify the tests from 3.1 and the tests of the `events` module pass

## 4. Documentation and final checks

- [ ] 4.1 Record decision D1 as a new ADR in `docs/design-decisions.md` with the variants, the reasons and the conditions for reconsidering it; verify the number follows the last ADR
- [ ] 4.2 Extend "Retry for listeners changing a shared aggregate" in `backend/docs/EVENT-DRIVEN-ARCHITECTURE.md` by the repeat on application services and the rule that it must wrap the transaction; verify the text matches the code
- [ ] 4.3 Run all backend tests and the E2E tests against an instance with example data; verify all pass
- [ ] 4.4 Add the label `BackendCompleted` to issue #545 before opening the implementation PR and verify the issue shows it

## Workflow follow-up

- Close issue #545 with the implementation PR.
