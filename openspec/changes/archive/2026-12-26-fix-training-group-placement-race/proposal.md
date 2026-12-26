## Why

`MemberCreatedListener` and `InitialTraineesPlacementListener` run asynchronously and each saves the whole training group. When two of them touch the same group at once, one fails with `OptimisticLockingFailureException`. Its event would be delivered again only after a restart, but every environment uses an in-memory database, so the restart loses it. The member stays without a group and the trainers are not notified.

Every start with `example-data` logs about 15 such failures. According to the code, an ORIS import of several members or two registrations at almost the same time can hit it too (not reproduced).

## What Changes

- **Retry of the placement:** when the placement of a member or of the initial trainees fails on a concurrent change of the group, it is repeated in a new transaction with freshly loaded data. The number of attempts is limited and the delay between them is random. After the last attempt the failure is logged and the event stays incomplete, as today.
  - The retry must wrap the transaction; inside it the transaction is already marked for rollback.
  - Use the retry support shipped with Spring Framework 7 (`@Retryable`), without a new dependency.
- **Only members without a group are placed:** placement of a new member checks all training groups, not just the matching one. Otherwise a repeated or late delivery could put a member who was meanwhile placed by hand into a second group.
- **Documentation:** `backend/docs/EVENT-DRIVEN-ARCHITECTURE.md` and `docs/developerManual/08-modules.html` describe a 5-minute threshold for repeated delivery and a cleanup after 7 days, neither of which is configured; correct them.

Alternatives not chosen: a pessimistic lock (a new repository method and a second load of the groups) and a single-threaded executor (does not cover a collision with a user editing the group).

## No Behavior Change Justification

**Specs reviewed:**

- `openspec/specs/user-groups/spec.md` — unaffected. "Training Group Placement By Age" already requires that a registered member is placed by age, belongs to at most one training group and is never moved out of another one. "Create Training Group" and "Notifications About Training Group Placement" build on it. The change makes the code meet these requirements under concurrency.

**Why no spec update is needed:** no requirement or scenario is added, changed or removed. The API, forms and permissions stay the same.

## Impact

- **Backend:** module `groups` (`traininggroup`: both listeners and `TrainingGroupPlacementService`) and `@EnableResilientMethods` on the application.
- **Tests:** a new concurrent test of the placement. The current integration tests run listeners synchronously, so they cannot detect the race.
- No change of the API, the database schema or dependencies.
