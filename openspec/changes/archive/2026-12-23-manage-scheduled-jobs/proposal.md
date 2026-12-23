# Proposal

## Why

Klabis runs eleven recurring jobs (finishing past events, closing the fee selection, ORIS discovery, synchronisation, clean-ups), but the application administrator cannot see them. Whether a job ran, whether it failed and when it runs next can only be found in the server log, and a failed job cannot be repeated before its next scheduled time.

The jobs also share no mechanism: each module declares its own `@Scheduled` methods, and six of the schedules are fixed in code, so changing them needs a rebuild. More scheduled work is planned (automatic import of ORIS events, #425), so the common mechanism is worth introducing now.

## What Changes

**For the system administrator**

- A new page "Správa aplikace" in the Administrace section gathers functions for the system administrator in tabs. It starts with one tab, "Naplánované úlohy"; later system functions are added as further tabs instead of new menu entries.
- The "Naplánované úlohy" tab lists all scheduled jobs. For each job it shows the name, a short description, the schedule, the last run (start, duration, result, error) and the next planned run.
- A "Spustit nyní" action starts a job immediately. Jobs run one at a time, as today, so a job started by hand may wait for the running one.
- Only the **last** run of each job is kept. It is held in memory, so it is empty after a restart until the job runs again.
- The page and the action are available only to users with `SYSTEM:ADMINISTRATOR`.

**Internally**

- All recurring jobs move from `@Scheduled` to JobRunr (free edition, LGPL 3.0) with its in-memory storage, hidden behind our own interface so that the library can be replaced without touching the modules, the API or the page.
- The six fixed schedules become configurable through keys in their own modules (for example `klabis.events.completion-cron`), with today's times as defaults. Existing keys and `KLABIS_*` environment variables stay as they are.
- There is one documented way to add a job: our own `@ScheduledJob` annotation on the method that starts the work.

```mermaid
flowchart LR
    C[Module configuration] -->|schedule| Q[JobRunr]
    P[Naplánované úlohy tab] -->|run now| Q
    Q --> T[Job in module]
    T --> A[Primary port of the module]
    Q -->|run finished| L[Last run in memory]
    L --> P
```

### Jobs

| Job | Schedule today | Configuration key |
|---|---|---|
| `TokenCleanupJob` | `0 0 0 * * *` | new |
| `MinorAgeOutJob` | `0 5 0 * * *` | new |
| `EventCompletionScheduler` | `0 0 2 * * *` | new |
| `FeeSelectionDeadlineScheduler` | `0 0 3 * * *` | new |
| `SyncHistoryRetentionJob` | `0 0 3 * * *` | new |
| `NotificationRetentionJob` | `0 15 3 * * *` | new |
| `SyncScheduler`, full pass | `0 0 2 * * *` | `klabis.sync.scan-cron` |
| `SyncScheduler`, due scan | every 15 minutes | `klabis.sync.due-scan-interval` |
| `DisciplineDiscoveryTrigger` | `0 0 3 * * *` and 10 s after start | `klabis.disciplines.discovery-cron` |
| `MemberDiscoveryTrigger` | `0 30 3 * * *` and 10 s after start | `klabis.members.oris-discovery-cron` |
| `OrisEventRegistrationDiscoveryTrigger` | `0 30 * * * *` and 30 s after start | `klabis.events.oris-entries-discovery-cron` |

The three discovery jobs exist only when the ORIS integration is active; otherwise they are not listed.

### Behaviour that must stay the same

- **Schedules.** Every job keeps its current default time and its run after start. Only on the two days a year when the clocks change can a run differ: a daily job then runs exactly once instead of being skipped or run twice.
- **Missed runs.** A run missed because the application was down is skipped. A run delayed by another job still takes place.
- **Synchronisation scan.** The circuit-breaker check and the handling of errors per record stay in `SyncScheduler`; JobRunr's automatic retries are turned off. Scheduling of individual records (`sync_schedule`) is untouched.
- **Time travel.** Moving time forward keeps calling the module ports directly and synchronously, so these runs are not shown as job runs. JobRunr itself runs on real time.

### Out of scope

- History of older runs, and keeping the last run across restarts.
- Changing schedules, pausing or disabling jobs from the page.
- Moving existing system functions to the new page. The ORIS club key stays in the synchronisation settings and time travel stays in the top bar.
- The JobRunr dashboard. It runs on a separate port, in English and with its own password instead of Klabis permissions; it stays turned off.
- Persistent job storage and clustering. All environments use in-memory H2, where neither would bring anything; to be reconsidered with the move to PostgreSQL.
- New jobs, including the ORIS event import (#425).

## Capabilities

### New Capabilities

- `scheduled-jobs`: overview of scheduled jobs for the system administrator, the result of their last run, running a job on demand, and configurable schedules with documented defaults.

### Modified Capabilities

- `application-navigation`: the Administrace section offers a "Správa aplikace" entry to system administrators.
- `time-travel`: schedules and run times of scheduled jobs are added to the exceptions that keep running on real time.

## Impact

- **Backend, common:** JobRunr configuration, job registration (name, description, schedule), recording of the last run, and REST endpoints for the list and for running a job.
- **Backend, modules:** the jobs listed above in `common.users`, `members`, `events`, `membershipfees`, `sync` and `notifications`. `@EnableScheduling` is removed once no `@Scheduled` method is left.
- **Failure reporting:** `SyncHistoryRetentionJob` and the token clean-up behind `TokenCleanupJob` currently swallow their exceptions and would look successful; they must let the failure through. For jobs that isolate errors per item, a successful result means only that the run completed.
- **Tracing:** `ObservationTracingConfiguration` starts new traces only for API requests and Spring scheduled tasks. Job runs use the same Spring observation, so they keep their traces and the configuration does not change.
- **Concurrency:** Spring runs the jobs one after another on a single thread, while JobRunr sizes its worker pool by the number of CPUs. JobRunr is limited to one worker to keep today's behaviour.
- **API:** new endpoints in the OpenAPI specification; no change to existing ones.
- **Frontend:** new "Správa aplikace" page with the "Naplánované úlohy" tab, and its menu entry.
- **Dependencies:** `jobrunr-spring-boot-4-starter`. No database migration.
- **Tests:** the scheduler must not start jobs during tests; job logic is still tested on the application services.
- **Replaces** the change `introduce-quartz-scheduler`, which planned a migration to Quartz without the page.
