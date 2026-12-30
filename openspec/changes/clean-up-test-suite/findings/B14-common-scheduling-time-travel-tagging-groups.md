# B14: common: scheduling, time travel, tagging, groups

Line numbers are those of the reviewed version and may drift; the method name decides.

Paths below use `T/` = `backend/src/test/java/com/klabis/common/`, `M/` = `backend/src/main/java/com/klabis/common/`.

## B14-C1

- **test:** T/timetravel/infrastructure/restapi/TimeTravelRootLinkAbsenceTest.java#shouldNotCreateTimeTravelBean (l.30)
- **asserts:** Without the `time-travel` profile no `TimeTravel` bean exists.
- **problem:** Cannot fail. The class is a `@WebMvcTest` slice (`@CommonWebMvcTest`), which never loads `@Service` beans, and no `*WebMvcMockitoBeans` provides `TimeTravel`. The lookup returns null even if `@Profile("time-travel")` is removed from `TimeTravelService`. No other test checks that the service is profile-gated (`TimeTravelProfileWiringTest` registers only the snapshot and the startup guard).
- **target:** T/timetravel/infrastructure/jdbc/TimeTravelProfileWiringTest.java (l.19 runner, l.37 `withoutProfileNoSnapshotBeanExists`), or a sibling wiring test that registers `TimeTravelService` with `ApplicationContextRunner`
- **action:** rewrite (register `TimeTravelService` in the runner and assert without the profile that there is no `TimeTravel` bean; drop the slice method)
- **why:** M/timetravel/application/TimeTravelService.java:20-22 (`@Service @Profile("time-travel")`). The runner evaluates `@Profile` on user configuration for real, and without the profile the bean is skipped, so no collaborators are needed.

## B14-C2

- **test:** T/scheduling/infrastructure/restapi/ScheduledJobControllerTest.java#ListJobs.shouldRejectNonAdministrator (l.102), #GetJob.shouldRejectNonAdministrator (l.163), #RunJob.shouldRejectNonAdministrator (l.194); T/timetravel/infrastructure/restapi/TimeTravelControllerTest.java#Advance.shouldRejectNonAdministrator (l.158), #Reset.shouldRejectNonAdministrator (l.187); T/tagging/infrastructure/restapi/TagControllerTest.java#ListTags.shouldRejectUnauthenticated (l.83), #TagOptions.shouldRejectUnauthenticated (l.161), #AssignedTags.shouldRejectUnauthenticated (l.204)
- **asserts:** Each endpoint of a controller answers 403 to a non-administrator (scheduled jobs, time travel) or 401 without authentication (tags).
- **problem:** A per-endpoint security matrix written as separate methods. testing-guide.md asks for one `@ParameterizedTest` for "401 per endpoint" and "403 per required authority".
- **target:** The same three test classes, one parameterized method each
- **action:** rewrite (same requests and same `verifyNoInteractions` / `verify(never())` checks as parameter rows)
- **why:** Security filter chain and method security of each controller. The layer and inputs do not change.

## B14-C3

- **test:** T/groups/infrastructure/jdbc/GroupParticipantsJdbcSourceTest.java#freeGroup (l.37), #trainingGroup (l.48), #legalGuardianGroup (l.59), #unknownGroup (l.72)
- **asserts:** `GroupParticipantsSource.read` returns owner and member ids for each group type, and empty for an unknown id.
- **problem:** A secondary adapter tested with a mocked `GroupJdbcRepository` (l.32), which is an internal Spring Data interface and not a boundary. The test hands the adapter a memento built by `GroupMemento.from`, so the stored rows are never read back. testing-guide.md wants a `@DataJdbcTest` for persistence adapters.
- **target:** T/groups/infrastructure/jdbc/GroupsCoexistenceTest.java (already a `@DataJdbcTest` saving free, training and legal guardian groups), with `@Import(GroupParticipantsJdbcSource.class)`, or `GroupParticipantsJdbcSourceTest` converted to `@DataJdbcTest`
- **action:** move (keep all four cases, including the non-member guardian; save through the group repositories and read through the source)
- **why:** M/groups/infrastructure/jdbc/GroupParticipantsJdbcSource.java `read` calls `findById` and maps owners and memberships. With H2 the query and collection mapping run for real.

## B14-C4

- **test:** T/scheduling/application/ScheduledJobExecutorTest.java#hasNoLastRunBeforeTheJobRuns (l.70)
- **asserts:** A registered job that has not run is IDLE and has no last run.
- **problem:** Never calls the executor. It reads the defaults of the package-private `JobRunStates`, and the same behaviour is asserted through the primary port elsewhere.
- **target:** T/scheduling/application/ScheduledJobsServiceTest.java#listsJobs (l.74)
- **action:** remove (duplicate of `ScheduledJobsServiceTest#listsJobs`, which expects `JobState.IDLE` and a null last run for jobs that never ran)
- **why:** `ScheduledJobsService.overview` reads `runStates.state` and `runStates.lastRun`, so `listsJobs` exercises the same defaults.

## B14-C5

- **test:** T/groups/domain/GroupApplicationTimeTest.java#groupMembershipFactoryStampsJoinedAtFromApplicationClock (l.42); T/groups/domain/MemberGroupTest.java#AddMemberMethod.shouldSetJoinedAtTimestamp (l.352)
- **asserts:** A new membership gets `joinedAt` from the application clock.
- **problem:** Both are covered by a stronger test at the same level. The `isNotNull` check in `MemberGroupTest` is weaker than an exact pinned instant.
- **target:** T/groups/domain/GroupApplicationTimeTest.java#stampsJoinedAtFromApplicationClock (l.29)
- **action:** remove (duplicate of `GroupApplicationTimeTest#stampsJoinedAtFromApplicationClock`)
- **why:** M/groups/domain/MemberGroup.java:100 `addMember` calls `GroupMembership.of`, its only production caller in `common`, so the remaining test runs the factory with the same pinned clock.

## B14-C6

- **test:** T/groups/domain/MemberGroupTest.java#MemberQueryMethods.shouldReturnTrueForMember (l.416)
- **asserts:** `hasMember` is true after `addMember`.
- **problem:** Exact duplicate, with the same group, member and assertion.
- **target:** T/groups/domain/MemberGroupTest.java#AddMemberMethod.shouldAddNewMember (l.311)
- **action:** remove (duplicate of `shouldAddNewMember`)
- **why:** Both run `MemberGroup.addMember(MEMBER)` and `hasMember(MEMBER)`.

## B14-C7

- **test:** T/groups/domain/MemberGroupTest.java#CreateMethod.shouldRejectBlankName (l.78), #CreateMethod.shouldRejectNullName (l.85), #RenameMethod.shouldRejectBlankName (l.123), #RenameMethod.shouldRejectNullName (l.132), #AddOwnerMethod.shouldRejectNullMemberId (l.192), #RemoveOwnerMethod.shouldRejectNullMemberId (l.240), #AddMemberMethod.shouldRejectNullMemberId (l.343), #RemoveMemberMethod.shouldRejectNullMemberId (l.402)
- **asserts:** A blank or null name, or a null member id, is rejected with `IllegalArgumentException`.
- **problem:** Three matrices written as eight separate methods.
- **target:** T/groups/domain/MemberGroupTest.java
- **action:** rewrite (one `@ParameterizedTest` each for create names, rename names and null member id per operation)
- **why:** `Assert.hasText` / `Assert.notNull` in `MemberGroup`. The inputs do not change.

## B14-C8

- **test:** T/groups/domain/MemberGroupTest.java#GenericMemberIdType.shouldSupportOtherMemberIdType (l.468)
- **asserts:** `MemberGroup` works with a member id type other than `MemberId`.
- **problem:** Tests what the compiler guarantees for a generic class. A real non-`MemberId` group (`LegalGuardianGroup` over `UserId`) has its own domain test.
- **target:** backend/src/test/java/com/klabis/members/legalguardiangroup/domain/LegalGuardianGroupTest.java
- **action:** remove (no replacement: generic typing is compiler-checked)
- **why:** `MemberGroup<A, ID, M>` only uses `equals`/`hashCode` on `M`.

## B14-C9

- **test:** T/tagging/application/TaggingServiceTest.java#shouldReturnObjectsTaggedWithAny (l.138), #shouldListTags (l.166), #Assignment.shouldDetachAll (l.428)
- **asserts:** The service returns or forwards exactly what the repository method does.
- **problem:** Each tests a one-line delegation, and two of them only assert the mock's own stub. testing-guide.md says not to test one-line delegation.
- **target:** T/tagging/infrastructure/jdbc/TagRepositoryAdapterTest.java#shouldFindObjectIdsAttachedToAny (l.161), #shouldFilterAndOrderByName (l.92), #shouldReplaceReadAndDetachAttachments (l.121)
- **action:** remove (no replacement: one-line delegation, the query behaviour stays covered by the repository tests)
- **why:** M/tagging/application/TaggingService.java:82-84, 128-130, 134-136.
