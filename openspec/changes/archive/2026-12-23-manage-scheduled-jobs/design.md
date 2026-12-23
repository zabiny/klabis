# Design

## Context

See `proposal.md` for the motivation and the list of jobs. What shapes the approach:

- Trigger classes are thin primary adapters that call one port method (ADR-017). The two retention jobs and `SyncScheduler` hold their logic in the `application` package.
- `EventCompletionScheduler`, `FeeSelectionDeadlineScheduler` and `MinorAgeOutJob` also listen to `ApplicationTimeAdvanced` and call the port synchronously.
- Spring runs all jobs on one scheduler thread, so today they never overlap and a late job is delayed, not dropped.
- `common` is a plain package that depends on no module (ADR-018); modules plug in through types owned by `common`.
- The backend identifies things, the frontend words them in Czech (ADR-012).
- All environments use in-memory H2 with one application instance.

No domain aggregate changes, so there are no alternative domain models to choose from. The new concepts are technical and live in `common.scheduling`.

## Goals / Non-Goals

**Goals:**

- Adding a job means annotating one method in the owning module and its Czech texts in the frontend.
- The scheduling library is hidden behind an interface: modules, the application layer, the API and the page do not depend on JobRunr, and replacing it means writing one new adapter.
- Default run times, order of execution and work done by the jobs do not change.

**Non-Goals:**

- Job parameters, retries, dependencies between jobs.
- Running two scheduling libraries at once or choosing one by configuration.

## Decisions

### D1: Modules mark job methods with `@ScheduledJob`; JobRunr is hidden behind `JobEngine`

`@ScheduledJob` is our own annotation in `common.scheduling`. It replaces `@Scheduled` on the existing trigger methods, so the module classes stay as they are:

```java
@ScheduledJob(id = "member-discovery",
              cron = "${klabis.members.oris-discovery-cron}",
              runAfterStart = "PT10S")
void discoverNewMembers() {
    discoveryPort.discoverNewMembers();
}
```

| Attribute | Meaning |
|---|---|
| `id` | stable job id, required |
| `cron` or `interval` | the schedule, exactly one of them; accepts property placeholders. An interval accepts the current values such as `15m`. |
| `runAfterStart` | optional delay of a one-off run after application start |

A processor in `common.scheduling` finds the annotated methods of all beans and plans them through `JobEngine` once all beans exist (`SmartInitializingSingleton`), so a wrong schedule stops the start-up before the application accepts requests. JobRunr starts its worker only when the application is ready, so no job runs earlier. The processor calls the method through the Spring bean, so `@Transactional` on the retention jobs keeps working. Start-up fails for a duplicate id, a method with parameters, a missing schedule or both schedules at once.

The discovery triggers have two methods today, one for the cron and one for the run after start; they become one.

```mermaid
flowchart LR
    subgraph Modules
        E[events / members / sync / ...] -->|annotate| J["@ScheduledJob method"]
    end
    subgraph app[common.scheduling.application]
        J --> R[Annotation processor and job registration]
        P[ScheduledJobsPort] --> S[Job run state]
        X[ScheduledJobExecutor] --> S
        X -->|calls| J
        R --> G([JobEngine])
        P --> G
    end
    subgraph infra[common.scheduling.infrastructure]
        A[REST API] --> P
        Q[JobRunr adapter] -.->|implements| G
        Q -->|job is due| X
    end
```

**`JobEngine`** is a secondary port. It works only with job ids, schedules and times, never with JobRunr types:

| Operation | Meaning |
|---|---|
| plan a job | run it repeatedly by a cron expression or an interval |
| run once at a time | the run after start |
| run now | "Spustit nyní"; the run comes back marked as started by hand (D5) |
| next planned run | time of the nearest run by the cron expression or interval |

Every implementation has to guarantee: jobs run one at a time, a delayed run is executed (D3), a failed run is not repeated, runs missed while the application was down are skipped, and an unsupported schedule is refused when the job is planned.

**`ScheduledJobExecutor`** is the way back: when a job is due, the adapter calls it with the job id and what triggered the run: the schedule, the application start or an administrator (`RunTrigger`). The application must know when the run after start has taken place, so that it is no longer reported as the next run; comparing times would not be reliable. The executor finds the job, calls its method, and keeps the run state (D5) and the trace (D8), so none of that depends on the library.

**JobRunr adapter** (`common.scheduling.infrastructure.jobrunr`) is the only place that imports `org.jobrunr`; an ArchUnit rule guards it. JobRunr stores only a request with the job id and the trigger. The adapter also checks the cron values (D4).

The adapter both implements `JobEngine` and calls the application, and its request and handler refer to each other. The whole package is therefore a `@SecondaryAdapter` (in `package-info.java`), and `ScheduledJobExecutor` stays an application class without a port stereotype; as a `@PrimaryPort` it would break `hexagonalArchitectureShouldBeRespected`.

ORIS jobs are methods of beans that exist only with the `oris` profile, so they are not listed without it.

*Alternatives:*

- JobRunr's `@Recurring` on the trigger methods looks almost the same, but ties every module to the library, has no run after start, and bypasses the run state and traces kept by `ScheduledJobExecutor`.
- A bean describing each job instead of an annotation needs no processor, but adds a configuration class or bean method per job and moves the schedule away from the code it runs.

### D2: JobRunr configuration

These settings fulfil the guarantees of `JobEngine`:

| Setting | Value | Reason |
|---|---|---|
| `jobrunr.database.type` | `mem` | Without it JobRunr would create its tables in the application database. |
| `jobrunr.background-job-server.enabled` | `true` | Off by default. |
| `jobrunr.background-job-server.worker-count` | `1` | Jobs do not overlap, as today. The same job therefore never runs twice at once either. |
| `jobrunr.background-job-server.thread-type` | `PlatformThreads` | With virtual threads, the default on Java 21, the worker count is only a counter and two jobs can rarely overlap; platform threads give a pool of exactly one thread. |
| `jobrunr.background-job-server.poll-interval-in-seconds` | `1` | Default 15 s would delay every run by up to that long. In-memory storage allows 1 s; an SQL storage needs at least 5 s. JobRunr starts a job up to one interval early, so a job that depends on the current date must not be planned exactly at midnight. |
| `jobrunr.jobs.default-number-of-retries` | `0` | A safeguard: failures do not reach JobRunr (D6), but its default of 10 retries would repeat any that did. |
| `jobrunr.dashboard.enabled` | `false` | Replaced by our page. |
| `jobrunr.miscellaneous.allow-anonymous-data-usage` | `false` | On by default; no usage data is sent out. |

*Alternatives:* Quartz was designed first. It needs a conversion of the existing cron values and a careful misfire policy, otherwise it drops a run that only waited for another job. Several workers were rejected because jobs planned for the same time would overlap for the first time over the same data.

### D3: A delayed run is executed, not dropped

A job whose time comes while another one runs stays queued and runs afterwards. An experiment with JobRunr 9.1.1, one worker and in-memory storage confirmed this for planned runs and runs started by hand. JobRunr does not queue a second planned run of a job that is already planned, queued or running.

Runs missed while the application is down are skipped; catching up is a feature of the paid edition and is not wanted here.

### D4: Existing cron values stay valid

JobRunr accepts six-field cron expressions and gave the same times as Spring for all current defaults, except on the days when the clocks change:

- In March, a job planned for 2:00 is skipped by Spring for that day; JobRunr runs it at 3:00.
- In October, Spring runs a job planned for 2:00 twice, JobRunr once. The hourly job skips the second 2:30.

This is accepted: a daily job now runs exactly once on those days. JobRunr also differs in rarely used expressions:

- Sunday as `7`, `?`, macros such as `@daily` and expressions without exactly six fields are refused. The start-up then stops with a message naming the configuration key.
- When both day-of-month and day-of-week are restricted, JobRunr runs on days matching **either** of them, Spring only on days matching both. A step in day-of-week (`*/2`) also selects different days. Both are refused in the same way, so that a schedule never changes silently.
- `-` is handled by the job registration, before `JobEngine`, and means no planned runs, as with `@Scheduled`. A run after start still takes place, as today, where it is a separate `@Scheduled` method. The job stays listed and can be started by hand.

New keys, all with an environment variable as for the existing ones:

| Job id | Key | Default |
|---|---|---|
| `password-token-cleanup` | `klabis.users.token-cleanup-cron` | `0 0 0 * * *` |
| `minor-age-out` | `klabis.members.age-out-cron` | `0 5 0 * * *` |
| `event-completion` | `klabis.events.completion-cron` | `0 0 2 * * *` |
| `fee-selection-deadline` | `klabis.membership-fees.selection-deadline-cron` | `0 0 3 * * *` |
| `sync-history-retention` | `klabis.sync.history-retention-cron` | `0 0 3 * * *` |
| `notification-retention` | `klabis.notifications.retention-cron` | `0 15 3 * * *` |
| `sync-full-pass` | `klabis.sync.scan-cron` | existing |
| `sync-due-scan` | `klabis.sync.due-scan-interval` | existing |
| `discipline-discovery` | `klabis.disciplines.discovery-cron` | existing |
| `member-discovery` | `klabis.members.oris-discovery-cron` | existing |
| `event-registration-discovery` | `klabis.events.oris-entries-discovery-cron` | existing |

A schedule may include a one-off run after start (10 or 30 seconds for the discovery jobs), registered as a separate one-off job. JobRunr starts an interval job only after the first interval passes, so `sync-due-scan` also gets a one-off run right after start, matching `fixedRate` today.

### D5: Run state is kept by our component

`common.scheduling` keeps in memory, per job, whether it is running, whether a run started by hand is pending, and the last finished run (start, duration, result, error message). The shown state is derived: running → `RUNNING`, otherwise pending → `WAITING`, otherwise `IDLE`. A planned run and a run started by hand of the same job can both be queued, so a single stored state would be wrong after the first of them ends.

JobRunr stores finished runs too, but they do not give a reliable last run: they disappear after 36 hours, and one-off runs after start are not linked to the recurring job at all.

- "Spustit nyní" atomically marks a run as pending if the job is `IDLE`, then asks `JobEngine` to run it; in any other state it is refused. If `JobEngine` fails, the mark is removed again.
- `ScheduledJobExecutor` marks the job as running and, only for a run started by hand, removes the pending mark. After the method ends it stores the result and marks the job as not running.
- The page gets the exception type and message of a failure only; the stack trace is in the log.
- A planned run waiting for the worker is not shown as `WAITING` and "Spustit nyní" stays available. The wait is short, and the worst outcome is one extra run after the planned one.

Times come from the real clock, not `Clock` / `ApplicationClock`: JobRunr plans in real time and the specification requires the page to show it. This is an intentional exception to ADR-016, limited to one small application class, `SchedulingClock`, which is added to `TECHNICAL_TIME_ALLOW_LIST` in `ApplicationClockArchitectureTest`. The JobRunr adapter does not read the time: it gets the time of a one-off run as a parameter and takes the next planned run from JobRunr.

### D6: Jobs let failures through to the executor

`SyncHistoryRetentionJob` and `PasswordSetupServiceImpl.cleanupExpiredTokens` catch every exception and return 0. The catch blocks are removed; `ScheduledJobExecutor` records the failure and logs it with its stack trace, but does not pass it on to the engine: JobRunr would log it a second time and keep failed runs in memory until restart. Error isolation per item (synchronisation, discovery) stays, so there a success means the run completed.

### D7: Time-travel listeners stay as they are

The specification requires date-driven work to be done before the time shift is confirmed, and JobRunr runs asynchronously. The listeners keep calling the ports directly.

### D8: Job runs keep their traces

`ObservationTracingConfiguration` lets only API requests and `ScheduledTaskObservationContext` start a trace. `ScheduledJobExecutor` runs the method inside the same Spring observation (`ScheduledTaskObservationDocumentation.TASKS_SCHEDULED_EXECUTION` with `ScheduledTaskObservationContext`), adds the job id as a key value and records a failure on it. The tracing configuration and the observation name do not change.

### D9: Czech texts live in the frontend

The API returns the job id; the name and description are in `labels.ts`. A job without texts shows its id. This follows ADR-012 and the existing navigation labels.

*Alternative:* texts in the `@ScheduledJob` annotation. One place to edit, but Czech UI text would enter the backend.

## API

New module file `docs/openapi/spec/scheduling.yaml`, tag `ScheduledJobs`. All operations require `SYSTEM_ADMINISTRATOR` (`x-klabis-authority`).

| Operation | Request | Response |
|---|---|---|
| `GET /api/scheduled-jobs` (`listScheduledJobs`) | – | 200, collection of `ScheduledJobResponse`, not paged |
| `GET /api/scheduled-jobs/{jobId}` (`getScheduledJob`) | `jobId`: string | 200 `ScheduledJobResponse`; 404 `/errors/scheduled-job-not-found` |
| `POST /api/scheduled-jobs/{jobId}/run` (`runScheduledJob`) | no body | 204 accepted, the run has not finished; 404 `/errors/scheduled-job-not-found`; 409 `/errors/job-already-running` |

`ScheduledJobResponse`:

| Field | Type | Meaning |
|---|---|---|
| `id` | string | job id from D4 |
| `cron` | string, optional | cron expression as configured |
| `interval` | string (ISO-8601 duration), optional | for interval jobs, instead of `cron` |
| `state` | `IDLE` / `WAITING` / `RUNNING` | |
| `nextRunAt` | date-time, optional | nearest planned run, including the run after start; missing when the job has no planned run |
| `lastRun` | object, optional | `startedAt`, `duration` (ISO-8601), `result` (`SUCCESS` / `FAILURE`), `errorMessage` (failure only) |

- The 204 response declares `content: application/prs.hal-forms+json: {}`; without it a request accepting HAL+FORMS ends with 406.
- `state` and `result` are mapped to the enums of `common.scheduling` by `schemaMappings`; a top-level `enum` schema without a mapping generates Java code that does not compile.
- Both error types follow ADR-012: an exception implementing `UserFacingError`, a value in `_shared/problem.yaml` and a Czech text in `labels.errorTypes`. Neither has parameters.
- The module is registered by `openApiModule("scheduling", …)` in `backend/build.gradle.kts` and by path references in `klabis.yaml`, as `timetravel` is.

Hypermedia:

- API root: link `scheduledJobs`, present only for system administrators.
- Collection: `self`.
- Item: `self`; template `runScheduledJob` only in state `IDLE`.

## UI wireframes

[Správa aplikace](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Application-Management-Page-Wireframes): 1a the table with all job states, 2a confirmation after "Spustit nyní", 2b the job was started meanwhile.

While a job is `WAITING` or `RUNNING`, the row shows that state together with the previous run, which is replaced when the new run finishes.

- Page component `ApplicationManagementPage` on the route `/application-management`, with tabs selected by `?tab=` like `SettingsPage`, but without `HalRouteProvider` and `HalPageGate`: the page itself has no resource, and the gate would replace the loaded table by an error page after one failed reload and stop polling. An error is shown only when there are no loaded jobs or access is refused.
- `useRootNavigation` maps the root link `scheduledJobs` to the entry "Správa aplikace" in the admin section, similarly to `event-settings`. A future tab adds its root link to the same entry.
- The tab loads its data by `useHalCollection` on the root link with the default `staleTime` of 0, so returning to the page shows current data.
- The table reloads after "Spustit nyní" and every 2 seconds while any job is `WAITING` or `RUNNING` (`refetchInterval`); otherwise it does not poll.
- The schedule is shown as the configured cron expression, or as "každých 15 min" for an interval. The readable information is the next run; a cron-to-text library is not added.

## Glossary

| Term | Meaning |
|---|---|
| Scheduled job (naplánovaná úloha) | Recurring work the application does on its own, identified by a stable id |
| Schedule (plán) | When a job runs: cron expression or interval, optionally a one-off run after start |
| Last run (poslední běh) | The most recently finished run of a job and its result |
| Run on demand (spuštění na vyžádání) | A run started by a system administrator |

## Testing

- `jobrunr.background-job-server.enabled=false` in the test `application.properties`, because some tests do not use the `test` profile; no job starts by itself in tests.
- The application part of `common.scheduling` is tested with a fake `JobEngine`: state changes including a planned run and a run started by hand queued together, a failing engine, last run, refused second start, next run including the run after start.
- The annotation is tested on test beans: placeholders, run after start, a transactional method, and refused declarations.
- The guarantees of `JobEngine` are tested against the port with a running in-memory JobRunr: one job at a time, delayed run executed, no repeated run after a failure, accepted and refused cron values. The test does not use JobRunr types, so it can check a future adapter too.
- API authorization, templates and errors: `@WebMvcTest`.
- One test checks that all eleven jobs are registered with their default schedules with the `oris` profile, and eight without it.
- Existing trigger and service tests stay; those of the clean-up jobs change to expect the failure to propagate.

## Risks / Trade-offs

- [A long job holds back everything, including runs started by hand] → Same as today; the page shows what is running. Raise the worker count later if it becomes a problem.
- [Work started outside the scheduler, such as "import from ORIS" on the member list or a time shift, can overlap a run of the same job] → Exists today and is safe for discovery, which skips already paired records. The page does not show such work.
- [An error message may contain internal details] → Visible to system administrators only; the stack trace stays in the log.
- [Jobs start running when the application is ready, slightly later than `@Scheduled`] → Verify at start-up that the immediate `sync-due-scan` run succeeds, with and without example data.
- [Time-travel reset drops and recreates all tables while a job may run] → Exists today; JobRunr with in-memory storage has no tables, so it adds nothing.
- [JobRunr keeps finished runs in memory for 36 hours] → Small amounts, about 130 runs a day.
- [The starter was tried with Spring Boot 4.1 and Jackson 3 in a separate small application, not inside Klabis] → Verify first, in the task that introduces `common.scheduling`.
- [LGPL 3.0 licence and features moved to the paid edition over time] → JobRunr is an unmodified library behind `JobEngine` and can be replaced by another adapter.

## Migration Plan

1. Introduce `common.scheduling` and move jobs module by module; `@Scheduled` and JobRunr may coexist in between on the branch. Jobs of the two schedulers can overlap then, so the migration is deployed only as a whole.
2. Remove `@EnableScheduling` once no `@Scheduled` is left, then add the API and the page.
3. Record the decision as a new ADR (JobRunr with in-memory storage, one worker, behind the `JobEngine` port, own page instead of the dashboard, real clock) and describe how to add a job in the `backend-patterns` skill, replacing its mentions of `@Scheduled`.

No data migration and no configuration change is needed on deployment. Rollback is a redeploy of the previous version.
