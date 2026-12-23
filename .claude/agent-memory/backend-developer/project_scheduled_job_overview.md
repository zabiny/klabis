---
name: scheduled-job-run-trigger
description: Why ScheduledJobExecutor gets a RunTrigger enum and what a new common web controller needs in test slices
metadata:
  type: project
---

`ScheduledJobExecutor.execute(jobId, RunTrigger)` (SCHEDULE / AFTER_START / BY_HAND): the pending run after start is cleared by the AFTER_START mark, not by comparing times.

**Why:** a planned cron run is not the run after start, and JobRunr may start a scheduled job up to a poll interval early.

**How to apply:** the pending-by-hand mark lives in `JobRunStates` next to the run after start; a new controller in `common` also needs its primary port in `CommonWebMvcMockitoBeans`, otherwise every slice test fails. Related: [[common-slice-test-infra]].
