# Tasks

## 1. Changes of one event at the same moment do not overwrite each other

The version check, the repeats and the example data belong to one commit: without the repeats users would see conflict errors, and without the example data the application would not start.

- [ ] 1.1 Write failing test: saving an outdated copy of an event is refused with a version conflict. It replaces `EventJdbcRepositoryTest#shouldEnforceUniqueConstraintOnEventIdAndMemberId`; verify it fails because the save succeeds (precedent: `OptimisticLocking` in `UserJdbcRepositoryTest`)
- [ ] 1.2 Write failing integration test: several members registering for one event at once are all stored, and the same member registering twice at once is stored once and refused once (precedent: `TrainingGroupPlacementConcurrencyIntegrationTest`); verify registrations are lost before the change
- [ ] 1.3 Carry the version in `EventMemento` and verify the test from 1.1 passes
- [ ] 1.4 Repeat register, edit, unregister, excuse, withdraw excuse and mark presence on a version conflict (design D3) and verify the test from 1.2 passes
- [ ] 1.5 Write a test with a forced collision for each carpool change (offer, change and cancel a car, seat and unseat a passenger), including the last free seat taken by two passengers at once; verify it fails with a version conflict, add the repeats to the transport service and verify it passes
- [ ] 1.6 Write a test with a forced collision with a registration for event edit, tags, publish and cancel; verify it fails with a version conflict, add the repeats to the event management service and verify both changes are kept
- [ ] 1.7 Correct the example data to continue with the saved copy of the event (design D6); verify by starting the application with the `example-data` profile on an empty database and seeing both the member and the admin registered for the first event
- [ ] 1.8 Document the response 409 of the five carpool operations in `docs/openapi/spec/events.yaml` and regenerate what depends on it; verify the specification validation and both builds pass
- [ ] 1.9 Correct tests that save an outdated copy of an event, without bypassing the check; verify the tests of the `events` module pass

## 2. Background changes of events

- [ ] 2.1 Write failing test: the daily completion finishes a past event that is changed at the same moment; repeat the run on a version conflict and verify the test passes
- [ ] 2.2 Write failing test: the sanction for a missed fee selection unregisters the member from an event that is changed at the same moment; repeat it in `MembershipFeeEventListener` and verify the test passes
- [ ] 2.3 Write a test that an ORIS registration synchronisation colliding with another change of the event is postponed to the next run and nothing is lost; verify it passes without further production code

## 3. Outdated member edit is refused

The member already has a version, so this step introduces the hidden field and the handling of the refusal for all three forms.

- [ ] 3.1 Write failing tests: updating a member with an older version is refused with 409 `/errors/concurrent-update` and changes nothing, a request without the version is refused with 400, and the current version is accepted
- [ ] 3.2 Add `version` to the member detail and to the update request with the template type `hidden` in `docs/openapi/spec/members.yaml` (design D5); verify a template test sees it for an administrator and for a member editing their own profile
- [ ] 3.3 Compare the version in the transaction of the update and report a difference by a separate exception that is not repeated (design D4); verify the tests from 3.1 pass
- [ ] 3.4 Write failing frontend tests and implement: a `hidden` field is not rendered in a generated or custom layout and its initial value is sent; after the page data are refreshed in the background the form still sends the version it was opened with; verify the tests pass
- [ ] 3.5 Write failing frontend test and implement: after a 409 `/errors/concurrent-update` response the loaded data are fetched again, the message is shown and the typed values stay in the form; verify the test passes
- [ ] 3.6 Correct tests and E2E steps that update a member so that they send the version (`frontend/e2e/steps/members.steps.ts`); verify the `members` tests and the E2E feature `members` pass

## 4. Outdated registration edit is refused

- [ ] 4.1 Write failing tests of the event for the registration version: it is raised by a change of each value of the edit form, by values taken over from ORIS, and for the driver when a car is offered, its seats changed or it is cancelled; it is not raised by seating, presence, an excuse, a change of another registration or a save without a change
- [ ] 4.2 Add the registration version with its column in `V001`, raised by comparing the values remembered at loading (design D4); verify the tests from 4.1 pass and a persistence test keeps the version after the event is saved again
- [ ] 4.3 Write failing tests: a registration edit with an older version is refused with 409 and is not repeated; it is accepted after other members registered and after the member was seated in a car; verify they fail
- [ ] 4.4 Add `version` to the registration detail, the registration management rows and the edit request in `docs/openapi/spec/events.yaml` and compare it in the edit; verify the tests from 4.3 pass
- [ ] 4.5 Write failing frontend test and implement: the registration dialog opens from freshly loaded data, so it can be saved after a refusal; verify the test passes
- [ ] 4.6 Write failing frontend tests and implement for "Správa přihlášek": a changed row sends the version remembered at the first change, also after the table data are refreshed; a refused row shows the message and keeps its values while the others are saved; verify the tests pass
- [ ] 4.7 Correct backend and E2E tests that edit a registration so that they send the version; verify the `events` tests pass

## 5. Outdated event edit is refused

- [ ] 5.1 Write failing tests of the event for the event data version: it is raised by a change of each value of the edit form and by values taken over from ORIS; it is not raised by registrations, cars, tags, publishing or a save without a change
- [ ] 5.2 Add the event data version with its column in `V001`, raised the same way as in 4.2; verify the tests from 5.1 pass
- [ ] 5.3 Write failing tests: an event edit with an older version is refused with 409 and is not repeated; it is accepted after members registered; two edits with the same version at once end with one saved and one refused; verify they fail
- [ ] 5.4 Add `version` to the event detail and the edit request in `docs/openapi/spec/events.yaml` and compare it in the update; verify the tests from 5.3 pass
- [ ] 5.5 Write a frontend test that the event edit form sends the version it was opened with, also when opened from the events list; verify it passes
- [ ] 5.6 Correct backend and E2E tests and support code that edit an event so that they send the version (`frontend/e2e/support/eventsApi.ts`); verify the `events` tests pass
- [ ] 5.7 Add one E2E scenario: a registration edited in two browser sessions; the later save is refused, and after opening the form again it succeeds; verify it passes

## 6. Event types, disciplines and category presets

- [ ] 6.1 Write failing tests: saving an outdated copy of an event type, a discipline and a category preset is refused with a version conflict
- [ ] 6.2 Carry the version in the three mappings and verify the tests from 6.1 and the tests of the `events` module pass

## 7. Documentation and final checks

- [ ] 7.1 Record decision D1 as a new ADR in `docs/design-decisions.md` with the variants, the reasons and the conditions for reconsidering it; verify the number follows the last ADR
- [ ] 7.2 Record decisions D4 and D5 (version of the edited data, hidden form field) as a second ADR and describe how to add the check to another form in the skills `backend-patterns` and `hal-navigator-patterns`; verify the text matches the code
- [ ] 7.3 Extend "Retry for listeners changing a shared aggregate" in `backend/docs/EVENT-DRIVEN-ARCHITECTURE.md` by the repeat on application services and the rule that it must wrap the transaction; verify the text matches the code
- [ ] 7.4 Run all backend and frontend tests and the E2E tests against an instance with example data; verify all pass
- [ ] 7.5 Add the label `BackendCompleted` to issue #545 before opening the implementation PR and verify the issue shows it

## Workflow follow-up

- Close issue #545 with the implementation PR.
