# Design

## Context

- tm-03 added `common.timetravel` (profile `time-travel`): `TimeTravelService` keeps the day offset in memory and in `SystemSettings` (`clock.offset-days`), installs it via `ApplicationClock.useDayOffset`, publishes `ApplicationTimeAdvanced`. `TimeTravelController` exposes `GET/POST /api/time-travel` with the `advanceTime` affordance (`docs/openapi/spec/timetravel.yaml`).
- The only database in use — locally and in test environments — is **H2 in-memory** (`jdbc:h2:mem:klabis`, profile `h2`). PostgreSQL support exists in the build but is not deployed anywhere.
- One Boot-configured DataSource serves all modules, Flyway, Spring Modulith's event publication registry and the authorization server. OAuth2 tables (`oauth2_registered_client`, `oauth2_authorization`, `oauth2_authorization_consent`) have no foreign keys.
- In-memory caches live in one `CaffeineCacheManager` (default expiry 1 h): rate limiters, `memberRegistrationBlocks` (`MemberRegistrationSanctionService`) and `orisEventEntries` (5 min). They hold values derived from data, so they go stale when the data are restored (D3).
- Frontend: `TimeTravelIndicator` (top bar) renders the ticking time always in amber and the `advanceTime` template as a button; `ApplicationTimeProvider` derives the time offset from the resource.

## Goals / Non-Goals

**Goals:**
- Return to real time with data exactly as just before the first "+1 den" (specs: *System Administrator Returns To Real Time*).
- Keep sign-ins valid across the reset.
- No change at all without the `time-travel` profile; Boot's DataSource wiring stays untouched even with it.

**Non-Goals:**
- PostgreSQL support — solved when PostgreSQL is introduced.
- Surviving an application restart with an active travel (H2 in-memory loses all data on restart anyway; spec requirement "Moved Time Survives A Restart" is removed).
- Several snapshots, returning to an intermediate day.

## Decisions

### D1 — Snapshot as an H2 script file, restore into the same database

When time travel starts (offset 0 → 1), the database is dumped to a file. The reset empties the same database and replays the file.

```mermaid
sequenceDiagram
    participant Admin
    participant TT as TimeTravelService
    participant Snap as H2DatabaseSnapshot
    participant DB as H2 database
    participant File as snapshot file
    Admin->>TT: +1 den (offset 0)
    TT->>Snap: createSnapshot()
    Snap->>DB: SCRIPT TO file (isolation SNAPSHOT)
    DB->>File: schema + data
    TT->>DB: store offset 1, run date-driven jobs
    Admin->>TT: +1 den (offset > 0)
    TT->>DB: store offset, run jobs (no new snapshot)
    Admin->>TT: reset
    TT->>Snap: restoreSnapshot()
    Snap->>DB: SCRIPT DROP TO sign-in file (OAuth2 tables only)
    Snap->>DB: DROP ALL OBJECTS
    Snap->>DB: RUNSCRIPT FROM snapshot file
    Snap->>DB: RUNSCRIPT FROM sign-in file
    Snap->>File: delete both files
    TT->>TT: ApplicationClock offset 0, clear caches
```

**`createSnapshot()`**
- On one connection, in transaction isolation `SNAPSHOT` (one consistent view of all tables, so concurrent writes cannot produce a dump violating foreign keys): `SCRIPT TO '<java.io.tmpdir>/klabis-time-travel-<uuid>.sql'` — schema and data of all schemas (`members`, `events`, …, `flyway_schema_history`, `event_publication`).
- The adapter keeps the file path in memory; at most one snapshot exists.
- Failure (disk full, …): delete the partial file, log ERROR, rethrow. `TimeTravelService` has not touched the offset or `ApplicationClock` yet, so "+1 den" ends with an error and time travel does not start (spec: *Time travel does not start when the data cannot be restored*).

**`restoreSnapshot()`**
1. If no sign-in file exists yet: `SCRIPT DROP TO '<tmp>/klabis-time-travel-signin-<uuid>.sql' TABLE oauth2_authorization, oauth2_authorization_consent` — current sign-ins with `DROP TABLE` statements (D2).
2. `DROP ALL OBJECTS`.
3. `RUNSCRIPT FROM` the snapshot file.
4. `RUNSCRIPT FROM` the sign-in file — replaces the OAuth2 tables of the snapshot with the current ones.
5. Delete both files; return `true`.

Without a snapshot it returns `false` (D3). On failure both files are kept and the error is rethrown: the offset stays, the administrator sees an error and can click "Reset" again — the restore is repeatable because it always starts from `DROP ALL OBJECTS` and reuses an existing sign-in file.

**Why over alternatives:**
- *Switchable DataSource* (travel on a cloned in-memory database, reset = switch back): instant and atomic reset, but it replaces Boot's DataSource wiring, needs a second pool, a routing DataSource and a way for the authorization server to bypass routing. Too much machinery for an H2-only test feature.
- *Copy tables into snapshot schemas and copy them back* (`CREATE TABLE AS SELECT` / `TRUNCATE` + `INSERT`): must order tables by FKs or disable FK checks and reset sequences by hand; the H2 script already handles all of it.
- *PostgreSQL `CREATE DATABASE … TEMPLATE` / `pg_dump`*: PostgreSQL is not in use.

### D2 — Sign-ins survive the reset

The snapshot contains the OAuth2 tables as they were when travelling started. Restoring them would drop every authorization issued while travelling — including the administrator's who clicked "Reset", whose logout would then fail (OIDC logout with `id_token_hint` needs the stored authorization, otherwise the authorization server answers 400). `restoreSnapshot()` therefore carries `oauth2_authorization` and `oauth2_authorization_consent` over the restore (D1 step 1 and 4). `oauth2_registered_client` comes from the snapshot — clients are not changed while travelling. The authorization server configuration is not touched.

Login reads users from the same database, so users created while travelling can sign in while travelling (see Risks — "ghost user").

### D3 — Reset use case

`TimeTravel.reset()` (synchronized like `advanceOneDay`):
1. `!offset.isActive()` → throw `TimeTravelNotActiveException` (extends `ConflictException`; the existing `MvcExceptionHandler` maps it to 409). The `resetTime` affordance is not offered in that state.
2. `restoreSnapshot()`. The restored data hold `clock.offset-days` as before travelling (absent or 0), because the snapshot was taken before the first offset was stored. If it returns `false` (no snapshot — cannot happen with H2, where a restart loses both): log **ERROR** "time travel reset without a database snapshot — data kept" and store offset 0 in the current database.
3. `ApplicationClock.useDayOffset(0)`, in-memory offset = 0.
4. Clear every cache of the `CacheManager` (`getCacheNames().forEach(name -> getCache(name).clear())`) — cached values were derived from the travelled data. Rate limiters are cleared too; acceptable in a test environment.
5. No `ApplicationTimeAdvanced` is published — date-driven jobs have nothing to do on the restored data.

`advanceOneDay()` calls `createSnapshot()` first when the current offset is 0, then continues as today (stores the offset, installs it, publishes the event). No cache clearing is needed at the start — data do not change by taking a snapshot.

### D4 — Domain changes

**Decided: a) minimal** — `TimeOffset` gains `isActive()` (days > 0); reset uses `TimeOffset.none()`. The whole start/advance/reset flow lives in `TimeTravelService`; the snapshot itself is infrastructure behind `DatabaseSnapshot`.

Rejected: b) a `TimeTravelSession` owning the lifecycle — the lifecycle has two states and the snapshot handle is infrastructure (a file), not a domain concept; the extra type would protect no rule.

```mermaid
classDiagram
    namespace common_timetravel_domain {
        class TimeOffset {
            <<ValueObject>>
            int days
            none() TimeOffset
            advancedByOneDay() TimeOffset
            isActive() boolean
        }
    }
    namespace common_timetravel_application {
        class TimeTravel {
            <<PrimaryPort>>
            currentState() TimeTravelState
            advanceOneDay() TimeTravelState
            reset() TimeTravelState
        }
        class TimeTravelService
        class DatabaseSnapshot {
            <<SecondaryPort>>
            createSnapshot()
            restoreSnapshot() boolean
        }
        class TimeTravelNotActiveException
    }
    namespace common_timetravel_infrastructure_jdbc {
        class H2DatabaseSnapshot {
            <<SecondaryAdapter>>
            snapshotFile Path
        }
    }
    class ApplicationClock
    class CacheManager
    TimeTravel <|.. TimeTravelService
    TimeTravelService --> TimeOffset
    TimeTravelService --> DatabaseSnapshot
    TimeTravelService --> ApplicationClock
    TimeTravelService --> CacheManager : clear on reset
    TimeTravelService ..> TimeTravelNotActiveException : throws
    DatabaseSnapshot <|.. H2DatabaseSnapshot
```

| Element | Change | Package / stereotype | Description |
|---|---|---|---|
| `TimeTravel.reset()` | added | `common.timetravel.application`, `@PrimaryPort` | Return to real time and to the data from the start of travelling |
| `TimeOffset.isActive()` | added | `common.timetravel.domain`, `@ValueObject` | Whether the application runs ahead of real time |
| `TimeTravelNotActiveException` | added | `common.timetravel.application` | `ConflictException` thrown by reset when time travel is not active (409) |
| `DatabaseSnapshot` | added | `common.timetravel.application`, `@SecondaryPort` | `createSnapshot()` keeps the current data; `restoreSnapshot()` returns to them keeping current sign-ins (returns `false` when no snapshot existed) |
| `H2DatabaseSnapshot` | added | `common.timetravel.infrastructure.jdbc`, `@SecondaryAdapter`, profile `time-travel` | H2 script-file implementation (D1, D2) over the Boot DataSource; startup guards in D6 |

### D5 — Frontend

- `TimeTravelIndicator`:
  - not rendered for a user without the `advanceTime` template when `active` is false (spec: member sees time only while travelling);
  - time text: `active` → highlighted (amber, bold — today's styling plus `font-semibold`); otherwise the same text colour as other top-bar items;
  - `resetTime` template → button before the time; click opens a `Modal` confirmation (Czech text from `labels.ts`), confirm → POST via `useAuthorizedMutation`, which already invalidates all authorized queries (all data changed).
- No new hook; `ApplicationTimeProvider` unchanged.

### D6 — Startup guards

With profile `time-travel` the application refuses to start (clear message naming the conflict) when:
- the profile `oris` is active too — data written to ORIS while travelling cannot be undone by a reset and would be duplicated when a scenario is repeated, so time travel and ORIS synchronization never run together;
- the datasource driver is not `org.h2.Driver` (D1).

Both checks run in `common.timetravel` at context startup, only with the profile `time-travel`; without it nothing changes.

## API

`docs/openapi/spec/timetravel.yaml`:

| Change | Detail |
|---|---|
| `TimeTravelResponse.active` | **added**, `boolean`, required — `true` while the application time runs ahead of real time |
| `POST /api/time-travel/reset` | **added**, `operationId: resetTime`, `x-klabis-authority: SYSTEM_ADMINISTRATOR`, no body; 200 → `TimeTravelResponse` (offset `P0D`, `active: false`); 409 when time travel is not active; only with profile `time-travel` |
| HAL-FORMS on `self` of `GET /api/time-travel` | `advanceTime` (unchanged), **`resetTime`** — present only for SYSTEM:ADMINISTRATOR and only while `active` |
| `POST /api/time-travel` description | drop "There is no way back" |

Response example (travelling, administrator):

```json
{
  "applicationTime": "2026-12-15T10:30:00Z",
  "offset": "P3D",
  "active": true,
  "_links": { "self": { "href": "/api/time-travel" } },
  "_templates": {
    "advanceTime": { "method": "POST", "target": "/api/time-travel", "title": "+1 den" },
    "resetTime":   { "method": "POST", "target": "/api/time-travel/reset", "title": "Reset" }
  }
}
```

## Risks / Trade-offs

- [The reset is not atomic: while `DROP ALL OBJECTS` + `RUNSCRIPT` run, the database is empty and concurrent requests fail] → test environment, single administrator action, takes a moment for club-sized data; accepted.
- [A failed `RUNSCRIPT` leaves the database empty or partial] → both files are kept and the offset is unchanged; "Reset" can be repeated (D1).
- [Pooled connections may hold prepared statements for dropped tables] → H2 re-parses statements after schema changes; verified by the spike (task 1.1).
- [Ghost user: a user created while travelling stays signed in after the reset — JWTs are validated without the database, `AccountStatusValidationFilter` lets an unknown user through and the authorization server session (8 h) keeps issuing tokens via silent renew; their requests for data fail on missing records] → accepted in a test environment; making the filter reject unknown users would change behaviour outside time travel.
- [Snapshot file left in the temp directory after a crash or restart while travelling] → file name carries a UUID, contains test data only; accepted.
- [Asynchronous listeners (`@ApplicationModuleListener`, `@Async`, `@TransactionalEventListener`): an event published just before the reset may be handled after the restore, against data missing the records it refers to; the listener fails and its `event_publication` row stays incomplete (republished on restart)] → accepted; the window is tiny for a manual reset in a test environment.
- [External side effects while travelling — e-mails, web push — are not undone by the reset] → accepted in a test environment. ORIS is excluded by the startup guard (D6).
- [Quartz JDBC job store (change `introduce-quartz-scheduler`) is in the dump too, so scheduled jobs created while travelling vanish on reset] → desired behaviour.

## Migration Plan

No data migration. Deploy as usual; only environments with profile `time-travel` are affected. Rollback: revert — an active travel is lost on restart anyway (in-memory DB).

## Glossary

| Term | Meaning |
|---|---|
| Time travel | The state in which the application time runs ahead of real time (offset > 0). |
| Snapshot | Dump of the whole database taken when time travel starts; exists only while travelling. |
| Reset | Return to real time and to the data of the snapshot. |
| Sign-ins | OAuth2 authorizations and consents; carried over the reset so users stay signed in. |
