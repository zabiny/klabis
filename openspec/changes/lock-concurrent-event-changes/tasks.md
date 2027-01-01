# Tasks

## 1. Changes of one event at the same moment are not lost

The version check and the example data belong to one commit: without the example data the application would not start.

- [x] 1.1 Write failing test: saving an outdated copy of an event is refused with a version conflict. It replaces `EventJdbcRepositoryTest#shouldEnforceUniqueConstraintOnEventIdAndMemberId`; verify it fails because the save succeeds (precedent: `OptimisticLocking` in `UserJdbcRepositoryTest`). The unique key on event and member stays covered by a test that inserts the second registration with direct SQL, because the repository no longer reaches it
- [x] 1.2 Write failing integration test: of two registrations for one event processed at the same moment one is stored and the other refused, and the refused one succeeds when repeated (precedent for a forced collision: `TrainingGroupPlacementConcurrencyIntegrationTest`); verify that before the change both succeed and one is lost
- [x] 1.3 Carry the version in `EventMemento` and verify the tests from 1.1 and 1.2 pass
- [x] 1.4 Correct the example data to continue with the saved copy of the event (design D7); verify by starting the application with the `example-data` profile on an empty database and seeing both the member and the admin registered for the first event
- [x] 1.5 Correct tests that save an outdated copy of an event, without bypassing the check (none was found); verify the tests of the `events` module pass
- [x] 1.6 Document the response 409 of the five carpool operations in `docs/openapi/spec/events.yaml` and regenerate what depends on it; verify the specification validation and both builds pass
- [x] 1.7 Write failing test: the sanction for a missed fee selection is applied although the event is changed at the same moment; repeat it in `MembershipFeeEventListener` by the existing rule for listeners (design D3) and verify the test passes

## 2. All aggregates are protected

- [x] 2.1 Write failing tests: saving an outdated copy of an event type, a discipline and a category preset is refused with a version conflict
- [x] 2.2 Carry the version in the three mappings and verify the tests from 2.1 and the tests of the `events` module pass
- [x] 2.3 Write failing test: saving an outdated copy of a calendar feed token is refused, and so is the second of two first tokens generated at once; add the version with its column in `V001` and verify the test and the tests of the `calendar` module pass
- [x] 2.4 Write failing tests: updating an aggregate without a version fails as a programming error and nothing is saved; inserting a new one works. Implement the check in one place around saving of all repositories (design D2) and verify the whole backend test suite passes
- [x] 2.5 Add an architecture test that the stored form of every aggregate has a version, with the synchronisation attempt as the only exemption; verify it fails when the version is removed from one of them
- [x] 2.6 Add the rule to the skill `backend-patterns` (aggregate checklist, domain layer); verify the text matches the code

## 3. Conflicts at the same moment are logged and counted

- [x] 3.1 Write failing tests: a refused save of an event and of a member raises `klabis.concurrency.conflicts` with the right `area` and the kind `same-moment` by one and writes a WARN record without personal data; a successful save and other errors do not; the error still reaches the caller unchanged
- [x] 3.2 Record conflicts in the same place as the check from 2.4 (design D5) and verify the tests from 3.1 pass
- [x] 3.3 Write failing test: after the start the counter exists with zero for every area with a version and both kinds where they apply; implement and verify it passes, also without the `metrics` profile

## 4. Outdated member form is refused

- [x] 4.1 Write failing tests: the member detail returns the version in `ETag`; updating with an older `If-Match` is refused with 412 `/errors/concurrent-update`, changes nothing and is counted as `member` / `outdated-form`; a request without `If-Match` is refused with 428; the current version is accepted, also as `W/"3"`; the detail is sent with `Cache-Control: no-store`
- [x] 4.2 Describe both headers and the responses 412 and 428 in `docs/openapi/spec/members.yaml`, as shared components usable by other modules, and compare the version in the transaction of the update; verify the tests from 4.1 pass and the update template is unchanged
- [x] 4.3 Write failing frontend tests and implement: a form sends `If-Match` with the `ETag` its data came with, also after the page data were refreshed in the background; it sends none when the data had no `ETag` or the form saves to another address; verify the tests pass
- [x] 4.4 Write failing frontend test and implement: after a 412 or 409 `/errors/concurrent-update` the message is shown and the typed values stay in the form, also when the current data no longer allow the edit; the data are loaded again when the form closes; verify the test passes
- [x] 4.5 Correct tests and E2E steps that update a member so that they send `If-Match` (shared helper in `frontend/e2e/support/fixtures.ts`); verify the `members` tests and the E2E feature `members` pass

## 5. Outdated registration form is refused

- [x] 5.1 Write failing tests of the registration fingerprint: it changes with each value of the edit form, also through a car offered, changed or cancelled on the "Doprava" tab; it does not change with seating, presence, an excuse or other registrations; it is the same after loading the event again; every field of the edit request is covered
- [x] 5.2 Implement the fingerprint (design D4) and verify the tests from 5.1 pass
- [x] 5.3 Write failing tests: the registration detail returns `ETag`, without it for a member who is not registered; an edit with an outdated `If-Match` is refused with 412, changes nothing and is counted as `registration` / `outdated-form`; it is accepted after other members registered and after seating in a car; an edit without `If-Match` is accepted
- [x] 5.4 Return and compare the headers in the transaction of the edit, describe them in `docs/openapi/spec/events.yaml`; verify the tests from 5.3 pass
- [x] 5.5 Write frontend tests: the registration dialog sends `If-Match` and can save after a refusal when it is opened again; it waits for current data when opened after a car was changed on the "Doprava" tab; "Správa přihlášek" and "Prezenčka" send none, and several changed rows are all saved; verify they pass

## 6. Outdated event form is refused

- [x] 6.1 Write failing tests of the event fingerprint: it changes with each value of the edit form and with values taken over from ORIS; it does not change with registrations, cars or publishing (tags are not part of the update command), nor with the order of coordinators and categories; it is the same after loading the event again
- [x] 6.2 Implement the fingerprint from the values of the update command and verify the tests from 6.1 pass
- [x] 6.3 Write failing tests: the event detail returns `ETag`; an edit with an outdated `If-Match` is refused with 412, changes nothing and is counted as `event` / `outdated-form`; it is accepted after members registered; without `If-Match` it is refused with 428
- [x] 6.4 Return and compare the headers in the transaction of the update, describe them in `docs/openapi/spec/events.yaml`; verify the tests from 6.3 pass
- [x] 6.5 Write a frontend test that the event edit form sends `If-Match`, also when opened from the events list; verify it passes
- [x] 6.6 Correct tests and E2E support code that edit an event so that they send `If-Match` (the same shared helper); verify the `events` tests pass
- [x] 6.7 Add one E2E scenario: a registration edited in two browser sessions; the later save is refused, and after opening the form again it succeeds; verify it passes

## 7. Grafana dashboard

- [x] 7.1 Create `tools/grafana/dashboards/klabis.json` with the section "Conflicts", its three panels and the instance variable (design D6); verify by importing it to a Grafana with Prometheus, causing at least one conflict of both kinds and seeing the right numbers by area, zeros for areas without a conflict, and the responses 409, 412 and 428 in the third panel including the first one after a start
- [x] 7.2 Describe the metric, its tags, how to read the numbers (design D5, D8) and the import of the dashboard in `backend/docs`, linked from `backend/CLAUDE.md`; verify the text matches the code

## 8. Documentation and final checks

- [x] 8.1 Record decision D1 as a new ADR in `docs/design-decisions.md` with the variants, the reasons and the conditions for reconsidering it; verify the number follows the last ADR
- [x] 8.2 Record decisions D2, D3, D4 and D8 as a second ADR: optimistic locking is enforced for all aggregates, outdated edit forms are refused by `ETag` and `If-Match`, conflicts end with an error and are measured first, why events and registrations use a fingerprint of the edited values instead of the version, with the examples of "Správa přihlášek" and "Prezenčka", and how the numbers decide the next step; verify it refers to the metric and the dashboard
- [ ] 8.3 Run all backend and frontend tests and the E2E tests against an instance with example data; verify all pass
- [ ] 8.4 Add the label `BackendCompleted` to issue #545 before opening the implementation PR and verify the issue shows it

## Workflow follow-up

- Close issue #545 with the implementation PR.
- Check after the deployment that the `ETag` passes through the reverse proxy.
- Import the dashboard to the production Grafana and check the retention of Prometheus.
- Create an issue for the evaluation after the first season (design D8).
