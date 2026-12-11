# Design

## Context

See proposal.md for motivation and `specs/time-travel/spec.md` for the requirements.

Starting point after the prerequisites:

- `tm-01-refactor-clock-injection` (option a): every business rule and business timestamp reads "now" from the process-wide `ApplicationClock`. The `Clock` bean delegates to it. `ApplicationClock.useSource(Clock)` replaces the source. Category C (tokens, OAuth2, metrics, GDPR access audit) stays on real time.
- `tm-02-system-administrator-authority` (option b): the internal authority `SYSTEM:ADMINISTRATOR` and the generic `SystemSettings` port with typed `SettingKey`s over `common.system_setting`.
- `GET /api` (`RootController`, `common.ui`) returns an empty `RootModel`. Every link comes from per-module postprocessors on `EntityModel<RootModel>`. The frontend caches the root with `useRootResource` (`staleTime` 5 min).
- Date-driven jobs already take the date as an argument: `EventCompletionScheduler.completeExpiredEvents(LocalDate)`, `FeeYearLifecyclePort.processCampaignEnd(LocalDate)`, `MemberAgeOutPort.processMembersComingOfAge(LocalDate)`. Age-out matches members born exactly 18 years before the given date, so every application date must be processed once and none skipped.
- Profiles are already used as on/off switches (`email` / `!email`, `oris`, `metrics`).

## Goals / Non-Goals

**Goals:**

- Application time = real time + whole days of offset, only with the profile `time-travel`.
- Forward-only, +1 day per action, offset kept across restarts.
- Date-driven jobs run for the new day right after a shift.
- Frontend "now" agrees with the backend's application time.
- The root resource stays free of feature-specific state: it only links to time travel.

**Non-Goals:**

- No arbitrary jumps, no backwards moves, no reset (a reset is a fresh in-memory database, i.e. a restart).
- No shifting of cron triggers: `@Scheduled` jobs keep firing on real time and simply see the application date.
- No catch-up of sync, retention or cleanup jobs after a shift.
- Category C stays on real time: sessions, tokens and e-mailed links are unaffected.

## Decisions

### D1: The profile installs the shifted source of the application clock

Without the profile nothing changes: `ApplicationClock` keeps its default source (the system clock) and none of the time-travel beans exist (no service, no controller, no root link, no listeners).

With the profile `time-travel`, the time-travel service loads the stored `TimeOffset` from `SystemSettings` during startup, before the application accepts requests, and installs a shifted source with `ApplicationClock.useSource(...)`. The shifted source returns the real instant moved forward by the offset's number of calendar days in the system zone, so the time of day is preserved across daylight-saving changes (spec: "keeps the time of day"). Because the `Clock` bean delegates to `ApplicationClock`, beans and domain objects see the same shifted time.

Alternative considered: a configuration flag (`klabis.time-travel.enabled`). Rejected because the user asked for a profile and profiles are the existing on/off mechanism.

### D2: Domain model for the time offset (DOMAIN DECISION – decided: option b)

**Option a) The clock owns everything (rejected)**

A `TimeTravelClock` holds the day offset and offers a single mutation, `advanceOneDay()`, which stores the offset and publishes the event. Rejected in favour of an explicit model consistent with the generic settings store of `tm-02`.

**Option b) Explicit time-offset concept with an application service (CHOSEN)**

```mermaid
classDiagram
    direction LR
    class TimeOffset {
        <<value object>>
        days
        none()
        advancedByOneDay()
        applyTo(Clock) Clock
    }
    class TimeTravel {
        <<primary port>>
        currentState() TimeTravelState
        advanceOneDay() TimeTravelState
    }
    class TimeTravelService {
        <<application service>>
    }
    class TimeTravelState {
        applicationTime
        offset
    }
    class SystemSettings {
        <<port, from tm-02>>
        find(SettingKey)
        put(SettingKey, value)
    }
    class ApplicationClock {
        <<from tm-01>>
        useSource(Clock)
    }
    class ApplicationTimeAdvanced {
        <<domain event>>
        newToday
        offset
    }
    TimeTravel <|.. TimeTravelService
    TimeTravelService ..> TimeOffset
    TimeTravelService ..> SystemSettings : TIME_OFFSET key
    TimeTravelService ..> ApplicationClock : installs shifted source
    TimeTravelService ..> ApplicationTimeAdvanced : publishes
    TimeTravel ..> TimeTravelState
```

| Element | Change | Description |
|---|---|---|
| `TimeOffset` | added | Value object: whole number of days, never negative. `advancedByOneDay()` is its only way to grow, so moving backwards cannot be expressed. `applyTo(realClock)` produces the shifted clock. |
| `TimeTravel` | added | Primary port used by the REST adapter: current state, advance by one day. |
| `TimeTravelService` | added | Loads the offset from `SystemSettings` at startup and installs the shifted source. On advance: computes the next offset, stores it, installs the new source, publishes `ApplicationTimeAdvanced`. |
| `TimeTravelState` | added | What the UI needs: current application time and offset. |
| `TIME_OFFSET` setting key | added | `clock.offset-days`, integer, not encrypted. Defined in the time-travel package and stored through `SystemSettings`. |
| `ApplicationTimeAdvanced` | added | Domain event: the new application date and offset. Published API of the time-travel package, consumed by events, membership fees and members. |
| `ApplicationClock` (tm-01) | unchanged | Receives the shifted source through `useSource`. |

All time-travel types live in `com.klabis.common.timetravel` and are created only with the profile `time-travel`, except `TimeOffset` and `ApplicationTimeAdvanced`, which are plain types.

### D3: Jobs run asynchronously after a shift

Three listeners, one per owning module, react to `ApplicationTimeAdvanced` with `@ApplicationModuleListener` (asynchronous, after the shift's transaction commits, tracked by the Spring Modulith event publication registry):

- events: `completeExpiredEvents(newToday)`
- membership fees: `processCampaignEnd(newToday)`
- members: `processMembersComingOfAge(newToday)`

The shift itself completes immediately and does not depend on the jobs. A failing job does not undo the shift or stop the others. It stays as an incomplete publication in the registry and is visible in the logs.

Because each action moves exactly one day and every advanced day is processed, age-out does not skip a date. The nightly cron jobs keep running on real time and process the current application date. The only overlap is a shift made between real midnight and the cron run (00:05 for age-out): that application date is then processed twice and the previous one not at all. This is accepted for a test tool (see Risks).

Alternative considered: synchronous `@EventListener`, so the response returns after the jobs finish. Rejected by decision: the jobs stay decoupled from the request, as with other cross-module reactions.

### D4: Dedicated time-travel resource, root only links to it

`RootModel` stays an empty marker. A root postprocessor, which exists only with the profile, adds the link `timeTravel` for every authenticated user. The resource `/api/time-travel`:

- `GET` returns the application time and the offset, and the `advanceTime` affordance when the caller holds `SYSTEM_ADMINISTRATOR`.
- `POST` advances by one day and returns the new state (same body as `GET`), so the client does not need a second request.

The frontend detects time travel by the presence of the `timeTravel` root link. No link means no time travel: offset 0 and the browser's own time.

Alternative considered: `serverTime` and `timeOffset` directly on the root. Rejected by decision: the root should not carry state of a feature switched on by a profile.

### D5: Frontend `useNow()` and the top bar

- `useNow()`: when the root carries `timeTravel`, it reads the time-travel resource and the moment it was received (`dataUpdatedAt`) and returns `Date.now() + (applicationTime − receivedAt)`. This covers the offset and a wrong browser clock. Without the link it returns the browser time and does not fetch anything.
- Components that display time (top bar clock) re-render every 30 seconds. Components that only need "today" read it once per render.
- Top bar (`Layout`): when the root carries `timeTravel`, it shows the application date and time (`d. M. yyyy HH:mm`) next to the notification bell. When the time-travel resource carries `advanceTime`, it also shows the "+1 den" button. After a successful submit the time-travel query is updated from the response and all other queries are invalidated, because every date-dependent view may have changed.
- Switched to `useNow()`: `CalendarPage`, `useEventsFilterState`, `eventsFilterUtils`, `AttendanceOverviewPage`, `registrationAge` (`isMinorOnDate` default argument), `dateUtils`. Unchanged: `HalFormsDateTime` (time zone offset only), `ToastContext` and `staleBundleReload` (technical ids and real elapsed time).

### D6: Local development and environments

`runLocalEnvironment.sh` does not enable `time-travel` by default. The profile is added explicitly where wanted (test environment deployment, local `SPRING_PROFILES_ACTIVE`). E2E tests do not enable it, because a shared shifted clock would break date assumptions of other scenarios.

## API

### `GET /api` (changed)

New HAL link, only with profile `time-travel`, for every authenticated user:

| Rel | Target |
|---|---|
| `timeTravel` | `GET /api/time-travel` |

The root body is unchanged.

### `GET /api/time-travel` (new)

- Exists only with profile `time-travel`. Any authenticated user. Security `KlabisAuth: [openid]`.
- Response `200`, `application/prs.hal-forms+json`:

| Field | Type | Meaning |
|---|---|---|
| `applicationTime` | string, date-time | current application time |
| `offset` | string, ISO-8601 period (`P3D`) | how far the application time runs ahead of real time |

- Links: `self`.
- Affordance `advanceTime` → `POST /api/time-travel`, no properties, only for `SYSTEM_ADMINISTRATOR`.

### `POST /api/time-travel` (new)

- Exists only with profile `time-travel`. `x-klabis-authority: SYSTEM_ADMINISTRATOR`, security `KlabisAuth: [openid]`.
- No request body. Moves the application time forward by one calendar day, stores the offset and publishes `ApplicationTimeAdvanced` (jobs run asynchronously, D3).
- Response `200` with the same body, links and affordances as `GET`.

## Risks / Trade-offs

- [The profile is enabled in production by mistake] → It is never in default profiles or in the production deployment configuration. Without `SYSTEM:ADMINISTRATOR` nobody can shift anyway, and the top bar makes an active offset visible to everyone.
- [Something still reads real time for a business rule (missed in tm-01)] → The tm-01 ArchUnit guard. QA scenarios in the spec exercise deadlines, event completion and age-out after a shift.
- [The UI refreshes before the asynchronous jobs finish and shows an event as not yet finished] → The jobs take well under a second at club scale. A later refetch (navigation, focus) shows the result. Acceptable for a test tool.
- [A listener job fails] → The shift stays. The incomplete event publication stays in the registry, and the failure is logged. All three jobs are idempotent for already processed data (events already finished, campaign already closed).
- [A shift between real midnight and the nightly cron runs processes one application date twice and skips the previous one] → Accepted for a test tool. Testers avoid shifting around midnight, and a skipped age-out date affects only members born on that exact day.
- [Other open browser tabs show a stale clock] → The clock keeps running locally from the last received application time. Other users see a shift after their next refetch of the time-travel resource. Acceptable for a test environment.

## Glossary

- **Application time**: the date and time the application considers "now". Equals real time unless time travel is enabled.
- **Time offset**: the whole number of days by which the application time runs ahead of real time. Only grows.
- **Time travel**: moving the application time forward in a test environment.
