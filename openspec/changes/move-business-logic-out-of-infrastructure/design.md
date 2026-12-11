## Context

The infrastructure audit was done on 2026-12-12 over about 360 classes. It found about 40 classes with application logic, in four kinds:

- **Time.** These classes read application time:
  - schedulers: `EventCompletionScheduler`, `FeeSelectionDeadlineScheduler`, `MinorAgeOutJob`;
  - training-group listeners: `MemberCreatedListener`, `InitialTraineesPlacementListener`;
  - controllers and link processors: `CalendarController` four times, `OrisController`, `TrainingGroupController`, `EventController` (roll-call link), `MemberAccountController` three times, `DashboardUpcomingRegistrationsLinkProcessor`, `IcalFeedController`;
  - repository adapters: `EventRepositoryAdapter` (deadline-within filter), `MemberRegistrationBlockRepositoryAdapter`, `YearlyFeeChargeMarkerRepositoryAdapter`.
  Real time (category C) is read in `IcalFeedController` (`DTSTAMP`) and `PasswordSetupTokenRepositoryAdapter`.
- **Orchestration.** These are transaction scripts living in infrastructure:
  - listeners: the two training-group listeners, `MemberSuspendedListener` (free groups), `EmailDeliveryListener`, `PushDeliveryListener`, `DeliveryPolicy`, `GuardianContacts`, `RegistrationsByOthersListener`;
  - jobs: `MemberDiscoveryJob`, `OrisEventRegistrationDiscoveryJob` and `DisciplineDiscoveryJob` (`@Application` classes), plus `TokenCleanupJob`;
  - `OrisController`, which calls `OrisApiClient` directly.
- **View assembly and access rules in controllers.** Each of these controllers decides access or assembles a view from several ports:
  - `MemberController`: list filter, detail;
  - `TrainingGroupController`: list visibility, full or limited view, age columns, move targets;
  - `FreeGroupController`: detail access, pending invitations;
  - `GuardianListAccess`;
  - `ViewableAccounts`: the finance account switcher;
  - `NotificationController`: settings, managed minors, preferences, feed, test push;
  - `EventRegistrationController`: list sorting, prefill;
  - `EventController`: shared-services summary, `registeredBy=me`, offer-flag checks, draft visibility;
  - `MemberFeeSummaryController`: active year;
  - `MembershipFeeTypeController`: rule lookup;
  - `MembershipFeesRequestMapper`: rule-shape validation, CZK default;
  - `PasswordSetupController`: confirmation check;
  - `TagController`: options filter;
  - `SynchronizationController`: user lookup.
- **Cross-module adapters holding rules:**
  - suspension blockers: training group, free group, guardian group;
  - `LegalGuardianCascadeAdapter`;
  - `MemberActivationContactVerifier`;
  - `GroupParticipantsAdapter`, which reads `common.groups` JDBC directly;
  - `JdbcLoginNumberSequence`, which holds the `EXT`/9999 rule.

The existing rules already point this way:
- `backend-patterns` `rest-controller.md` says a controller depends only on primary ports.
- ADR-001 says cross-module ports live in `application`.
- ADR-016 says domain objects read `ApplicationClock` and beans inject `Clock`.

PR #488 adds a `DateTimeProvider` over the application clock, so Spring Data JDBC audit fields already follow application time.

## Goals / Non-Goals

**Goals:**
- An infrastructure class adapts one technology and delegates. A listener, scheduler or job makes one primary-port call. A controller maps the request, makes the port call(s) of the operation, maps the response and builds HAL links.
- No adapter class in `..infrastructure..` obtains the current time, application or real. Data bootstraps (`@Application`) are the only infrastructure classes allowed to read it.
- Rules that live in infrastructure today get a test at the application or domain level.
- ArchUnit guards the mechanically checkable parts through the existing jMolecules hexagonal rules (a primary adapter never touches a secondary port such as a repository) plus a time rule. Classification is derived from annotations and `implements` relations, never from names.
- Behaviour stays identical: payloads, status codes, link URLs, error types, schedules.

**Non-Goals** (allowed in infrastructure, left as they are):
- `RelationshipSource` implementations. ADR-010 places them in infrastructure querying their own repositories, and ADR-013 makes `SelfRelationshipSource` the visible home of owner grants.
- `SynchronizationAdapter` implementations (`@Application`, ADR-005) and their anti-corruption mapping (`OrisEventDetailsReader`, `MemberSyncAdapter`).
- Read-side enrichment through other modules' query ports (`Members`, `LegalGuardians`) in controllers and mappers. This is the established pattern.
- The PATCH prefill + overlay pattern (`rest-controller.md`).
- Parsing and validating HTTP input: enum parse, sort whitelists, `Boolean` null to false for request flags, client IP, cache headers.
- Exception translation, including duplicate-key idempotence in adapters.
- SQL filter semantics of read models, and KISS in-Java filtering inside a repository adapter.
- Notification type mappers and rendering (ADR-014). Repository adapters publishing aggregate events on save or delete.
- HAL link visibility decided by an existing domain predicate or a primary-port query (`taggingPort.assignableTags`, `event.isSharedTransportEnabled()`).
- Declarative authorization (`@HasAuthority`, `@TargetId`).

## Decisions

### D1. Where "today" comes from

An application service injects `Clock` and decides the date. A domain object reads `ApplicationClock` (ADR-016). Infrastructure may call a method that uses application time internally, but it never obtains time itself.

- **Schedulers.** Port methods lose their date parameter: `finishExpiredActiveEvents()`, `processCampaignEnd()`, `processMembersComingOfAge()`. The package-private `completeExpiredEvents(LocalDate)` test overloads go away. Tests call the application service under `@FixedApplicationClock`. `tm-03` triggers the same date-less methods.
- **Domain conditions.** Use no-argument variants that read `ApplicationClock`. For example `Event.isRollCallOpen()` delegates to `isRollCallOpen(ApplicationClock.today())`. The parameterised variant stays for domain tests.
- **Default windows.** The calendar month, the ORIS "today..+1 year" window and the dashboard "upcoming from today" are defined once in the application or domain, for example `CalendarWindow.currentMonth()`. Controllers and link processors take the resolved dates from there, so **link URLs stay byte-identical**.
  - Rejected alternative: links without date parameters, with the endpoint defaulting them. That changes the HAL link URLs the frontend and specs see, so it would be a spec-driven change.
- **Query filters with relative periods.** `EventFilter.deadlineWithin` becomes an absolute range resolved by the service that builds the filter. The adapter keeps its SQL.
- **Defaults of commands.** `occurredAt`, `CampaignStatusFilter.ALL`, the CZK currency and the ORIS region are resolved in the application service. Commands carry `null` for "not given".

### D2. Stamps are audit fields

`blockedAt` (`MemberRegistrationBlockMemento`) and `charged_at` (yearly fee charge marker) become `@CreatedDate` fields, filled by the auditing `DateTimeProvider`. The aggregate or memento exposes them read-only.

- Both rows have a natural key set before insert, so the mementos implement `Persistable` with `isNew = true` on insert. Without that, auditing treats the row as existing and fills only `@LastModifiedDate`.
- The yearly fee charge marker moves from a plain `JdbcTemplate` insert to `JdbcAggregateTemplate.insert` of a memento, because auditing runs only through Spring Data.
- Duplicate-key idempotence stays in the adapters.
- Rejected alternative: the caller passes the `Instant` through the port. It works, but every caller would then have to remember to pass the stamp. The decision is that change and creation stamps fill automatically and are read-only in the model.

### D3. Real time (category C) leaves infrastructure too

- **iCal.** `IcalFeedPort` returns the feed together with `generatedAt`, and its application service stamps real time for `DTSTAMP`. The feed window also comes from the service (D1).
- **Password setup tokens.** `PasswordSetupTokenRepositoryAdapter` gets `now` from its caller (`findActive(now)`, `deleteExpiredTokens(now)`). `TokenCleanupJob` calls `PasswordSetupService.cleanupExpiredTokens()`.
- **Allow-list.** The entries in `ApplicationClockArchitectureTest` move from the infrastructure classes to these application classes. Category C stays on real time exactly as ADR-016 says. Only the layer that reads it changes.

### D4. One port call per trigger

Each listener, scheduler and job delegates to one primary-port method. That method owns the selection, the loop, per-item error isolation and the saves, all moved verbatim.

| Trigger | New or extended primary port |
|---|---|
| `MemberCreatedListener`, `InitialTraineesPlacementListener` | `TrainingGroupPlacementPort.placeNewMember(memberId, dateOfBirth)`, `placeInitialTrainees(groupId)` |
| `MemberSuspendedListener` (free groups) | `FreeGroupManagementPort.cancelInvitationsOf(memberId)` |
| `MemberDiscoveryJob`, `OrisEventRegistrationDiscoveryJob`, `DisciplineDiscoveryJob` | the existing discovery ports; the job bodies move to `application` services, and infrastructure keeps the `@Scheduled` triggers |
| `EmailDeliveryListener`, `PushDeliveryListener` (+ `DeliveryPolicy`, `GuardianContacts`) | `NotificationDeliveryService.prepare(notificationId, channel)` returns a ready message (recipient, rendered content) or nothing. The listener only sends it through the transport. |
| `RegistrationsByOthersListener` | an application handler method taking the event |
| `TokenCleanupJob` | `PasswordSetupService.cleanupExpiredTokens()` |

- **Transactions.** The listener keeps `@ApplicationModuleListener`, so the transaction boundary and the async/outbox semantics do not change. Per-item `try/catch` that isolates failures stays inside the service loop.
- **Annotations.** Triggers are `@PrimaryAdapter`, mostly via package-level annotation (D7). Today several are plain `@Component`/`@Service`, and `domain-events.md` already asks for `@PrimaryAdapter`.

### D5. The port takes the viewer and returns a view

When a controller assembles data from several ports or decides access in Java, the application port takes the acting user or member and returns a view record. Affected areas:
- member detail and list filter;
- training group list and detail;
- free group detail;
- guardian list;
- viewable finance accounts;
- notification settings and feed;
- event registration list (sort, including the authorised `registrationTime` sort and its silent fallback) and the registration prefill;
- the event shared-services summary.

How it works:
- The service asks `AuthorizationEvaluator`, which ADR-010 allows for application code, and throws **the same exception types**. Status codes and error types therefore do not change.
- The controller maps the view to the DTO and builds links.
- Inline rules become domain predicates: `TrainingGroup.canRemoveTrainer()`, `FreeGroup.canRemoveOwner()`, the password confirmation check in `PasswordSetupService`, `MembershipFeeType.findRule(...)`, payment rule shape validation in the domain factory.

Rejected alternative: keep the `*Access` helper classes in `restapi` and only tidy them. The rules would stay testable only through MockMvc, and services that need the same rule would duplicate it.

### D6. Implementations of another module's port move to `application`

Some classes implement a port declared by another module, yet adapt no technology: they only connect that port to their own module's core. These are:
- the suspension-blocker adapters (training group, free group, guardian group);
- `LegalGuardianCascadeAdapter`;
- `MemberActivationContactVerifier`;
- `GroupParticipantsAdapter`.

They move from `infrastructure` to `<module>.application`, as application services that implement the foreign port. A class in `infrastructure` that delegates to its own primary port would need `@Application` (D7). Moving them keeps infrastructure limited to technology.

While moving:
- The filters (`isLastTrainer/Owner/Guardian`, `hasMinors`) become domain predicates.
- The activation contact rule moves to `Member`.
- `GroupParticipantsAdapter` reads through the groups' primary port instead of `common.groups` JDBC.

`JdbcLoginNumberSequence` stays a JDBC adapter. It keeps only `nextval`; the `EXT` prefix and the 9999 limit move to the domain.

### D7. ArchUnit enforcement through the hexagonal stereotypes, not names

`JMoleculesArchitectureTest` already runs `JMoleculesArchitectureRules.ensureHexagonal()`. That rule says:
- a primary adapter may only access a primary port, an unqualified port or an adapter;
- a secondary adapter may only access a secondary port, an unqualified port or an adapter.

So "a listener must not use a repository" is already the rule. It does not fire today for two reasons:
- **Classification comes only from annotations.** jMolecules classifies a class only when the class, or its package, is (meta-)annotated with the stereotype. Implementing an annotated interface does not count.
- **Unclassified dependencies are skipped.** The rule uses `consideringOnlyDependenciesInLayers()`, so dependencies on unclassified classes are ignored.

Today 38 of 53 `*Repository` interfaces have no `@SecondaryPort`, and many triggers are plain `@Component`/`@Service`. `MemberCreatedListener` → `TrainingGroupRepository` therefore escapes.

**The change completes the classification and adds relation-based completeness rules**, in `JMoleculesArchitectureTest`:

1. **Ports from the `implements` relation.** Every interface that a `@SecondaryAdapter` class implements, directly or transitively, must be `@SecondaryPort` (or `@Port`). Domain repositories get `@SecondaryPort`. Spring Data `CrudRepository` interfaces inside `..infrastructure.jdbc..` are part of the adapter and stay unannotated.
2. **Every infrastructure class is an adapter.** Each class in `..infrastructure..` must be `@PrimaryAdapter`, `@SecondaryAdapter` or `@Application`, on the class or on its package via `package-info.java`. Package-level annotations do most of the work:
   - `restapi`, `listeners`, `scheduler` → `@PrimaryAdapter`;
   - `jdbc` → `@SecondaryAdapter`.
3. **Who is what.** jMolecules forbids a secondary adapter from accessing a primary port. A class that is both called from outside and calls its own primary port therefore cannot be `@SecondaryAdapter`. ADR-005 settled this for sync adapters with `@Application`.
   - `RelationshipSource` implementations use only their own repositories → `@SecondaryAdapter` (matches ADR-010).
   - `SynchronizationAdapter` implementations (`MemberSyncAdapter`, `OrisEventSyncAdapter`, `OrisEventRegistrationSyncAdapter`, `DisciplineSyncAdapter`) → stay `@Application` (ADR-005).
   - `BootstrapDataInitializer` implementations (`*DataBootstrap`, `OidcRegisteredClientsBootstrap`) use repositories and primary ports together → `@Application`, the same precedent.
   - Discovery jobs: their bodies move to application services (D4). The remaining `@Scheduled` triggers are `@PrimaryAdapter`.
   - `DefaultOrisClubMembers` wraps the ORIS client and the club key, so it is a pure technology adapter → `@SecondaryAdapter`. Its interface `OrisClubMembers` moves from `infrastructure.orissync` to `members.application` as `@SecondaryPort`; otherwise the discovery service would depend on infrastructure (`LayerArchitectureTest`).
   - Implementations of foreign ports leave infrastructure (D6).

   After the change, `@Application` in `..infrastructure..` means exactly two things: sync adapters and data bootstraps.
4. **No time in adapters.** Classes that are `@PrimaryAdapter` or `@SecondaryAdapter` must not depend on `java.time.Clock` or `com.klabis.common.ApplicationClock`, and must not call any `java.time` `now(..)`. No exception list is needed. Data bootstraps are `@Application` and the rule does not cover them, while sync adapters get their time from the engine and the domain.

With 1–3 in place, `ensureHexagonal()` itself reports every primary adapter that touches a repository. A separate repository rule is not needed.

**Rollout.** Classifying everything at once surfaces today's violations. The rules are therefore wrapped in ArchUnit `FreezingArchRule`: the current violations are recorded in the violation store (committed in `src/test/resources/archunit_store`), and only new ones fail. Each slice fixes its violations, and the store shrinks automatically. At the end of the change the store is empty and the freeze is removed.

Orchestration and view assembly cannot be checked mechanically. They are covered by the rules in `backend-code.md` and `backend-patterns`, and by code review.

### D8. Vertical slices per module

Work proceeds module by module: calendar → oris → events → members → groups → finance → membershipfees → notifications → sync/common. Each slice is one or more independently committable steps, and each step runs green:
1. Write the test at the new entry point (service or domain). Behaviour is copied, so the test passes against the moved code.
2. Move the logic.
3. Thin the adapter.
4. Let the frozen violation store shrink.

The existing WebMvc, module and cross-module tests stay unchanged as the regression net. Only tests that called removed overloads, or mocked ports whose signature changed, are adapted.

## Risks / Trade-offs

- **[A moved access rule throws a different exception, so a 403 becomes a 404 or the reverse]** → Exceptions move verbatim, and the existing `@WebMvcTest` cases for each endpoint stay unchanged. Any WebMvc test that has to change is a red flag and is reviewed as a behaviour change.
- **[A moved listener loop changes failure semantics, e.g. all-or-nothing instead of per item]** → Copy the `try/catch` and transaction boundaries as they are. `@KlabisModuleTest` covers each moved listener.
- **[Large scope conflicts with parallel work (`auta-*`, `tm-03`, `introduce-quartz-scheduler`)]** → Slices are per module and merged one by one. The schedulers are touched early, because `tm-03` depends on the date-less ports.
- **[More port methods and view records]** → Accepted. Each replaces Java code that already exists in a controller. There are no new abstractions beyond a port method and a record.
- **[A new class is left unclassified and escapes `ensureHexagonal()` again]** → Rule 2 makes classification mandatory in `..infrastructure..`. Rule 1 derives the port classification from `implements`, so a new repository implemented by a `@SecondaryAdapter` cannot stay unannotated.
- **[`FreezingArchRule` hides violations]** → The store is committed and reviewed with each slice. Task 11.5 requires it empty before the change is archived.
- **[Notifications delivery is the biggest single slice]** → It is its own slice (e-mail and push together, sharing one service), placed late so earlier slices settle the pattern.
