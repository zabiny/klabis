# Tasks

## 1. Changes of one event at the same moment are not lost

The version check and the example data belong to one commit: without the example data the application would not start.

- [ ] 1.1 Write failing test: saving an outdated copy of an event is refused with a version conflict. It replaces `EventJdbcRepositoryTest#shouldEnforceUniqueConstraintOnEventIdAndMemberId`; verify it fails because the save succeeds (precedent: `OptimisticLocking` in `UserJdbcRepositoryTest`)
- [ ] 1.2 Write failing integration test: of two registrations for one event processed at the same moment one is stored and the other refused, and the refused one succeeds when repeated (precedent for a forced collision: `TrainingGroupPlacementConcurrencyIntegrationTest`); verify that before the change both succeed and one is lost
- [ ] 1.3 Carry the version in `EventMemento` and verify the tests from 1.1 and 1.2 pass
- [ ] 1.4 Correct the example data to continue with the saved copy of the event (design D7); verify by starting the application with the `example-data` profile on an empty database and seeing both the member and the admin registered for the first event
- [ ] 1.5 Correct tests that save an outdated copy of an event, without bypassing the check; verify the tests of the `events` module pass
- [ ] 1.6 Document the response 409 of the five carpool operations in `docs/openapi/spec/events.yaml` and regenerate what depends on it; verify the specification validation and both builds pass
- [ ] 1.7 Write failing test: the sanction for a missed fee selection is applied although the event is changed at the same moment; repeat it in `MembershipFeeEventListener` by the existing rule for listeners (design D3) and verify the test passes

## 2. Event types, disciplines and category presets

- [ ] 2.1 Write failing tests: saving an outdated copy of an event type, a discipline and a category preset is refused with a version conflict
- [ ] 2.2 Carry the version in the three mappings and verify the tests from 2.1 and the tests of the `events` module pass

## 3. Conflicts at the same moment are logged and counted

- [ ] 3.1 Write failing tests: a refused save of an event and of a member raises `klabis.concurrency.conflicts` with the right `area` and the kind `same-moment` by one and writes a WARN record without personal data; a successful save and other errors do not; the error still reaches the caller unchanged
- [ ] 3.2 Record conflicts in one place around saving of all repositories (design D5) and verify the tests from 3.1 pass
- [ ] 3.3 Write failing test: after the start the counter exists with zero for every area with a version and both kinds where they apply; implement and verify it passes, also without the `metrics` profile

## 4. Outdated member form is refused

- [ ] 4.1 Write failing tests: updating a member with an older version is refused with 409 `/errors/concurrent-update`, changes nothing and is counted as `member` / `outdated-form`; a request without the version is refused with 400; the current version is accepted
- [ ] 4.2 Add `version` to the member detail and to the update request with the template type `hidden` in `docs/openapi/spec/members.yaml` and compare it in the transaction of the update; verify the tests from 4.1 pass and the template has the property for an administrator and for a member editing their own profile
- [ ] 4.3 Write failing frontend tests and implement: a `hidden` field is not rendered in a generated or custom layout and its initial value is sent, also after the page data were refreshed in the background; verify the tests pass
- [ ] 4.4 Write failing frontend test and implement: after a 409 `/errors/concurrent-update` the data are loaded again, the message is shown and the typed values stay in the form; verify the test passes
- [ ] 4.5 Correct tests and E2E steps that update a member so that they send the version (`frontend/e2e/steps/members.steps.ts`); verify the `members` tests and the E2E feature `members` pass

## 5. Outdated event and registration forms are counted

- [ ] 5.1 Write failing tests: an event edit and a registration edit with an older version are saved and counted as `event` and `registration` with the kind `outdated-form`; with the current version or without a version nothing is counted
- [ ] 5.2 Add `version` to the event detail and edit request and `eventVersion` to the registration detail and edit request in `docs/openapi/spec/events.yaml` (design, REST API), compare and record them; verify the tests from 5.1 pass
- [ ] 5.3 Write frontend tests: the event form and the registration dialog send the version they were opened with; "Správa přihlášek" and "Prezenčka" send none, and several changed rows are all saved; verify they pass

## 6. Grafana dashboard

- [ ] 6.1 Create `tools/grafana/dashboards/klabis.json` with both panels and the instance variable (design D6); verify by importing it to a Grafana with Prometheus, causing at least one conflict of both kinds and seeing the right numbers by area, and zeros for areas without a conflict
- [ ] 6.2 Describe the metric, its tags, how to read the numbers (design D4) and the import of the dashboard in `backend/docs`, linked from `backend/CLAUDE.md`; verify the text matches the code

## 7. Documentation and final checks

- [ ] 7.1 Record decision D1 as a new ADR in `docs/design-decisions.md` with the variants, the reasons and the conditions for reconsidering it; verify the number follows the last ADR
- [ ] 7.2 Record decisions D3, D4 and D8 as a second ADR: conflicts end with an error and are measured first, why event and registration forms are only recorded with the examples of "Správa přihlášek" and "Prezenčka", and how the numbers decide the next step; verify it refers to the metric and the dashboard
- [ ] 7.3 Run all backend and frontend tests and the E2E tests against an instance with example data; verify all pass
- [ ] 7.4 Add the label `BackendCompleted` to issue #545 before opening the implementation PR and verify the issue shows it

## Workflow follow-up

- Close issue #545 with the implementation PR.
- Import the dashboard to the production Grafana and check the retention of Prometheus.
- Create an issue for the evaluation after the first season (design D8).
