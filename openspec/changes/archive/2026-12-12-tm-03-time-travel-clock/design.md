# Design

## Context

See proposal.md for motivation and `specs/time-travel/spec.md` for the requirements.

Starting point (`tm-01`, `tm-02` and `move-business-logic-out-of-infrastructure` are implemented and archived):

- `tm-01-refactor-clock-injection` (ADR-016): every business rule and business timestamp reads "now" from the process-wide `ApplicationClock`. The `Clock` bean delegates to it. `ApplicationClock.useSource(Clock)` replaces the source. Category C (tokens, OAuth2, metrics, GDPR access audit, iCal `DTSTAMP`) stays on real time. `ApplicationClockArchitectureTest` allows `Clock.systemDefaultZone()` / `systemUTC()` only inside `ApplicationClock`, with no allow-list.
- `tm-02-system-administrator-authority`: the internal authority `SYSTEM:ADMINISTRATOR` and the generic `SystemSettings` port with typed `SettingKey`s over `common.system_setting`. `SettingKey` offers only the `string(name, encrypted)` factory today.
- `move-business-logic-out-of-infrastructure` (ADR-016 point 8, ADR-017): infrastructure holds technology adapters only. Every class in `..infrastructure..` is a `@PrimaryAdapter` or `@SecondaryAdapter`; adapters never read time (`Clock`, `ApplicationClock`, `now()`); a listener or scheduler delegates to one primary-port method. `common.tagging` shows the `application` / `domain` / `infrastructure` layout inside `common`.
- `GET /api` (`RootController`, `common.ui`) returns an empty `RootModel`. Every link comes from per-module postprocessors on `EntityModel<RootModel>`. The frontend caches the root with `useRootResource` (`staleTime` 5 min).
- Date-driven jobs are date-less port methods that resolve "today" from the injected `Clock` in the application service: `EventManagementPort.finishExpiredActiveEvents()`, `FeeYearLifecyclePort.processCampaignEnd()`, `MemberAgeOutPort.processMembersComingOfAge()`. The cron schedulers (`infrastructure.scheduler`) only call them. Age-out matches members born exactly 18 years before today, so every application date must be processed once and none skipped.
- Profiles are already used as on/off switches (`email` / `!email`, `oris`, `metrics`).

## Goals / Non-Goals

**Goals:**

- Application time = real time + whole days of offset, only with the profile `time-travel`.
- Forward-only, +1 day per action, offset kept across restarts.
- Date-driven jobs run for the new day as part of the shift, before it is answered.
- Frontend "now" agrees with the backend's application time.
- The root resource stays free of feature-specific state: it only links to time travel.

**Non-Goals:**

- No arbitrary jumps, no backwards moves, no reset (a reset is a fresh in-memory database, i.e. a restart).
- No shifting of cron triggers: `@Scheduled` jobs keep firing on real time and simply see the application date.
- No catch-up of sync, retention or cleanup jobs after a shift.
- Category C stays on real time: sessions, tokens and e-mailed links are unaffected.

## Decisions

### D1: The profile installs the shifted source of the application clock

Without the profile nothing changes: `ApplicationClock` keeps its default source (the system clock) and none of the time-travel beans exist (no service, no controller, no root link). The scheduler adapters keep their time-advanced handler, but nothing publishes the event.

With the profile `time-travel`, the time-travel service loads the stored `TimeOffset` from `SystemSettings` during startup, before the application accepts requests, and installs the offset with a new `ApplicationClock.useDayOffset(long days)`. `ApplicationClock` builds the shifted source itself: the real system clock moved forward by the given number of calendar days in the system zone, so the time of day is preserved across daylight-saving changes (spec: "keeps the time of day"); `0` installs the plain system clock. Because the `Clock` bean delegates to `ApplicationClock`, beans and domain objects see the same shifted time.

The shift lives in `ApplicationClock` because only it may create the real system clock (`ApplicationClockArchitectureTest`), and the injected `Clock` cannot serve as the base: it delegates to `ApplicationClock` and would shift itself. ADR-016 point 1 gains `useDayOffset`.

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
        useDayOffset(days)
    }
    class ApplicationTimeAdvanced {
        <<domain event>>
        newToday
        offset
    }
    TimeTravel <|.. TimeTravelService
    TimeTravelService ..> TimeOffset
    TimeTravelService ..> SystemSettings : TIME_OFFSET key
    TimeTravelService ..> ApplicationClock : installs day offset
    TimeTravelService ..> ApplicationTimeAdvanced : publishes
    TimeTravel ..> TimeTravelState
```

| Element | Change | Description |
|---|---|---|
| `TimeOffset` | added | Value object: whole number of days, never negative. `advancedByOneDay()` is its only way to grow, so moving backwards cannot be expressed. |
| `TimeTravel` | added | Primary port used by the REST adapter: current state, advance by one day. |
| `TimeTravelService` | added | Loads the offset from `SystemSettings` at startup and installs it with `ApplicationClock.useDayOffset`. On advance: computes the next offset, stores it, installs it, publishes `ApplicationTimeAdvanced` (D3). Advances are serialized, so two requests never interleave. |
| `TimeTravelState` | added | What the UI needs: current application time (read by the service from the injected `Clock`) and offset. |
| `TIME_OFFSET` setting key | added | `clock.offset-days`, `SettingKey.integer(name, encrypted = false)`, defined in the time-travel package and stored through `SystemSettings`. |
| `SettingKey.integer` (tm-02) | added | Factory next to `string`: stores the `Integer` as its decimal text and parses it back. (`int` is a Java keyword, hence `integer`.) |
| `ApplicationTimeAdvanced` | added | Domain event: the new application date and offset. Published API of the time-travel package, consumed by events, membership fees and members. |
| `ApplicationClock` (tm-01) | changed | New `useDayOffset(long days)` installs the system clock moved forward by whole calendar days (D1). `useSource` and `reset` stay for tests. |

Package layout follows ADR-017, like `common.tagging`:

- `com.klabis.common.timetravel`: `ApplicationTimeAdvanced` (published API, plain type).
- `common.timetravel.domain`: `TimeOffset` (plain type).
- `common.timetravel.application`: `TimeTravel`, `TimeTravelService`, `TimeTravelState`, `TIME_OFFSET`.
- `common.timetravel.infrastructure.restapi`: controller and root link processor, `@PrimaryAdapter`.

Every bean is created only with the profile `time-travel`.

### D3: Jobs run synchronously as part of a shift

The existing cron adapters of the three owning modules (`EventCompletionScheduler`, `FeeSelectionDeadlineScheduler`, `MinorAgeOutJob`, all `@PrimaryAdapter` in `<module>.infrastructure.scheduler`) get a second trigger: a plain synchronous `@EventListener` on `ApplicationTimeAdvanced` that calls the same date-less port method as their `@Scheduled` method. One adapter per module owns both triggers of its date job; no profile gate is needed, because only `TimeTravelService` publishes the event:

- events: `EventManagementPort.finishExpiredActiveEvents()`
- membership fees: `FeeYearLifecyclePort.processCampaignEnd()`
- members: `MemberAgeOutPort.processMembersComingOfAge()`

`TimeTravelService.advanceOneDay()` stores the offset, installs it in `ApplicationClock` and only then publishes the event, so the services already read the new day from the injected `Clock`. `newToday` in the event is informative; the listeners do not pass it on. The listeners run in the request thread, so `POST /api/time-travel` answers after all three jobs are done. Each port method keeps its own transaction; the shift is not wrapped in one transaction with them.

Because advances are serialized and the jobs finish before the next advance can start, every application date is processed exactly once, even with quick repeated clicks. The nightly cron jobs keep running on real time and process the current application date. The only overlap is a shift made between real midnight and the cron run (00:05 for age-out): that application date is then processed twice and the previous one not at all. This is accepted for a test tool (see Risks).

This deliberately deviates from the usual `@ApplicationModuleListener` (ADR-017 point 1): the event exists only to fan the shift out to the owning modules, and running it asynchronously would let a later shift overtake an earlier one's jobs, which skips an age-out date.

Alternatives considered:

- Asynchronous `@ApplicationModuleListener`: two quick shifts can process the later day twice and skip the earlier one. Rejected by decision.
- Port overloads taking the date from the event: reintroduce the dates `move-business-logic-out-of-infrastructure` removed and give every job two entry points. Rejected.

### D4: Dedicated time-travel resource, root only links to it

`RootModel` stays an empty marker. A root postprocessor, which exists only with the profile, adds the link `timeTravel` for every authenticated user. The resource `/api/time-travel`:

- `GET` returns the application time and the offset, and the `advanceTime` affordance when the caller holds `SYSTEM_ADMINISTRATOR`.
- `POST` advances by one day and returns the new state (same body as `GET`), so the client does not need a second request.

The controller reads both values from `TimeTravel.currentState()` / `advanceOneDay()` and never reads time itself (ADR-016 point 8).

The frontend detects time travel by the presence of the `timeTravel` root link. No link means no time travel: offset 0 and the browser's own time.

Alternative considered: `serverTime` and `timeOffset` directly on the root. Rejected by decision: the root should not carry state of a feature switched on by a profile.

### D5: Frontend `useNow()` and the top bar

- `ApplicationTimeProvider`, mounted once for the authenticated application: when the root carries `timeTravel`, it reads the time-travel resource and the moment it was received (`dataUpdatedAt`) and provides the difference `applicationTime − receivedAt`. This covers the offset and a wrong browser clock. Without the link it provides 0 and does not fetch anything.
- `useNow()` returns `Date.now()` plus the provided difference; without a provider (e.g. isolated component tests) it is the browser time. `useTodayIso()` gives the stable ISO date for hook dependencies.
- Components that display time (top bar clock) re-render every 30 seconds. Components that only need "today" read it once per render.
- Top bar (`Layout`): when the root carries `timeTravel`, it shows the application date and time (`d. M. yyyy HH:mm`) next to the notification bell. When the time-travel resource carries `advanceTime`, it also shows the "+1 den" button. After a successful submit all queries are invalidated (the standard behaviour of the authorized mutation), the time-travel resource included, because every date-dependent view may have changed.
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
- No request body. Moves the application time forward by one calendar day, stores the offset and publishes `ApplicationTimeAdvanced`; the date-driven jobs finish before the response (D3).
- Response `200` with the same body, links and affordances as `GET`.

## Risks / Trade-offs

- [The profile is enabled in production by mistake] → It is never in default profiles or in the production deployment configuration. Without `SYSTEM:ADMINISTRATOR` nobody can shift anyway, and the top bar makes an active offset visible to everyone.
- [Something still reads real time for a business rule (missed in tm-01)] → The tm-01 ArchUnit guard. QA scenarios in the spec exercise deadlines, event completion and age-out after a shift.
- [The shift request takes as long as the three jobs] → Well under a second at club scale. In return the UI invalidates its queries only after the jobs are done and shows their result.
- [A listener job fails] → The shift stays (offset stored and installed before the event), the request fails with an error and the failure is logged; listeners after the failing one do not run for that day. Event completion and campaign end catch up on the next shift or cron run, because they select by "before today" and are idempotent; a missed age-out date is not repeated. Acceptable for a test tool.
- [A shift between real midnight and the nightly cron runs processes one application date twice and skips the previous one] → Accepted for a test tool. Testers avoid shifting around midnight, and a skipped age-out date affects only members born on that exact day.
- [Other open browser tabs show a stale clock] → The clock keeps running locally from the last received application time. Other users see a shift after their next refetch of the time-travel resource. Acceptable for a test environment.

## Glossary

- **Application time**: the date and time the application considers "now". Equals real time unless time travel is enabled.
- **Time offset**: the whole number of days by which the application time runs ahead of real time. Only grows.
- **Time travel**: moving the application time forward in a test environment.
