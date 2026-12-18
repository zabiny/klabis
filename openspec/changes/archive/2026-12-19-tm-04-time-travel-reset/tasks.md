# Tasks

Prerequisite: `tm-03-time-travel-clock` (archived). Read `design.md` (D1–D5, API) and `specs/time-travel/spec.md`. Follow ADR-016 (application time) and ADR-017 (infrastructure holds adapters only). Domain variant a) of D4 (decided).

## 1. Database snapshot (backend, no API change yet)

- [x] 1.1 Spike against the real schema first — write failing integration tests for `H2DatabaseSnapshot` on an H2 in-memory database migrated by Flyway (V001–V003) with example data and the same URL flags as `application-h2.yml` (`MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH`): after `createSnapshot()`, changes in several schemas (insert, update, delete) and `restoreSnapshot()` the row content of every table equals the state at `createSnapshot()`, incl. `flyway_schema_history`; an insert into a table with identity/sequence succeeds after the restore; a pooled connection opened before the restore still works after it; an OAuth2 authorization saved after `createSnapshot()` is still present after the restore; both files are deleted; `restoreSnapshot()` without a snapshot returns `false`; a failed `createSnapshot()` leaves no file; a failed restore keeps both files and a repeated restore succeeds; then implement it (D1, D2); verify the tests pass. If SCRIPT/RUNSCRIPT cannot restore the real schema, stop and revisit the design before continuing
- [x] 1.2 Register `H2DatabaseSnapshot` only with profile `time-travel`; add the startup guards of D6 — fail with a clear message when `time-travel` is active together with profile `oris`, or the driver is not `org.h2.Driver`; verify with context tests that without the profile no snapshot bean exists, `time-travel` + `oris` fails to start and a non-H2 driver fails to start
- [x] 1.3 Write failing tests for `TimeOffset.isActive()` (false for zero days, true otherwise), then implement it; verify the tests pass
- [x] 1.4 Write failing tests for `TimeTravelService`: the first `advanceOneDay()` (offset 0) calls `createSnapshot()` before storing the offset; later advances do not; when `createSnapshot()` fails, the error is propagated and neither the stored offset nor `ApplicationClock` changes; then implement it; verify the tests pass

## 2. Reset end-to-end (backend API + frontend button)

- [x] 2.1 Specify `POST /api/time-travel/reset` (`resetTime`, `x-klabis-authority: SYSTEM_ADMINISTRATOR`), `TimeTravelResponse.active` and the `resetTime` template in `docs/openapi/spec/timetravel.yaml` (drop "There is no way back"); regenerate the bundle and frontend types; verify spec validation and both builds pass
- [x] 2.2 Write failing tests for `TimeTravelService.reset()`: with a snapshot → `restoreSnapshot()`, offset 0 installed in `ApplicationClock`, every cache cleared, no `ApplicationTimeAdvanced` published; `restoreSnapshot()` returning `false` → ERROR logged, offset 0 stored; a failing `restoreSnapshot()` → error propagated, offset and `ApplicationClock` unchanged; reset with offset 0 throws `TimeTravelNotActiveException` (a `ConflictException`); then implement it; verify the tests pass
- [x] 2.3 Write failing `@WebMvcTest` tests: `active` reported to every user, `resetTime` offered only to the system administrator and only while active, reset by a non-administrator refused, reset while not active answers 409, reset returns offset `P0D` and `active: false`; then implement the controller/postprocessor changes; verify they pass
- [x] 2.4 Write a `@SpringBootTest` with profiles `test,time-travel` (reset `ApplicationClock` after the test): create data, advance 3 days (event finishes), create/edit/delete data, obtain an OAuth2 authorization while travelling, block a member's event registrations while travelling (cached), reset → data equal to the state before the first advance, the member's registrations no longer blocked, the authorization still found, offset 0; verify it passes
- [x] 2.5 Frontend: write failing tests for `TimeTravelIndicator` — "Reset" button shown before the time when the `resetTime` template is present, click opens a confirmation modal, cancel does nothing, confirm posts the `resetTime` template via `useAuthorizedMutation`; then implement it (labels in `labels.ts`); verify `npm run test`, `npm run lint` and `npm run build` pass

## 3. Clock visibility and highlight (frontend)

- [x] 3.1 Write failing tests for `TimeTravelIndicator`: hidden for a user without `advanceTime` when `active` is false, shown when `active` is true; time highlighted (amber, bold) when `active`, default top-bar text colour otherwise; then implement it; verify `npm run test`, `npm run lint` and `npm run build` pass
- [x] 3.2 Update `backend/CLAUDE.md` (time-travel profile: reset via H2 script snapshot, H2 only, cannot be combined with `oris`) and add an ADR to `docs/design-decisions.md` for the script-file snapshot and carrying sign-ins over the reset (D1, D2); verify the documents reference the change

## 4. Integration check

- [x] 4.1 Browser QA on `http://localhost:3000` with `runLocalEnvironment.sh`, the backend running with `SPRING_PROFILES_ACTIVE='h2,ssl,debug,metrics,local-dev,example-data,time-travel'` (add `time-travel` to the profile list in `runLocalEnvironment.sh` locally, do not commit; check the clock is shown for `ZBM9000`): as `ZBM9500` no clock on real time; as `ZBM9000` advance 2 days, register a member, reset with confirmation → member gone, real date shown, still signed in; as `ZBM9500` clock visible and highlighted while travelling; record the result in this file
  - QA 2026-12-19 (Playwright MCP, localhost:3000): ZBM9500 on real time sees no clock; ZBM9000 sees clock with +1 den, advanced 2 days (19. 12. -> 21. 12.), registered a member (23 -> 24), Reset with confirmation dialog -> 23 members, real date 19. 12. 2026, still signed in; ZBM9500 while travelling sees the clock (20. 12. 2026) highlighted in amber. Only console noise: Faro 502 on /faro/collect (no collector locally), unrelated.
- [x] 4.2 Run the full backend and frontend test suites and E2E tests; verify all pass
  - Frontend unit 3216 and backend 5904 passed; E2E 136 passed, 1 failed first run (notification-feed 'User loads older notifications': 30 s timeout while creating 41 notifications via API, unrelated to time travel); passes alone on rerun (22 s).

## Workflow follow-up

- Archive the change after review; sync the `time-travel` spec delta.
