# Tasks

## 1. Bug: service columns on events without the service (frontend)

- [x] 1.1 Add `sharedAccommodationEnabled` and `siRentalAllowed` to the registration management resource in `docs/openapi/spec/events.yaml` and fill them in the controller; regenerate bundle and frontend types. Verify: generation succeeds; a backend test asserts both fields.
- [x] 1.2 Write failing frontend tests (`RegistrationManagementPage.test.tsx`): no transport column with "Bez dopravy", no accommodation column without the offer, no SI rental column when rental is not allowed (templates still contain the fields); the transport field is the tick box and offering a car is not possible. Verify: tests fail.
- [ ] 1.3 Decide the columns from the event settings plus the template field. Verify: tests from 1.2 pass; on http://localhost:3000 an event without services shows none of the columns.

## 2. Groups filter (vertical slice API → UI)

- [ ] 2.1 Replace row `trainingGroup` (field, HAL link, schema) by `groupFilterIds` and add `groupFilters` in `docs/openapi/spec/events.yaml`; first grep that nothing else uses `trainingGroup` of the row. Regenerate bundle and frontend types. Verify: generation succeeds.
- [ ] 2.2 Write failing backend tests: trainer gets only trained groups that have managed members; guardian gets "Děti"; free group leader gets delegating groups only; roles combine; registrations manager and coordinator without personal groups get an empty list; rows carry the right ids. Verify: tests fail.
- [ ] 2.3 Add the small primary port (named interface) in `groups.freegroup` for the free groups a member leads that delegate the authority; implement `groupFilters`/`groupFilterIds` in `RegistrationManagementQuery`. Verify: tests from 2.2 pass; module architecture tests pass.
- [ ] 2.4 Write failing frontend tests: filter labelled "Skupiny", options from `groupFilters`, hidden when empty, filters rows by `groupFilterIds`. Verify: tests fail.
- [ ] 2.5 Implement in `RegistrationManagementPage.tsx` with labels. Verify: tests from 2.4 pass.

## 3. "Pouze přihlášení" filter

- [ ] 3.1 Write failing frontend tests: tick box unticked by default; when ticked only registered rows (excused included) are listed; combines with search and "Skupiny"; a row marked "Odhlásit" stays until saved. Verify: tests fail.
- [ ] 3.2 Implement the tick box. Verify: tests from 3.1 pass.

## 4. Verification

- [ ] 4.1 Update the unit test that uses the old training group filter (`RegistrationManagementPage.test.tsx`); optionally add an E2E scenario for "Skupiny" (no E2E step uses the old filter on this page). Run the E2E suite. Verify: `npm run test:e2e` green.
- [ ] 4.2 Add example data: a free group delegating "Správa přihlášek člena" led by a demo member. Verify: the filter shows it for that member.
- [ ] 4.3 Manually check "Správa přihlášek" on http://localhost:3000 as `ZBM9000` (trains all 7 groups), the demo free group leader and the legal guardian `EXT0001`. Verify: items and filters match the specs.
- [ ] 4.4 Run `openspec validate review-dp02-registration-management --strict`. Verify: valid.
