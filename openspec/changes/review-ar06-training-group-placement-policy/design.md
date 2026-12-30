## Context

### Current state

The `traininggroup` package of the `groups` module has one aggregate, `TrainingGroup`, which guards the rules *inside* one group (an owner is never a member, no duplicate member, at least one trainer — `MemberGroup.addMember` / `addOwner`). The rules that span *all* training groups have no module of their own:

| Rule (spec `user-groups`) | Where it is enforced today |
|---|---|
| A member is a trainee of at most one training group ("Training Group Placement By Age", "Manual Training Group Trainee Exclusivity") | three different ways, see below |
| Automatic placement skips the trainer of the group ("Trainer of the new group is not placed as its trainee") | `!group.hasTrainer(..)` filter in two service methods **and** inside `TrainingGroup.assignEligibleMember` |
| Age ranges of training groups do not overlap ("Create Training Group") | an SQL query: `exists(withOverlap(new AgeRangeOverlap(..)))` |

Each caller has to know these rules and re-implement them. The tests then verify them through Mockito stubs of `TrainingGroupRepository`, i.e. against the *implementation* of each caller, not against one interface.

### Evidence check

Verified on `main` at 52a2cd4:

- **One-group invariant, three implementations — holds.**
  - `TrainingGroupManagementService.addMemberToTrainingGroup` (`backend/src/main/java/com/klabis/groups/traininggroup/application/TrainingGroupManagementService.java:105-114`): `findOne(TrainingGroupFilter.all().withMemberIs(memberId))`, filter out the target group, throw `MemberAlreadyInTrainingGroupException`.
  - `TrainingGroupPlacementService.placeNewMember` (`.../application/TrainingGroupPlacementService.java:42-60`): `findAll(all())` and `anyMatch(group -> group.hasMember(memberId))`, then `filter(matchesByBirthYear && !hasTrainer)`, then `assignEligibleMember`, which re-checks `hasTrainer || hasMember` (`.../domain/TrainingGroup.java:140-145`).
  - `TrainingGroupPlacementService.placeInitialTrainees` (`:62-88`): `traineesOfAnyTrainingGroup()` (`:90-95`) flattens all groups' members into a `HashSet`, then filters `!alreadyPlaced.contains && !group.hasTrainer`. It loads the group twice (`findById` at `:64` and again inside `findAll` at `:91`).
- **`!group.hasTrainer` repeated — holds** (`:53`, `:78`; plus a third copy inside `assignEligibleMember`).
- **`@Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 10, delay = 20, jitter = 100)` on both listeners — holds** (`.../infrastructure/listeners/MemberCreatedListener.java`, `InitialTraineesPlacementListener.java`). It resolves conflicts on the *same* group only: the optimistic `version` lives on `groups.user_groups`, so two transactions saving *different* groups never conflict.
- **"overlap check is check-then-act" comment — holds** (`TrainingGroupPlacementService.java:51`); `validateNoOverlappingAgeRange` (`TrainingGroupManagementService.java:147-150`) is a plain `exists` query before save, so two overlapping groups created at the same moment are both accepted.
- **No database guard of the one-group invariant — holds.** `groups.user_group_members` has `PRIMARY KEY (user_group_id, member_id)` only (`backend/src/main/resources/db/migration/V001__initial_schema.sql:770-776`); it is shared by all group types and has no type column.
- **Consequence of a violated invariant (new finding):** `TrainingGroupRepositoryAdapter.findOne` throws `IllegalStateException` when a filter matches more than one group (`.../infrastructure/jdbc/TrainingGroupRepositoryAdapter.java:55-58`). A member in two training groups therefore breaks `findTrainingGroupOfMember` (member profile) and `addMemberToTrainingGroup` for that member.
- **Test sizes — roughly holds.** `TrainingGroupPlacementServiceTest` has 24 `when(`/`verify(` calls (284 lines), `TrainingGroupManagementServiceTest` 55 (440 lines). The concurrency test is `TrainingGroupPlacementConcurrencyIntegrationTest` (291 lines); it spies `TrainingGroupRepository.findAll` to make loads collide (`collideFirstLoads`).
- **Archived design — does not exist.** `openspec/changes/archive/2026-12-26-fix-training-group-placement-race/` has only `proposal.md` and `tasks.md`. Its decisions (recorded in the proposal) are taken as given here: retry around the transaction with Spring `@Retryable` (ADR-022); a pessimistic lock and a single-threaded executor were rejected.
- **Existing in-memory fakes — hold.** `backend/src/test/java/com/klabis/members/legalguardiangroup/application/InMemoryLegalGuardianGroupRepository.java` is the project precedent; `TrainingGroupRelationshipSourceTest` and `TrainingGroupTagFollowerSourceTest` each hand-write a private `GroupsStub implements TrainingGroupRepository`.
- **Spec/code mismatch (new finding, folded in — decision 4):** "Create Training Group / overlapping age range" says the error indicates *which existing group* conflicts; `AgeRange.OverlappingAgeRangeException` carries only the refused range and the Czech text (`frontend/src/localization/labels.ts:401-407`) says "…se překrývá s jinou tréninkovou skupinou."

## Goals / Non-Goals

**Goals:**

- One deep module owns every rule that spans training groups and every placement decision; the application services only load, call and save.
- Deletion of the duplicated checks and of `assignEligibleMember`.
- Every placement path — new member, initial trainees, by hand, move — goes through the one module.
- The age-overlap rule leaves infrastructure (SQL criteria) for the same module; the overlap query, its filter field and its value object are deleted.
- The overlap error names the conflicting group, as "Create Training Group" requires.
- Tests of the rules at the new module's interface, as plain unit tests without mocks; service tests on an in-memory repository adapter instead of Mockito stubs.
- The concurrency guarantee is stated in one place (the new module's Javadoc), including what it does *not* cover.

**Non-Goals:**

- Changing the concurrency strategy of `fix-training-group-placement-race` (listener retry stays as is). The cross-group race is accepted (decision 1).
- Trainer management, tags, the view/read side (`TrainingGroupViewService`, `findTrainingGroupOfMember`), REST layer, notifications.
- Performance: loading all training groups (7 in the bootstrap data, a handful in reality) per placement is fine at the expected load.

## Decisions

### D1 — Recommended: `TrainingGroups`, the club's set of training groups, as a domain module

A small domain class in `com.klabis.groups.traininggroup.domain`, built from *all* training groups inside the current transaction. It is not an aggregate and is never saved; it decides, mutates the affected `TrainingGroup` aggregate(s), and returns what the caller must save. It holds every rule that spans training groups: placement and age-range overlap (decision 3).

```java
package com.klabis.groups.traininggroup.domain;

/**
 * All training groups of the club, loaded together in one transaction. Owns the placement rules that span
 * groups: a member is a trainee of at most one training group, automatic placement never places a trainer
 * into the group they train, and age ranges do not overlap. Every placement path goes through it: new member,
 * initial trainees, by hand, move.
 *
 * Concurrency: the rules hold against the groups as loaded. Two transactions changing the SAME group
 * conflict on its version (the listeners retry). Two transactions changing DIFFERENT groups do not
 * conflict, so a member placed into two groups at the very same moment, or two overlapping groups created at
 * the very same moment, are not prevented.
 * Accepted at the club's load (design, decision 1).
 */
public final class TrainingGroups {

    public static TrainingGroups of(Collection<TrainingGroup> allTrainingGroups);

    /** Empty when the member is a trainee of no training group. */
    public Optional<TrainingGroup> groupOfTrainee(MemberId member);

    /**
     * Places a newly registered member by the age they reach in today's year (PlacementKind.REGISTRATION).
     * Returns the group to save; empty when the member is a trainee already (late or repeated delivery),
     * or no group matches. With overlapping ranges only the first matching group not trained by the member
     * is used.
     */
    public Optional<TrainingGroup> placeNewMember(MemberId member, LocalDate dateOfBirth, LocalDate today);

    /**
     * Places those candidates who are a trainee of no training group and do not train the group
     * (PlacementKind.GROUP_CREATION). Returns the group to save; empty when the group no longer exists or
     * nobody is placed. Idempotent: a retry finds the earlier placements and skips them.
     */
    public Optional<TrainingGroup> placeInitialTrainees(TrainingGroupId group, Collection<MemberId> candidates);

    /**
     * Manual placement (PlacementKind.MANUAL_ADD). Returns the group to save.
     * @throws GroupNotFoundException               the target is not a training group
     * @throws MemberAlreadyInTrainingGroupException the member is a trainee of another training group
     * @throws OwnerCannotBeMemberException          the member trains the target group (from the aggregate)
     * @throws MemberAlreadyInGroupException         the member is a trainee of the target already (from the aggregate)
     */
    public TrainingGroup placeByHand(TrainingGroupId target, MemberId member, UserId actor);

    /**
     * Moves a trainee from one training group to another (MemberMovedBetweenTrainingGroupsEvent, as today).
     * Returns both groups to save.
     * @throws IllegalArgumentException      the target is the source, or the target is not a training group
     * @throws GroupNotFoundException         the source is not a training group
     * @throws MemberNotInGroupException      the member is not a trainee of the source (from the aggregate)
     * @throws OwnerCannotBeMemberException   the member trains the target group (from the aggregate)
     */
    public Moved move(TrainingGroupId from, MemberId member, TrainingGroupId to, UserId actor);

    public record Moved(TrainingGroup from, TrainingGroup to) {}

    /**
     * @throws AgeRange.OverlappingAgeRangeException the range overlaps a group other than {@code editedGroup};
     *         the exception names the first conflicting group
     */
    public void requireFreeAgeRange(AgeRange range, @Nullable TrainingGroupId editedGroup);
}
```

Loading is one line, offered by the repository so no caller rebuilds it:

```java
public interface TrainingGroupRepository {
    // ...existing methods...
    default TrainingGroups loadAll() { return TrainingGroups.of(findAll(TrainingGroupFilter.all())); }
}
```

**Callers after the change** (each method stays `@Transactional` / listener-driven as today):

```java
// TrainingGroupPlacementService
public void placeNewMember(MemberId memberId, LocalDate dateOfBirth) {
    repository.loadAll().placeNewMember(memberId, dateOfBirth, LocalDate.now(clock)).ifPresent(repository::save);
}
public void placeInitialTrainees(TrainingGroupId groupId) {
    TrainingGroups groups = repository.loadAll();
    groups.find(groupId)... // birth years for the candidate query, logged skip when gone
    groups.placeInitialTrainees(groupId, candidates).ifPresent(repository::save);
}

// TrainingGroupManagementService
addMemberToTrainingGroup -> repository.save(repository.loadAll().placeByHand(id, memberId, actor));
moveTrainingGroupMember  -> Moved moved = repository.loadAll().move(id, memberId, targetGroupId, actor);
                            repository.save(moved.from()); repository.save(moved.to());
createTrainingGroup      -> repository.loadAll().requireFreeAgeRange(command.ageRange(), null);
updateTrainingGroup      -> repository.loadAll().requireFreeAgeRange(command.ageRange(), id);
```

`requireFreeAgeRange` uses `AgeRange.overlaps` over the loaded groups. `OverlappingAgeRangeException` gets a `conflictingGroup` message parameter (the first conflicting group's name) next to `minAge` / `maxAge`. The Czech text in `frontend/src/localization/labels.ts` (`/errors/overlapping-age-range`) names it: „Věkové rozmezí 7–10 se překrývá se skupinou ‚Žáci'." The fallback without parameters stays. This aligns the code with "Create Training Group / User creates a training group with overlapping age range" ("displays an error indicating which existing group has a conflicting age range"), so the change stays spec-free.

(`placeInitialTrainees` needs the group's age range before asking `ActiveMembersByAgeProvider` for candidates; `TrainingGroups` offers `Optional<TrainingGroup> find(TrainingGroupId)` for that, which also removes today's double load of the group.)

**What moves behind the seam:** the "already a trainee anywhere" check (three copies), the "skip own trainer" filter (three copies), the choice among overlapping groups, the move's target checks, the overlap rule, the `PlacementKind` per path.

**Deletion test — what disappears:**

- `TrainingGroupPlacementService.traineesOfAnyTrainingGroup`, the `anyMatch` block and both `hasTrainer` filters.
- `TrainingGroupManagementService.validateNoOverlappingAgeRange`, the `findOne(withMemberIs)` block in `addMemberToTrainingGroup`, and the body of `moveTrainingGroupMember` (target checks, two loads).
- `TrainingGroup.assignEligibleMember` (its skip logic is now `TrainingGroups`'), leaving `addTrainee` / `addMovedTrainee` as the aggregate's only placement methods.
- `AgeRangeOverlap`, `TrainingGroupFilter.overlap` / `withOverlap`, `TrainingGroupRepositoryAdapter.applyOverlapCriteria` and the overlap branch of `buildSimpleCriteriaQuery`.
- `MemberAlreadyInTrainingGroupException` moves from `application` to `domain` (its `/errors/...` name and parameters stay; `TrainingGroupExceptionHandler` updates the import).

If `TrainingGroups` were deleted again, the rules would re-appear in every caller — the module earns its keep.

**Dependency category:** in-process. `TrainingGroups` is pure domain logic over already loaded aggregates — no I/O, no mocks needed. The repository behind `loadAll()` is local-substitutable: H2 in production and integration tests, a new `InMemoryTrainingGroupRepository` (test sources, following `InMemoryLegalGuardianGroupRepository`) in service unit tests. It supports `memberIs` / `trainerIs` filters and keeps the real adapter's `findOne` contract (fail on more than one match).

**ADR fit:** ADR-020 is untouched (no new child entities or references; members stay referenced by `MemberId`). ADR-022 is kept: retry stays Spring `@Retryable` on the listeners, outside the transaction. ADR-017 is kept: the overlap rule leaves infrastructure (SQL criteria) for the domain, where business rules belong.

### D2 — Concurrency: keep same-group retry, document the cross-group gap

Chosen (decision 1), because it is the simplest and matches the load: cross-group collisions need an administrator adding a member by hand within milliseconds of that member's registration, or two administrators adding the same member to two groups at once. (Two overlapping groups created at once are the same kind of race: the overlap check runs over the groups as loaded; it is just as unlikely and accepted the same way.) With 200–300 users and a handful of training-group administrators this is very unlikely. The trade-off is stated on `TrainingGroups`' Javadoc; the consequence of a hit is the `findOne` `IllegalStateException` noted above, fixed by removing the member from one group by hand.

## Alternatives considered

### A1 — A repository-backed domain service (`TrainingGroupPlacementPolicy` that queries)

Same entry points as D1, but the policy takes `TrainingGroupRepository` and runs targeted queries (`findOne(withMemberIs)`, `exists(withOverlap)`) instead of working over loaded groups.

Rejected: the seam stays on the repository, so the rule tests still need a repository double for every rule, and the overlap query, its filter field and its value object survive. It saves loading all groups, which does not matter at the expected load.

### A2 — Merge the placement entry points into one application service, without a domain module

Move `addMemberToTrainingGroup` next to `placeNewMember` / `placeInitialTrainees` in `TrainingGroupPlacementService` and share one private `isTraineeAnywhere(..)` helper.

Rejected as the main option, kept as the cheap fallback: it fixes locality (one file) but not depth — the rules remain private helpers testable only through mocked or faked repository calls, and the overlap rule stays a query. If the user wants the smallest possible change, this is it (about half the deletions, no new class).

### A3 — Close the cross-group race in the database (concurrency alternative to D2)

A uniqueness guard for trainees of training groups, e.g. a table `groups.training_group_trainees (member_id PRIMARY KEY, user_group_id)` written by the training-group adapter, or a type column on `user_group_members` with a unique index on `(member_id)` for training groups. A concurrent second placement then fails with `DuplicateKeyException`; adding it to the listeners' `@Retryable` makes the retry see the first placement and skip. A manual add would surface as a conflict error.

Rejected (decision 1): a schema change on a table shared by all group types (H2 has no partial index), more adapter code, a second write model of membership — for a race that the club is unlikely to hit. The archived change already rejected a pessimistic lock.

## Testing

Replace, don't layer:

- **New `TrainingGroupsTest`** (domain, plain JUnit, no mocks) — the rule tests at the module's interface: new member placed by age / skipped when a trainee elsewhere / only one of overlapping groups / never into a group they train; initial trainees skip members placed elsewhere, the trainer, and members already in this group (retry); manual placement rejects a trainee of another group, allows a trainer of another group, rejects a trainer of this group; move rejects the same group, a non-training target, a member not in the source, and the target's trainer, and returns both groups; free age range with and without the edited group, touching ranges, and the error naming the first conflicting group; `groupOfTrainee`.
- **`TrainingGroupPlacementServiceTest`** (`backend/src/test/java/com/klabis/groups/traininggroup/application/`) — shrinks from 13 Mockito tests to ~4 on `InMemoryTrainingGroupRepository`: clock year is used, only the returned group is saved, nothing is saved when nobody is placed, a vanished group is skipped.
- **`TrainingGroupManagementServiceTest`** — the `addMemberToTrainingGroup() — manual path` cases 7.1–7.4, the move rule cases and the two overlap cases move to `TrainingGroupsTest`; what remains (tagging on create/rename/delete, MANUAL_ADD event carries the actor, both moved groups saved, create/update refused on overlap without saving) runs on the in-memory repository instead of ~55 stubs.
- **`TrainingGroupErrorTypesTest`** — the overlap error carries `conflictingGroup`.
- **Frontend** — a `labels.ts` test (or the existing error-text test) for the new wording with and without the parameter.
- **`TrainingGroupTest`** (`.../domain/`) — the `assignEligibleMember` tests (`:201`, `:486-544`) are deleted; their "skips trainer / idempotent" cases are covered by `TrainingGroupsTest`.
- **`TrainingGroupPersistenceTest`** (`.../infrastructure/jdbc/`) — the three overlap-query tests (`:240-265`) are deleted with the query; `assignEligibleMember` calls in setup become `addTrainee`.
- **`TrainingGroupRelationshipSourceTest`, `TrainingGroupTagFollowerSourceTest`** — their private `GroupsStub`s are replaced by the shared in-memory repository (optional, same slice as the fake).
- **`TrainingGroupPlacementConcurrencyIntegrationTest`** — unchanged; it still passes because each placement still loads through `findAll(all())` exactly once (it no longer loads the group a second time via `findById`). The integration tests `TrainingGroupPlacementIntegrationTest`, `TrainingGroupCreationIntegrationTest`, `TrainingGroupMoveIntegrationTest` and `TrainingGroupControllerTest` stay as the end-to-end safety net.

## Migration / slicing

Each phase compiles, passes the tests and is committable on its own:

1. **In-memory repository.** Add `InMemoryTrainingGroupRepository`; replace the two `GroupsStub`s. Test-only.
2. **Manual placement.** Add `TrainingGroups` with `of`, `groupOfTrainee`, `placeByHand`; add `loadAll()`; move `MemberAlreadyInTrainingGroupException` to `domain`; switch `addMemberToTrainingGroup`; move its tests to `TrainingGroupsTest`, rewrite the rest of that nested class on the fake.
3. **New member placement.** Add `placeNewMember`; switch `TrainingGroupPlacementService.placeNewMember`; delete `assignEligibleMember` and its tests.
4. **Initial trainees.** Add `find` and `placeInitialTrainees`; switch the service; delete `traineesOfAnyTrainingGroup`; finish rewriting `TrainingGroupPlacementServiceTest`.
5. **Move.** Add `move` and `Moved`; switch `moveTrainingGroupMember`; move its rule tests to `TrainingGroupsTest`.
6. **Age-range overlap.** Add `requireFreeAgeRange`; `conflictingGroup` parameter on `OverlappingAgeRangeException`; Czech text in `labels.ts`; switch create/update; delete `AgeRangeOverlap`, the filter field, the SQL criteria and the persistence tests.

## Risks / Trade-offs

- [Cross-group race stays open] → documented on the module (decision 1); A3 rejected.
- [Manual add, move and the overlap check now load all groups instead of one or two targeted queries] → a handful of groups with a few hundred trainees in total; negligible.
- [`move` only passes the call to two aggregates plus two target checks — a shallow method] → accepted (decision 2): every placement path goes through one module, so a reader finds all placement in one place.
- [The overlap error now shows a group name] → the frontend text changes in one place; the fallback without parameters stays for older responses.
- [The concurrency test depends on the number of `findAll` calls] → kept at one per placement; check it in phase 4.
- [Exception moves package] → only an import changes; the error type name and HTTP mapping stay.

### Decisions taken with the user (2026-12-30)

1. **Cross-group race:** accept it and document it on `TrainingGroups` (D2). A3 (database guard) rejected.
2. **Move:** `moveTrainingGroupMember` goes through `TrainingGroups.move(..)`, so every placement path uses the one module.
3. **Overlap rule:** moves into `TrainingGroups.requireFreeAgeRange` (revised later the same day; first answered "placement only"). The overlap query, `AgeRangeOverlap` and the filter field are deleted.
4. **Overlap error names the conflicting group:** folded in (phase 6). It aligns with the existing spec, so the change stays spec-free.
5. **Name:** `TrainingGroups`.
6. **Initial trainees:** keep the two steps (`find(groupId)` for the age range, then `placeInitialTrainees(groupId, candidates)`); no callback in the domain interface.

### Open questions for the user

None open.

## Proposed glossary terms

Proposal only — `GLOSSARY.md` is not edited by this change.

- **Trainee** (svěřenec): a member of a training group who is trained there; a member is a trainee of at most one training group. The group's trainers are never its trainees. _Avoid_: member of a training group (ambiguous with club member), student.
- **Placement** (zařazení): making a member a trainee of a training group — by age when the member registers or a group is created, by hand, or by moving them from another group. Placement never takes a member out of another group except by a move. All placement goes through `TrainingGroups`. _Avoid_: assignment, auto-assign, enrolment.

## Relationships

- **review-ar05-sync-failure-policy** — no code overlap. Both deal with retry policy; this change keeps ADR-022's `@Retryable` on the listeners as is, so it does not conflict whatever ar05 decides for `sync`.
- **review-ar09-notification-type-wiring** — touches the consumers of `MemberPlacedInTrainingGroupEvent` / `MemberMovedBetweenTrainingGroupsEvent`; this change keeps both events and their `PlacementKind` values unchanged, so the two are independent.
- **review-ar04-event-acting-capacity** — reads training-group trainership for "may act for others"; it uses the trainer side (`withTrainerIs`), which this change does not touch. Independent.
- Other siblings (ar01, ar02, ar03, ar07, ar08) are in other modules or the frontend; no dependency or conflict. The overlap-error wording touches `frontend/src/localization/labels.ts`; ar03 adds `localization/formErrors.ts` and does not change the error-type texts, so the two do not conflict.
