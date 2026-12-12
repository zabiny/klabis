# Tasks

Prerequisites (implemented and archived): `tm-01-refactor-clock-injection`, `tm-02-system-administrator-authority`, `move-business-logic-out-of-infrastructure`. Follow ADR-016 (application time) and ADR-017 (infrastructure holds adapters only).

## 1. Time offset and the shifted application clock

- [x] 1.1 Write failing tests for `ApplicationClock.useDayOffset(days)` (moves the real time forward by whole calendar days in the system zone, keeps the time of day across a daylight-saving change, `0` gives the plain system clock, `reset()` removes the offset), then implement it; update ADR-016 point 1 and the `backend-patterns` reference that lists the `ApplicationClock` API; verify the tests pass and `ApplicationClockArchitectureTest` stays green
- [x] 1.2 Write failing tests for `SettingKey.integer(name, encrypted)` (stores the value as decimal text through `SystemSettings` and reads it back as `Integer`), then implement it; verify the tests pass
- [x] 1.3 Write failing unit tests for `TimeOffset` in `common.timetravel.domain` (starts at zero days, `advancedByOneDay()` adds one day, a negative value cannot be created), then implement it; verify the tests pass
- [x] 1.4 Write failing tests for `TimeTravelService` in `common.timetravel.application` (installs the stored offset with `ApplicationClock.useDayOffset` at startup, advance stores the new offset through `SystemSettings` under `TIME_OFFSET` (`SettingKey.integer`), installs it before publishing `ApplicationTimeAdvanced` with the new date, advances are serialized, a newly started service continues from the stored offset), then implement it under the `time-travel` profile; verify the tests pass
- [x] 1.5 Verify with a context test that without the profile no time-travel bean exists and the application clock is the system clock

## 2. Time-travel resource

- [x] 2.1 Specify `GET /api/time-travel` (`applicationTime`, `offset`, `self`, `advanceTime` affordance for `SYSTEM_ADMINISTRATOR`) and `POST /api/time-travel` (`x-klabis-authority: SYSTEM_ADMINISTRATOR`, returns the new state) in the OpenAPI spec, plus the `timeTravel` root link; regenerate the bundle and the frontend types; verify spec validation and build pass
- [x] 2.2 Write failing `@WebMvcTest` tests: any authenticated user reads the state, only the system administrator gets `advanceTime`, `POST` by a non-administrator is refused, `POST` returns the next day and offset; then implement the controller in `common.timetravel.infrastructure.restapi` (`@PrimaryAdapter`, values only from the `TimeTravel` port, no `Clock`); verify they pass
- [x] 2.3 Write failing tests for the root link (`timeTravel` present for every authenticated user with the profile, absent without it), then implement the profile-scoped root postprocessor in `common.timetravel.infrastructure.restapi`; verify they pass

## 3. Date-driven jobs after a shift

Each listener is a synchronous `@EventListener` on `ApplicationTimeAdvanced`, a `@PrimaryAdapter` in `<module>.infrastructure.listeners`, active only with the `time-travel` profile, and calls one date-less port method (D3). Module tests pin `ApplicationClock` to the new day before publishing the event.

- [x] 3.1 Events: listener calls `EventManagementPort.finishExpiredActiveEvents()`; verify with a module test that publishing the event finishes an active event dated before the new day before `publishEvent` returns
- [x] 3.2 Membership fees: listener calls `FeeYearLifecyclePort.processCampaignEnd()`; verify with a module test that the fee selection closes when the new day is after its deadline
- [x] 3.3 Members: listener calls `MemberAgeOutPort.processMembersComingOfAge()`; verify with a module test that a member turning 18 on the new day is treated as an adult

## 4. Application time in the top bar

- [x] 4.1 Write failing tests for `useNow()` (browser time and no fetch without the `timeTravel` link, application time derived from the resource and the receive moment with the link), then implement it; verify the tests pass
- [x] 4.2 Write failing tests for the top bar: application date and time shown only with the `timeTravel` link, "+1 den" only with the `advanceTime` affordance, a click updates the shown date and invalidates queries; then implement it in `Layout`; verify the tests pass

## 5. Frontend "today" follows the application time

- [ ] 5.1 Switch `CalendarPage`, `useEventsFilterState`, `eventsFilterUtils`, `AttendanceOverviewPage`, `registrationAge` and `dateUtils` from `new Date()` to `useNow()`; add tests for the calendar default month and the default filter year with a mocked application time; verify frontend lint, tests and build pass

## 6. Configuration and integration

- [ ] 6.1 Document the `time-travel` profile (purpose, never in production, how to enable it locally, synchronous listeners as the deliberate exception to ADR-017 point 1) in `backend/CLAUDE.md` and keep it out of `runLocalEnvironment.sh` and the E2E setup; verify the documented way to enable it starts the application with the time-travel link
- [ ] 6.2 QA in the browser (localhost:3000, backend with `time-travel`): ZBM9000 clicks "+1 den" and the top bar moves one day, an event dated yesterday becomes finished, a registration deadline passes, ZBM9500 sees the time but no button; without the profile no time is shown. Check that the shift survives a restart only with the `postgresql` profile, because with `h2` (in-memory) the whole database starts empty
- [ ] 6.3 Run the full backend test suite and verify it passes

## Workflow follow-up

- Review the change (code-review agent), run simplify over its commits, archive it and open the PR.
