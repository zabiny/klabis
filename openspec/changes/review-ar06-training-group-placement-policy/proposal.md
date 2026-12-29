## Why

The cross-group rules of training groups — *a member is a trainee of at most one training group*, *a trainer is never a trainee of the group they train* and *age ranges of training groups do not overlap* — have no home. Each placement path re-implements them on its own:

- manual add (`TrainingGroupManagementService.addMemberToTrainingGroup`) asks the repository `findOne(withMemberIs)` and throws `MemberAlreadyInTrainingGroupException`;
- placement of a new member (`TrainingGroupPlacementService.placeNewMember`) loads all groups and runs `anyMatch(hasMember)`, then filters `!hasTrainer` and finally calls `assignEligibleMember`, which checks `hasTrainer || hasMember` again;
- placement of initial trainees (`placeInitialTrainees`) builds a set of all trainees of all groups by hand and filters `!hasTrainer` again;
- the overlap rule is a repository query (`exists(withOverlap(AgeRangeOverlap))`) with its own filter field, value object and SQL criteria.

The rules are shallow: callers must know them and repeat them, and the tests verify them through ~80 Mockito stubs of `TrainingGroupRepository` instead of through one interface. Commit 6833cec (PR #517) had to patch the same rule in a second place (`placeNewMember`) after it was found missing there.

## What Changes

- Introduce one deep in-process domain module, `TrainingGroups` (the club's set of training groups), built from all training groups. It owns the cross-group rules and the placement decisions: *group of a trainee*, *place a new member by age*, *place initial trainees of a group*, *place by hand* (rejecting a member already placed elsewhere), *check that an age range is free*.
- `TrainingGroupPlacementService` and the placement/overlap parts of `TrainingGroupManagementService` load `TrainingGroups` once, ask it, and save the groups it returns. Their own copies of the rules are deleted.
- Delete what becomes dead: `TrainingGroup.assignEligibleMember`, `traineesOfAnyTrainingGroup`, `validateNoOverlappingAgeRange`, `AgeRangeOverlap`, the `overlap` field of `TrainingGroupFilter` and its SQL criteria in `TrainingGroupRepositoryAdapter`.
- Add a test-only `InMemoryTrainingGroupRepository` (the project already has `InMemoryLegalGuardianGroupRepository` and two hand-written `GroupsStub`s for this repository) and rewrite the service tests against it instead of Mockito stubs.
- The concurrency strategy stays as decided in `fix-training-group-placement-race`: `@Retryable` on the two listeners for same-group conflicts. The remaining cross-group race (two placements of one member into two different groups at the same moment, or two overlapping groups created at once) is documented on the new module and left open as a question for the user (see design.md, Q1).

**Fixes included:** none. The review evidence contains no behaviour bug for this candidate; the code already meets "Training Group Placement By Age" and "Manual Training Group Trainee Exclusivity" outside the rare cross-group race.

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/user-groups/spec.md` — unaffected. "Create Training Group", "Training Group Placement By Age", "Manual Training Group Trainee Exclusivity", "Moving A Trainee To Another Training Group" and "Training Group Member Management" describe exactly the rules the new module centralises; every scenario keeps its outcome, its error type (`MemberAlreadyInTrainingGroupException`, `OverlappingAgeRangeException`, `OwnerCannotBeMemberException`) and its notifications (`MemberPlacedInTrainingGroupEvent` with the same `PlacementKind`).

**Why no spec update is needed:** the rules move behind one interface; the API, forms, error responses, events and permissions stay the same. The overlap check moves from an SQL query to an in-memory check over the same rows inside the same transaction.

## Impact

- **Backend:** module `groups`, package `traininggroup` (`domain`, `application`, `infrastructure.jdbc`). Listeners unchanged.
- **Tests:** `TrainingGroupPlacementServiceTest`, `TrainingGroupManagementServiceTest` rewritten on an in-memory repository; placement rule tests move to a new `TrainingGroupsTest`; overlap-query tests in `TrainingGroupPersistenceTest` and `assignEligibleMember` tests in `TrainingGroupTest` deleted. Concurrency integration test unchanged.
- No change of the REST API, database schema, events or dependencies.
