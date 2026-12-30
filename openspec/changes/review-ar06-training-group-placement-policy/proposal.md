## Why

The cross-group placement rules of training groups — *a member is a trainee of at most one training group* and *a trainer is never placed as a trainee of the group they train* — have no home. Each placement path re-implements them on its own:

- manual add (`TrainingGroupManagementService.addMemberToTrainingGroup`) asks the repository `findOne(withMemberIs)` and throws `MemberAlreadyInTrainingGroupException`;
- placement of a new member (`TrainingGroupPlacementService.placeNewMember`) loads all groups and runs `anyMatch(hasMember)`, then filters `!hasTrainer` and finally calls `assignEligibleMember`, which checks `hasTrainer || hasMember` again;
- placement of initial trainees (`placeInitialTrainees`) builds a set of all trainees of all groups by hand and filters `!hasTrainer` again;
- moving a trainee (`moveTrainingGroupMember`) does its own target checks in the service.

Separately, "Create Training Group" says the overlap error indicates *which existing group* conflicts; today's error does not name it.

The rules are shallow: callers must know them and repeat them, and the tests verify them through ~80 Mockito stubs of `TrainingGroupRepository` instead of through one interface. Commit 6833cec (PR #517) had to patch the same rule in a second place (`placeNewMember`) after it was found missing there.

## What Changes

- Introduce one deep in-process domain module, `TrainingGroups` (the club's set of training groups), built from all training groups. It owns the cross-group placement rules and every placement decision: *group of a trainee*, *place a new member by age*, *place initial trainees of a group*, *place by hand* (rejecting a member already placed elsewhere), *move between groups*.
- `TrainingGroupPlacementService` and the placement and move parts of `TrainingGroupManagementService` load `TrainingGroups` once, ask it, and save the groups it returns. Their own copies of the rules are deleted.
- Delete what becomes dead: `TrainingGroup.assignEligibleMember`, `traineesOfAnyTrainingGroup` and the checks in `addMemberToTrainingGroup` / `moveTrainingGroupMember`.
- The age-overlap rule stays a repository query, but returns the conflicting group: `OverlappingAgeRangeException` gets a `conflictingGroup` parameter and the Czech text names the group.
- Add a test-only `InMemoryTrainingGroupRepository` (the project already has `InMemoryLegalGuardianGroupRepository` and two hand-written `GroupsStub`s for this repository) and rewrite the service tests against it instead of Mockito stubs.
- The concurrency strategy stays as decided in `fix-training-group-placement-race`: `@Retryable` on the two listeners for same-group conflicts. The remaining cross-group race (two placements of one member into two different groups at the same moment) is accepted and documented on the new module.

**Fixes included:** the overlap error names the conflicting group, as "Create Training Group" already requires. Placement itself has no behaviour bug; the code already meets "Training Group Placement By Age" and "Manual Training Group Trainee Exclusivity" outside the rare cross-group race.

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/user-groups/spec.md` — unaffected. "Create Training Group", "Training Group Placement By Age", "Manual Training Group Trainee Exclusivity", "Moving A Trainee To Another Training Group" and "Training Group Member Management" describe exactly the rules the new module centralises; every scenario keeps its outcome, its error type (`MemberAlreadyInTrainingGroupException`, `OverlappingAgeRangeException`, `OwnerCannotBeMemberException`) and its notifications (`MemberPlacedInTrainingGroupEvent` with the same `PlacementKind`).

**Why no spec update is needed:** the rules move behind one interface; the API, forms, events and permissions stay the same. The only visible change, the group name in the overlap error, makes the code meet the existing scenario "User creates a training group with overlapping age range"; the spec text stays.

## Impact

- **Backend:** module `groups`, package `traininggroup` (`domain`, `application`). Listeners unchanged.
- **Frontend:** the `/errors/overlapping-age-range` text in `frontend/src/localization/labels.ts`.
- **Tests:** `TrainingGroupPlacementServiceTest`, `TrainingGroupManagementServiceTest` rewritten on an in-memory repository; placement rule tests move to a new `TrainingGroupsTest`; `assignEligibleMember` tests in `TrainingGroupTest` deleted; overlap-query tests in `TrainingGroupPersistenceTest` kept. Concurrency integration test unchanged.
- No change of the REST API, database schema, events or dependencies. One new message parameter on the overlap error.
