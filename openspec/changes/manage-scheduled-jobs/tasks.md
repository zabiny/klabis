# Tasks

Each group is an independently committable slice and follows Red-Green-Refactor: write the failing test first, implement the minimum, refactor. D1–D9 refer to `design.md`. Until group 3 is finished, `@Scheduled` and JobRunr run side by side.

## 1. Scheduling mechanism with the first job

- [ ] 1.1 Add `jobrunr-spring-boot-4-starter` 9.1.1 with the settings of D2 and the background server disabled in the test profile; verify that the application starts with Spring Boot 4.1, creates no `jobrunr_*` tables, opens no dashboard port, and that the existing backend tests pass. If the starter does not work with our Boot or Jackson version, stop and return to the design.
- [ ] 1.2 `common.scheduling.application`: `JobEngine` port, `ScheduledJobExecutor` and the run state with the last run (D1, D5); a failure is recorded, logged and passed on; times come from the real clock; verify with unit tests over a fake `JobEngine` for success, failure, a newer run replacing the previous one, and the previous run kept while a new one runs.
- [ ] 1.3 JobRunr adapter in `common.scheduling.infrastructure.jobrunr` (D1–D4); verify with a contract test written against `JobEngine` with a running in-memory JobRunr: one job at a time, a delayed run executed, no retry after a failure, a one-off run, a next planned run, accepted current cron values, and refused `7`, `?`, `@daily` and both day fields restricted.
- [ ] 1.4 `@ScheduledJob` and its processor (D1): placeholders, `cron` or `interval` (including `15m`), `runAfterStart`, `-` for no planned runs, call through the Spring bean; a refused schedule names the configuration key; verify with tests on test beans, including a transactional method and every declaration that must stop the start-up.
- [ ] 1.5 Move `EventCompletionScheduler` to `@ScheduledJob` with `klabis.events.completion-cron` (D4), keeping its `ApplicationTimeAdvanced` listener (D7); verify with `EventCompletionSchedulerTest` and by running the application with a cron a minute ahead and seeing the run in the log.
- [ ] 1.6 Traces (D8): `ScheduledJobExecutor` runs the job in its own observation and `ObservationTracingConfiguration` accepts it next to the Spring one; verify with a test that a job run starts a trace and other observations without a parent still do not.
- [ ] 1.7 ArchUnit rule that only the adapter package depends on `org.jobrunr`; verify that it fails with a temporary import elsewhere and passes without it.
- [ ] 1.8 New ADR as described in the Migration Plan, including the exception to ADR-016, and "how to add a job" in the `backend-patterns` skill (`SKILL.md`, `domain-events.md`, `synchronization-adapter.md`, `testing-guide.md`); verify that the documented example matches the code of 1.5.

## 2. Other daily jobs

- [ ] 2.1 Move `MinorAgeOutJob` and `FeeSelectionDeadlineScheduler` with their new keys, keeping the time-travel listeners; verify with their existing tests.
- [ ] 2.2 Move `TokenCleanupJob` and let `cleanupExpiredTokens` pass its failure on (D6); verify with a test that a repository failure propagates and is recorded as a failed run.
- [ ] 2.3 Move `SyncHistoryRetentionJob` in the same way and `NotificationRetentionJob`; verify with their tests, including the propagated failure and that the deletion still runs in a transaction.

## 3. Synchronisation and ORIS jobs

- [ ] 3.1 Move `SyncScheduler` with its existing keys: full pass by cron, due scan by interval with a run right after start; circuit-breaker check and error handling per record unchanged; verify with `SyncSchedulerTest`.
- [ ] 3.2 Merge the two methods of `DisciplineDiscoveryTrigger`, `MemberDiscoveryTrigger` and `OrisEventRegistrationDiscoveryTrigger` into one with `runAfterStart` (10, 10 and 30 seconds); verify with their tests.
- [ ] 3.3 Remove `@EnableScheduling` and the Spring scheduled-task branch in `ObservationTracingConfiguration`, and forbid `@Scheduled` with an ArchUnit rule; verify that no `@Scheduled` is left.
- [ ] 3.4 Test of the registered jobs: eleven with the `oris` profile and eight without it, with the ids and default schedules of D4.
- [ ] 3.5 Start the application with and without example data and verify in the log that the due scan after start succeeds.

## 4. Overview of scheduled jobs

- [ ] 4.1 `ScheduledJobsPort` returns the jobs with schedule, state, last run and next run including a pending run after start; verify with unit tests over the fake `JobEngine`, including a job without planned runs.
- [ ] 4.2 API: `docs/openapi/spec/scheduling.yaml` with `listScheduledJobs` and `getScheduledJob`, root link `scheduledJobs`; regenerate the bundle and the frontend types; verify with `@WebMvcTest` for the content, 404 for an unknown job, and 403 and a missing root link for a user who is not a system administrator.
- [ ] 4.3 Frontend: "Správa aplikace" entry in the Administrace section from the root link and not in the bottom navigation, route `/application-management`; verify with tests of `useRootNavigation` and the scenarios of the `application-navigation` delta.
- [ ] 4.4 Frontend: `ApplicationManagementPage` with the "Naplánované úlohy" tab according to wireframe 1a, Czech names and descriptions of all eleven jobs in `labels.ts` (a job without texts shows its id), the schedule as the raw cron expression or "každých 15 min"; verify with Vitest tests for succeeded, failed with a message, not run yet, running, and a user without access.

## 5. Running a job on demand

- [ ] 5.1 `ScheduledJobsPort`: atomic change from `IDLE` to `WAITING` and a refusal otherwise with `/errors/job-already-running`; the next planned run does not change; verify with unit tests, including two simultaneous requests of which one is refused.
- [ ] 5.2 API: `runScheduledJob` with the template offered only in state `IDLE`; regenerate the bundle and the frontend types; verify with `@WebMvcTest` for 204, 403, 404, 409 and the template in each state.
- [ ] 5.3 Frontend: "Spustit nyní" with the confirmation and the already-running message (wireframes 2a, 2b), waiting state, reload after the action and every 2 seconds while a job is waiting or running; verify with Vitest tests, including that polling stops when all jobs are idle.

## 6. Integration checks

- [ ] 6.1 E2E scenario: a system administrator opens "Správa aplikace", runs a job and sees its successful last run; a club member does not see the entry; verify that the scenario passes against a running instance.
- [ ] 6.2 With the `time-travel` profile verify that moving the time by one day still finishes past events immediately, does not change the last run of any job, that the page shows real time, and that jobs still run after the reset.
- [ ] 6.3 Run the full backend and frontend test suites and verify that they pass.

## Workflow follow-up

- Code review of the whole branch before opening the PR, fixes in a follow-up commit.
- Archive the change after the merge.
