## 0. Agent guidance first (D8)

Implementation subagents load these rules and skills, so they describe the target state before any code moves. Committed on its own, before section 1.

- [x] 0.1 ADRs in `docs/design-decisions.md`: ADR-016 gains "no time in infrastructure; category C real time is read in the application layer"; amend ADR-005 (sync adapters in `application.sync`, technology behind secondary ports, `@Application` precedent withdrawn); new ADR for D4–D7 and D10 (infrastructure = technology adapters only, one port call per trigger, port takes the viewer and returns a view, foreign-port implementations and data bootstraps in `application`, hexagonal classification enforced by ArchUnit)
- [x] 0.2 `.claude/rules/backend-code.md` (Application time section and a short "infrastructure layer" section) and `.claude/rules/backend-tests.md` (scheduler and listener logic is tested on the application service); both carry a transitional note: code listed in the frozen ArchUnit store predates the rule and is not a pattern to copy
- [x] 0.3 `backend-patterns`: `SKILL.md` (package tree: no `infrastructure/bootstrap`, `application.sync`, `application.bootstrap`), `references/rest-controller.md`, `domain-events.md`, `jdbc-adapter.md`, `testing-guide.md`, `aggregate-checklist.md`, `authorization.md` (access rules in application services), `field-security.md`, `synchronization-adapter.md` (D9); the `sync` paragraph in `backend/CLAUDE.md`
- [x] 0.4 `code-review` (new review criteria: no business logic, time or `@Application` in infrastructure; one port call per trigger; hexagonal classification) and `test-review/references/criteria.md` (where moved logic is tested)
- [x] 0.5 Review Claude memory files (`~/.claude/projects/<project>/memory/`, outside the repository) that mention the affected classes, packages or patterns; update or delete stale entries
- [x] 0.6 Grep `.claude/`, `docs/design-decisions.md` and `backend/CLAUDE.md` for guidance that contradicts the target (`infrastructure.bootstrap`, `infrastructure/bootstrap`, `@Application` sync adapters, `LocalDate.now(clock)` in controller examples, scheduler/listener logic examples); none remains

## 1. Guard rails (D7, D10)

- [x] 1.1 Move the six data bootstraps (`MembersDataBootstrap`, `EventsDataBootstrap`, `TrainingGroupDataBootstrap`, `MembershipFeeTypesDataBootstrap`, `EventTypeDataBootstrap`, `UsersDataBootstrap`) from `<module>.infrastructure.bootstrap` to `<module>.application.bootstrap` (package change only); run `ModuleStructureVerificationTest` and the bootstrap tests
- [x] 1.2 Annotate domain repository interfaces `@SecondaryPort`; add `package-info.java` stereotypes (`restapi`, `listeners`, `scheduler` → `@PrimaryAdapter`; `jdbc` → `@SecondaryAdapter`); `RelationshipSource` implementations → `@SecondaryAdapter`; `DefaultOrisClubMembers` → `@SecondaryAdapter` with `OrisClubMembers` moved to `members.application` as `@SecondaryPort`
- [x] 1.3 Add to `JMoleculesArchitectureTest`: every interface implemented (transitively) by a `@SecondaryAdapter` is a port; every class in `..infrastructure..` is classified as `@PrimaryAdapter` or `@SecondaryAdapter`
- [x] 1.4 Add the rule "`..application..` must not depend on `com.dpolach.api.orisclient..`" (frozen like the others)
- [x] 1.5 Add the time rule: `@PrimaryAdapter` / `@SecondaryAdapter` classes must not depend on `Clock` / `ApplicationClock` or call `java.time` `now(..)` (no exception list)
- [x] 1.6 Wrap `ensureHexagonal()` and the new rules in `FreezingArchRule`; commit the initial violation store (`src/test/resources/archunit_store`) and check that it lists the offenders from design Context; the tests are green

## 2. Schedulers without a date (D1, first because `tm-03` depends on it)

- [x] 2.1 events: `EventManagementPort.finishExpiredActiveEvents()` resolves today in the service; `EventCompletionScheduler` makes one call; move the scheduler test to the service with `@FixedApplicationClock`; drop the `completeExpiredEvents(LocalDate)` overload
- [x] 2.2 membershipfees: `FeeYearLifecyclePort.processCampaignEnd()` without a date; thin `FeeSelectionDeadlineScheduler`; adapt its tests
- [x] 2.3 members: `MemberAgeOutPort.processMembersComingOfAge()` without a date; thin `MinorAgeOutJob`; adapt its tests
- [x] 2.4 The frozen store loses the scheduler violations; run the affected module tests

## 3. Audit stamps (D2)

- [x] 3.1 `MemberRegistrationBlockMemento`: `blockedAt` becomes `@CreatedDate`, memento implements `Persistable` (new on insert); the adapter drops `Clock`; a repository test asserts `blockedAt` equals the pinned application time
- [x] 3.2 Yearly fee charge marker: introduce a memento inserted through `JdbcAggregateTemplate` with `@CreatedDate charged_at` and `Persistable`; keep the duplicate-key idempotence; the adapter drops `Clock`; a repository test asserts the stamp and the idempotence
- [x] 3.3 The frozen store loses both entries; run events and membershipfees repository tests

## 4. calendar (D1, D3, D5)

- [x] 4.1 Introduce one definition of the default calendar window (e.g. `CalendarWindow.currentMonth()`) with a unit test under `@FixedApplicationClock`
- [x] 4.2 `listCalendarItems` takes nullable bounds and the three section flags; the service resolves the window and the section set; the controller passes request values through
- [x] 4.3 The `collection`, root and next/prev link builders take the window from 4.1; existing WebMvc link assertions stay unchanged (URLs byte-identical)
- [x] 4.4 Move blank-description normalisation into `CalendarItem`
- [x] 4.5 `IcalFeedPort` resolves the schedule window and returns `generatedAt` (real time, category C) for `DTSTAMP`; move the `ApplicationClockArchitectureTest` category C entry from `IcalFeedController` to the service; `IcalFeedController` drops `Clock`
- [x] 4.6 The frozen store loses the calendar violations; run calendar tests

## 5. oris (D1, D4)

- [x] 5.1 New primary port in the oris module (e.g. `OrisEventImportQuery.listImportableEvents(regions)`) owning the region default, the today..+1 year window, dedup, subtraction of imported events and sorting; the service reaches ORIS through a `@SecondaryPort` (`OrisEventCatalog`) implemented in `oris.infrastructure.orisapi`, so `application` does not depend on the ORIS client; service test stubs the catalog, a separate adapter test covers the ORIS client mapping
- [x] 5.2 `OrisController` only maps the result; it no longer calls `OrisApiClient` or `Clock`; WebMvc tests unchanged apart from the mocked port
- [x] 5.3 The frozen store loses the oris violations; run oris tests

## 6. events (D1, D4, D5)

- [x] 6.1 `Event.isRollCallOpen()` without argument; `EventDetailsPostprocessor` drops `Clock`
- [x] 6.2 `EventFilter.deadlineWithin` becomes an absolute range resolved by the service that builds the filter; `EventRepositoryAdapter` drops `Clock`; repository test with explicit dates
- [x] 6.3 Dashboard upcoming-registrations link takes "today" from the application (same definition as the `listEvents` caller); `DashboardUpcomingRegistrationsLinkProcessor` drops `Clock`; link URL unchanged
- [x] 6.4 Move the shared-services summary into `EventManagementPort` (view carries the summary or null by the same rule)
- [x] 6.5 `listEvents` takes the `registeredBy=me` / `notRegisteredBy=me` flags and the caller; the service returns the empty page for a non-member; the controller keeps only parameter parsing
- [x] 6.6 Draft visibility (`DraftVisibility`, `includeDrafts`) is resolved by the service from `AuthorizationEvaluator`
- [x] 6.7 Transport and accommodation list ports enforce the offer flag themselves with the same exceptions; remove the controller pre-checks
- [x] 6.8 Registration list: the port takes the sort request and returns the sorted view (authorised `registrationTime` sort and silent fallback copied verbatim); move `RegistrationSortApplier` logic into the application; registration prefill (`newRegistration=true`) becomes `EventRegistrationPort.registrationDefaults(eventId, memberId)`; `getRegistration` not-found handled by the port
- [x] 6.9 Move the bodies of `OrisEventRegistrationDiscoveryJob` and `DisciplineDiscoveryJob` into application services behind their discovery ports; infrastructure keeps `@Scheduled` triggers; move their tests accordingly
- [x] 6.10 The frozen store loses the events violations; run events tests

## 7. members and legal guardians (D4, D5, D6)

- [x] 7.1 Member list filter (status default ACTIVE, non-manager forced to ACTIVE, `incomplete` ignored) moves into the application (`MemberFilter.forViewer(...)` or the port); keep the 400 for an unknown status in the controller
- [x] 7.2 Member detail becomes a view from the port (member, guardian group, live missing data, effective contact); list rows get their effective contact from the port. Deliberate D5 exception: the `MemberViewAccess` decision (`canReadField` on the response DTO for `birthNumber`) stays in the controller, because application code must not import restapi DTOs
- [x] 7.3 Move `MemberActivationContactVerifier` to `members.application`; the activation contact rule moves to `Member` with unit tests
- [x] 7.4 Move the `MemberDiscoveryJob` body into the application service behind `MemberDiscoveryPort`; keep the `@Scheduled` triggers
- [x] 7.5 `JdbcLoginNumberSequence` keeps only the sequence call; the `EXT` prefix and 9999 limit move to the domain
- [x] 7.6 Guardian groups: move `LegalGuardianCascadeAdapter` and `LegalGuardianGroupSuspensionBlockersAdapter` to the guardian-group `application` package; their filters become domain predicates; `GuardianListAccess` rule moves into the port
- [x] 7.7 Move `GroupParticipantsAdapter` to `members.application`; it reads through the groups' primary port instead of `common.groups` JDBC; `GroupMemberNameLookup` (implements `common.groups` `MemberNameLookup`, delegates to `Members`) moves to `members.application` too
- [x] 7.7a `BirthNumberAuditService` (listener writing `BirthNumberAuditLogJdbcRepository` directly, frozen by `ensureHexagonal()`): the audit write moves behind an application method with a secondary port; the listener makes one call
- [x] 7.8 The frozen store loses the members violations; run members tests

## 8. ORIS synchronisation split (D9)

- [x] 8.1 Disciplines: `DisciplineSynchronization` in `events.application.sync` with the local side and `DisciplineProjection`; `OrisDisciplineSource` port; ORIS reader in `infrastructure.orissync` holding `OrisApiClient`; move `DisciplineSyncAdapter` tests; projection hashes unchanged
- [x] 8.2 Events: `EventSynchronization` in `events.application.sync`; `OrisEventSource` implemented by `OrisEventDetailsReader`; base entry fee, organizer fallback and event-type resolution move to the application or domain side; projection hashes unchanged
- [x] 8.3 Event registrations: `EventRegistrationSynchronization` in `events.application.sync`; `OrisEventEntrySource` implemented over `OrisEventEntries` (cache stays in infrastructure); no `EventEntry` / `OrisClientProperties` in application; projection hashes unchanged
- [x] 8.4 Members: `MemberSynchronization` in `members.application.sync`; `OrisMemberSource` implemented over `DefaultOrisClubMembers`; ORIS DTO mapping (`MemberProjectionMapper` ORIS part, `PhoneNumberNormalizer`) stays in the reader; projection hashes unchanged
- [x] 8.5 Discovery services from 6.9 and 7.4 read ORIS only through the new source ports (7.4 seeded this with `OrisClubMembers.listMemberships()` / `OrisClubMembership`; 8.4 turns it into `OrisMemberSource` while `MemberSyncAdapter` keeps `listClubMembers()` until then; 6.9 seeded `OrisDisciplineSource` / `OrisEventEntrySource` in `events.application`, which 8.1/8.3 extend or move into `application.sync`)
- [ ] 8.6 Align ADR-005, `backend-patterns` `references/synchronization-adapter.md` and `backend/CLAUDE.md` (written in 0.1/0.3) with the class and port names chosen in 8.1–8.4
- [x] 8.6a Classify what stays in `*.infrastructure.orissync` (readers, properties, exceptions, sync listeners) so the classification store loses every orissync entry
- [x] 8.7 The frozen store loses the sync adapter and ORIS-client violations; run events, members and sync tests

## 9. groups (D1, D4, D5, D6)

- [ ] 9.1 `TrainingGroupPlacementPort.placeNewMember(...)` and `placeInitialTrainees(groupId)` own today, selection, idempotence and saves; both listeners make one call; module tests of both listeners stay green
- [ ] 9.2 Training group list visibility and the full/limited detail view come from the port with the viewer; age-this-year and outside-age-range are computed in the view with application time; `TrainingGroupController` drops `Clock`
- [ ] 9.3 `moveTargets` becomes a port method; `TrainingGroup.canRemoveTrainer()` replaces `trainers.size() > 1`
- [ ] 9.4 `FreeGroupManagementPort.cancelInvitationsOf(memberId)` replaces the logic in `MemberSuspendedListener`
- [ ] 9.5 Free group detail access and pending-invitation visibility move into the port view; `FreeGroup.canRemoveOwner()` replaces `owners.size() > 1`
- [ ] 9.6 Move the training and free group suspension-blocker adapters to their `application` packages; `isLastTrainer` / `isLastOwner` filters become domain predicates (7.6 already removed their restapi link dependency: `OwnedGroup` carries id and type, `MembersExceptionHandler` builds the link; only the move and the predicates remain)
- [ ] 9.6a `TrainingGroupRelationshipSource` calls `TaggingPort` (a primary port) from a `@SecondaryAdapter`, frozen by `ensureHexagonal()`; `TrainingGroupTagFollowerSource` (`@SecondaryAdapter` implementing `TagFollowerSource`) calls `TaggingPort` and `LegalGuardians` the same way; resolve both without changing the grants or followers (if it needs a design change for `RelationshipSource` placement, pause and ask)
- [ ] 9.7 The frozen store loses the groups violations; run groups tests

## 10. finance and membershipfees (D1, D5)

- [ ] 10.1 Deposit, charge and reverse commands carry a nullable `occurredAt`; the service defaults it to application today; `MemberAccountController` drops `Clock`
- [ ] 10.2 `ViewableAccounts` switcher rule and ordering move into a finance query port taking the acting user
- [ ] 10.3 `MemberFeeHistoryPort` resolves the active campaign year itself (same not-found exception)
- [ ] 10.4 `MembershipFeeType.findRule(...)` (or a port method) replaces the controller stream lookup
- [ ] 10.5 Payment rule shape validation moves into the domain factory (same exception); CZK currency default, rules-null meaning and `CampaignStatusFilter.ALL` default move into the application
- [ ] 10.5a `CreateAccountOnMemberRegistered` is a `@PrimaryAdapter` in `finance.application` saving through the repository: split into a listener in `finance.infrastructure.listeners` and one application method; `AccountOwnerRelationshipSource` calls `Members` (a primary port) from a `@SecondaryAdapter` — resolve as in 9.6a
- [ ] 10.6 The frozen store loses the finance and membershipfees violations; run finance and membershipfees tests

## 11. notifications (D4, D5)

- [ ] 11.1 Introduce `NotificationDeliveryService.deliver(notificationId, channel)` owning `DeliveryPolicy`, the guardian-copy re-check (`GuardianContacts`), the recipient address, rendering and sending; rendering goes through a secondary port implemented by `infrastructure.rendering`, sending through `EmailService` and `PushNotifications` as `@SecondaryPort`; the push device loop and forgetting gone endpoints move from `WebPushDelivery` into the service, the push transport sends to one device and reports the result; per-channel `try/catch` stays; service tests per channel and the minor/guardian cases
- [ ] 11.2 `EmailDeliveryListener` and `PushDeliveryListener` make one call to the service and touch no transport
- [ ] 11.3 `RegistrationsByOthersListener` delegates to one application call
- [ ] 11.4 Notification settings (devices, push availability, managed minors, preference rows) become a query view taking the user; preference change validation (duplicates, unknown types, defaults) moves into the preferences port; the test push message is built by an application method
- [ ] 11.5 Feed paging rules (size cap, forced newest-first, `unread` default, `hasUnread`) move into the feed port; per-item render skipping stays in the adapter
- [ ] 11.5a Classify `notifications.infrastructure.delivery`, `rendering`, `types` and the push/e-mail transport interfaces so the classification, port and hexagonal stores lose every notifications entry (shape decided in D4)
- [ ] 11.6 The frozen store loses the notifications violations; run notifications tests

## 12. sync and common (D3, D5)

- [ ] 12.1 `SynchronizationController.performedBy`: the history view returns the resolved username; the controller no longer calls `UserService`
- [ ] 12.2 `PasswordSetupTokenRepositoryAdapter` takes `now` from the caller; `PasswordSetupService.cleanupExpiredTokens()` reads real time (move the category C allow-list entry); `TokenCleanupJob` makes one call
- [ ] 12.3 Password confirmation check moves into `PasswordSetupService.completePasswordSetup` (same exception)
- [ ] 12.4 `TaggingPort.options(type, assignableOnly)` replaces the Java filter in `TagController`
- [ ] 12.4a `SyncHistoryQueryAdapter` implements `SyncHistoryQuery`, a `@PrimaryPort`: split into a primary port served by an application service and a secondary read port; `OrisClubKeySettings` implements unannotated `OrisClubKeyPort` / `OrisClubKeyAccessor`: classify them; `TokenCleanupJob` is classified `@PrimaryAdapter` in 12.2
- [ ] 12.5 The frozen violation store is empty; remove the `FreezingArchRule` wrapping, the store and the transitional notes from 0.2

## 13. Documentation and verification

- [ ] 13.1 Re-check the guidance from section 0 against the implemented code: class, port and method names in ADRs, rules and skill examples match what was built; fix any drift; remove the target-state names from `backend-patterns/scripts/check-refs.allow` and run `check-refs.sh`
- [ ] 13.2 Update `developer-manual-maintainer/references/scope.md` and `page-inventory.md` (paths of bootstraps and sync adapters); update the developer manual through the `developer-manual-maintainer` skill where it describes time, listener, bootstrap or synchronisation patterns
- [ ] 13.3 Final pass over Claude memory files for names that changed during implementation
- [ ] 13.4 Grep `.claude/`, `docs/` and `backend/CLAUDE.md` for old locations (`infrastructure.bootstrap`, `infrastructure/bootstrap`, `orissync.*SyncAdapter`, `DiscoveryJob` bodies, `LocalDate.now(clock)` in controller examples); no stale reference remains
- [ ] 13.5 Run the full backend test suite (final verification with `SKIP_OPTIMIZATIONS` + `--rerun-tasks`); every WebMvc test passes without assertion changes
- [ ] 13.6 Code review of the whole change against design D1–D10
