## 1. In-memory training group repository (test-only)

- [x] 1.1 Write `InMemoryTrainingGroupRepositoryTest` (test sources, `groups/traininggroup/application/`): save/findById/delete, `findAll` and `findOne` with `memberIs` / `trainerIs` filters, and `findOne` failing with `IllegalStateException` on more than one match (the real adapter's contract); verify it fails for the missing class.
- [x] 1.2 Implement `InMemoryTrainingGroupRepository` after `InMemoryLegalGuardianGroupRepository`; replace the private `GroupsStub`s in `TrainingGroupRelationshipSourceTest` and `TrainingGroupTagFollowerSourceTest` with it; verify all three tests pass.

## 2. Manual placement through `TrainingGroups`

- [x] 2.1 Write `TrainingGroupsTest` (domain, plain JUnit, no mocks) for `of`, `groupOfTrainee` and `placeByHand`: a trainee of no group is placed (MANUAL_ADD, actor carried), a trainee of another group is rejected with `MemberAlreadyInTrainingGroupException`, a trainer of another group is allowed, a trainer of the target is rejected with `OwnerCannotBeMemberException`, a trainee of the target is rejected with `MemberAlreadyInGroupException`, an unknown target gives `GroupNotFoundException`; verify it fails.
- [x] 2.2 Implement `TrainingGroups` with `of`, `groupOfTrainee` and `placeByHand` (Javadoc with the concurrency note of D1); add `TrainingGroupRepository.loadAll()`; move `MemberAlreadyInTrainingGroupException` to `domain` (update `TrainingGroupExceptionHandler` and `TrainingGroupErrorTypesTest` imports, the error type name stays); verify `TrainingGroupsTest` passes.
- [x] 2.3 Rewrite the `addMemberToTrainingGroup() — manual path` nested class of `TrainingGroupManagementServiceTest` on `InMemoryTrainingGroupRepository`, keeping only service concerns (the returned group is saved, the MANUAL_ADD event carries the actor); switch `addMemberToTrainingGroup` to `repository.save(repository.loadAll().placeByHand(..))` and delete its `findOne(withMemberIs)` block; verify the test, `TrainingGroupControllerTest` and `TrainingGroupPlacementIntegrationTest` pass.

## 3. New member placement

- [x] 3.1 Add failing `TrainingGroupsTest` cases for `placeNewMember`: placed by the age reached in today's year (REGISTRATION), skipped when a trainee of any group (late or repeated delivery), with overlapping ranges only the first matching group, never into a group the member trains (falls through to the next matching group), empty when no group matches.
- [x] 3.2 Implement `placeNewMember`; switch `TrainingGroupPlacementService.placeNewMember` to `loadAll().placeNewMember(..).ifPresent(save)`; delete `TrainingGroup.assignEligibleMember` and its `TrainingGroupTest` cases (`:201`, `:486-544`), and change its setup calls in `TrainingGroupPersistenceTest` to `addTrainee`; rewrite the new-member cases of `TrainingGroupPlacementServiceTest` on the in-memory repository (the clock year is used, only the returned group is saved, nothing saved when nobody is placed); verify all pass.

## 4. Initial trainees

- [x] 4.1 Add failing `TrainingGroupsTest` cases for `find` and `placeInitialTrainees`: candidates in no group are placed (GROUP_CREATION), members placed elsewhere and the group's trainer are skipped, a retry skips members already in this group (idempotent), empty when the group is gone or nobody is placed.
- [x] 4.2 Implement `find` and `placeInitialTrainees`; (`TrainingGroupPlacementConcurrencyIntegrationTest`'s second case moves its hook from `findById` to the `findAll` load, same race and outcome); switch `TrainingGroupPlacementService.placeInitialTrainees` to the two steps (`find` for the age range, candidates from `ActiveMembersByAgeProvider`, then `placeInitialTrainees`) with one `loadAll()` and no `findById`; delete `traineesOfAnyTrainingGroup` and both `hasTrainer` filters; finish rewriting `TrainingGroupPlacementServiceTest` (vanished group skipped and logged); verify it, `TrainingGroupCreationIntegrationTest` and `TrainingGroupPlacementConcurrencyIntegrationTest` pass (one `findAll` per placement, risk 3).

## 5. Move between groups

- [x] 5.1 Add failing `TrainingGroupsTest` cases for `move`: returns both groups with the member moved (the moved event as today), rejects the same group and a target that is not a training group with `IllegalArgumentException`, an unknown source with `GroupNotFoundException`, a member not in the source, and a trainer of the target with `OwnerCannotBeMemberException`.
- [x] 5.2 Implement `move` and the `Moved` record; switch `moveTrainingGroupMember` to `loadAll().move(..)` saving `from` and `to`; rewrite its `TrainingGroupManagementServiceTest` cases on the in-memory repository (both groups saved); verify they and `TrainingGroupMoveIntegrationTest` pass.

## 6. Age-range overlap, with the conflicting group named

- [x] 6.1 Add failing `TrainingGroupsTest` cases for `requireFreeAgeRange`: free range passes, an overlapping range throws `OverlappingAgeRangeException` naming the first conflicting group, touching ranges (`overlaps` bounds) as today, the edited group is excluded on update; add a `TrainingGroupErrorTypesTest` case that the error carries `conflictingGroup` next to `minAge` / `maxAge`; verify they fail.
- [x] 6.2 Implement `requireFreeAgeRange` and the `conflictingGroup` parameter; switch create/update in `TrainingGroupManagementService`; move its two overlap cases to `TrainingGroupsTest` and keep "create/update refused on overlap, nothing saved" on the in-memory repository; delete `validateNoOverlappingAgeRange`, `AgeRangeOverlap`, `TrainingGroupFilter.overlap` / `withOverlap`, `applyOverlapCriteria` with the overlap branch of `buildSimpleCriteriaQuery`, and the three overlap-query tests in `TrainingGroupPersistenceTest`; verify the backend tests of the `groups` module pass and `grep -rn "withOverlap\|AgeRangeOverlap" backend/src` finds nothing.
- [x] 6.3 Add failing cases to `frontend/src/localization/labels.test.ts` for `/errors/overlapping-age-range`: with `conflictingGroup` the text names the group („…se překrývá se skupinou ‚Žáci'."), without it the current fallbacks stay; implement in `labels.ts`; verify the frontend tests pass.

## 7. Documentation and integration

- [x] 7.1 Add "Trainee" and "Placement" from design.md to `GLOSSARY.md` under a new `### Groups` section.
- [x] 7.2 Run the full backend and frontend test suites; verify they pass and `grep -rn "hasTrainer" backend/src/main/java/com/klabis/groups/traininggroup/application` finds no placement filter.
- [ ] 7.3 Run code review over the whole branch and put its fixes into a follow-up commit.

## Workflow follow-up

- Archive the change after review.
