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
- No class in `..infrastructure..` obtains the current time, application or real. There is no exception.
- `SynchronizationAdapter` implementations are split: the local side is application logic, the ORIS side is a technology adapter (D9).
- Rules that live in infrastructure today get a test at the application or domain level.
- ArchUnit guards the mechanically checkable parts through the existing jMolecules hexagonal rules (a primary adapter never touches a secondary port such as a repository) plus a time rule. Classification is derived from annotations and `implements` relations, never from names.
- Behaviour stays identical: payloads, status codes, link URLs, error types, schedules.

**Non-Goals** (allowed in infrastructure, left as they are):
- `RelationshipSource` implementations that use only their own repositories. ADR-010 places them in infrastructure, and ADR-013 makes `SelfRelationshipSource` the visible home of owner grants. Implementations that call a primary port of another module (`TrainingGroupRelationshipSource`, `AccountOwnerRelationshipSource`) move to `application` as services implementing the foreign port (D6, decided with the user in 9.6a).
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
| `EmailDeliveryListener`, `PushDeliveryListener` (+ `DeliveryPolicy`, `GuardianContacts`, the device loop of `WebPushDelivery`) | `NotificationDeliveryService.deliver(notificationId, channel)` loads the notification, applies the policy, resolves the recipient, renders and sends. Rendering and sending go through secondary ports (`EmailService`, `PushNotifications`, a rendering port implemented in `infrastructure.rendering`). The push transport sends to one device and reports the result; the service loops over the devices and forgets gone endpoints. |
| `RegistrationsByOthersListener` | an application handler method taking the event |
| `TokenCleanupJob` | `PasswordSetupService.cleanupExpiredTokens()` |

- **Transactions.** The listener keeps `@ApplicationModuleListener`, so the transaction boundary and the async/outbox semantics do not change. Per-item `try/catch` that isolates failures stays inside the service loop.
- **Outbound technology is reached from the application.** `ensureHexagonal()` forbids a primary adapter from reaching a secondary port or adapter, so a listener never sends e-mail or push itself; the service sends through secondary ports. Rejected alternatives: the listener sending the prepared message (breaks the rule), marking the transports as unqualified `@Port` (bypasses the rule), an exception list (D7 has none).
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

They move from `infrastructure` to `<module>.application`, as application services that implement the foreign port. In `infrastructure`, a class that delegates to its own primary port would have to be `@Application`, which D7 does not allow there. Moving them keeps infrastructure limited to technology.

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
2. **Every infrastructure class is an adapter.** Each class in `..infrastructure..` must be `@PrimaryAdapter` or `@SecondaryAdapter`, on the class or on its package via `package-info.java`. `@Application` is not allowed there. Package-level annotations do most of the work:
   - `restapi`, `listeners`, `scheduler` → `@PrimaryAdapter`;
   - `jdbc` → `@SecondaryAdapter`.
3. **Who is what.** jMolecules forbids a secondary adapter from accessing a primary port. A class that is both called from outside and calls its own primary port therefore cannot be `@SecondaryAdapter`. ADR-005 used `@Application` for this.
   - `RelationshipSource` implementations use only their own repositories → `@SecondaryAdapter` (matches ADR-010). Those that call a primary port (`TaggingPort`, `Members`) are application services implementing the foreign port (D6).
   - `SynchronizationAdapter` implementations move to `<module>.application.sync` (D9). The ORIS readers left in `infrastructure.orissync` are `@SecondaryAdapter`.
   - Data bootstraps (`BootstrapDataInitializer` implementations) move to `<module>.application.bootstrap` (D10).
   - Discovery jobs: their bodies move to application services (D4). The remaining `@Scheduled` triggers are `@PrimaryAdapter`.
   - `DefaultOrisClubMembers` wraps the ORIS client and the club key, so it is a pure technology adapter → `@SecondaryAdapter`. Its interface `OrisClubMembers` moves from `infrastructure.orissync` to `members.application` as `@SecondaryPort`; otherwise the discovery service would depend on infrastructure (`LayerArchitectureTest`).
   - Implementations of foreign ports leave infrastructure (D6).

   After the change, `..infrastructure..` holds no `@Application` class.
4. **No time in adapters.** Classes that are `@PrimaryAdapter` or `@SecondaryAdapter` must not depend on `java.time.Clock` or `com.klabis.common.ApplicationClock`, and must not call any `java.time` `now(..)`. There is no exception list.

With 1–3 in place, `ensureHexagonal()` itself reports every primary adapter that touches a repository. A separate repository rule is not needed.

**Rollout.** Classifying everything at once surfaces today's violations. The rules are therefore wrapped in ArchUnit `FreezingArchRule`: the current violations are recorded in the violation store (committed in `src/test/resources/archunit_store`), and only new ones fail. Each slice fixes its violations, and the store shrinks automatically. At the end of the change the store is empty and the freeze is removed.

Orchestration and view assembly cannot be checked mechanically. They are covered by the rules in `backend-code.md` and `backend-patterns`, and by code review.

### D8. Vertical slices per module

Agent guidance goes first (tasks section 0): ADRs, `.claude/rules`, the `backend-patterns`, `code-review` and `test-review` skills and the memory files are rewritten to the target state and committed before any code moves. Implementation subagents load them, so they work from the new conventions instead of copying the old pattern from the code. Until the store is empty, the rules carry a transitional note that code listed in the frozen ArchUnit store is not a pattern to copy. The developer manual describes the code as it is, so it is updated at the end.

Data bootstraps move next, together with the guard rails (D10). Then work proceeds module by module: calendar → oris → events → members → ORIS synchronisation split (D9) → groups → finance → membershipfees → notifications → sync/common. Each slice is one or more independently committable steps, and each step runs green:
1. Write the test at the new entry point (service or domain). Behaviour is copied, so the test passes against the moved code.
2. Move the logic.
3. Thin the adapter.
4. Let the frozen violation store shrink.

The existing WebMvc, module and cross-module tests stay unchanged as the regression net. Only tests that called removed overloads, or mocked ports whose signature changed, are adapted.

### D9. Split the synchronisation adapters into application and ORIS sides

`SynchronizationAdapter` (the SPI of the `sync` engine) has two halves.
- **Local side** (`readLocal`, `applyToLocal`, `createLocal`): application logic. It loads the aggregate, maps the projection to domain calls and saves.
- **External side** (`readExternal`, `externalVersion`, `applyToExternal`): technology, namely the ORIS HTTP client and its DTOs.

The four implementations hold both halves in `infrastructure.orissync` as `@Application` (ADR-005), and some call ORIS directly:
- `DisciplineSyncAdapter` holds `OrisApiClient`.
- `MemberSyncAdapter` uses `orisclient.dto.ClubMember`.
- `OrisEventRegistrationSyncAdapter` uses `EventEntry` and `OrisClientProperties`.

**Decision.** Each implementation moves to `<module>.application.sync`, for example `MemberSynchronization`, `EventSynchronization`, `EventRegistrationSynchronization` and `DisciplineSynchronization`.
- **Application side.** The class keeps the local side and delegates the external side to a secondary port declared next to it: `OrisMemberSource`, `OrisEventSource`, `OrisEventEntrySource`, `OrisDisciplineSource`. Each port returns the projection or a version token.
- **Moves to application.** The projection records (`MemberProjection`, `OrisEventProjection`, `OrisEventRegistrationProjection`, `DisciplineProjection`) and the domain ↔ projection mapping move with it, because both sides share the projection as their canonical shape.
- **Stays in infrastructure.** `infrastructure.orissync` keeps only `@SecondaryAdapter` readers. Each calls the ORIS client and maps ORIS DTOs to the projection, which makes it the anti-corruption layer. Examples:
  - `OrisEventDetailsReader` (already almost such a reader);
  - `OrisEventEntries` (with its cache);
  - `DefaultOrisClubMembers` together with `MemberProjectionMapper` / `PhoneNumberNormalizer` for the ORIS → projection part.
- **No ORIS types in application.** Application code depends on no `com.dpolach.api.orisclient` type. A new ArchUnit rule checks this: `..application..` must not depend on `com.dpolach.api.orisclient..`.
- **Sync listeners unchanged.** The sync listeners (`EventsSyncListener`, `EventRegistrationsSyncListener`, `DisciplineSyncListener`) stay in infrastructure as `@PrimaryAdapter`.

The ORIS business choices found in the audit go into the application or domain side, not the reader. These are the maximum class fee as the base entry fee, the `UNKNOWN_ORGANIZER` fallback and the event-type resolution. The reader only translates fields.

**ADR-005 is amended.** Synchronisation adapters still live in the module that owns the entity, but in `application.sync`, with the integration technology behind secondary ports. The `@Application`-in-infrastructure precedent is withdrawn.

Rejected alternative: move the whole classes to `application.sync` unchanged. The application layer would then depend on the ORIS client library.

### D10. Data bootstraps move to `application.bootstrap`

The data bootstraps adapt no technology. They seed data through primary ports and repositories, and some read `Clock` for dates relative to today, which is application work:
- `MembersDataBootstrap`, `EventsDataBootstrap`, `TrainingGroupDataBootstrap`, `MembershipFeeTypesDataBootstrap` (profile `example-data & !oris`);
- `EventTypeDataBootstrap`, `UsersDataBootstrap` (every profile).

**Decision.** They move from `<module>.infrastructure.bootstrap` to `<module>.application.bootstrap`, unchanged apart from the package. Their `@Profile`, `@Order` and `BootstrapDataLoader` wiring stay as they are.
- `@NamedInterface("application")` (ADR-001) covers only the `application` package itself, not `application.bootstrap`. The bootstraps therefore do not become part of a module's public API. `ModuleStructureVerificationTest` confirms this.
- `OidcRegisteredClientsBootstrap` is not affected. It lives in `authorizationserver` and registers clients in Spring Authorization Server's `RegisteredClientRepository`, which is technology configuration.

**Consequence.** No `@Application` class is left in infrastructure, the "every infrastructure class is an adapter" rule needs no third option, and the time rule needs no exception.

**Trade-off.** Demo data code lives in the application layer. It is profile-gated, so it cannot run in production. Infrastructure was not its right place either.

## Risks / Trade-offs

- **[A moved access rule throws a different exception, so a 403 becomes a 404 or the reverse]** → Exceptions move verbatim, and the existing `@WebMvcTest` cases for each endpoint stay unchanged. Any WebMvc test that has to change is a red flag and is reviewed as a behaviour change.
- **[A moved listener loop changes failure semantics, e.g. all-or-nothing instead of per item]** → Copy the `try/catch` and transaction boundaries as they are. `@KlabisModuleTest` covers each moved listener.
- **[Large scope conflicts with parallel work (`auta-*`, `tm-03`, `introduce-quartz-scheduler`)]** → Slices are per module and merged one by one. The schedulers are touched early, because `tm-03` depends on the date-less ports.
- **[More port methods and view records]** → Accepted. Each replaces Java code that already exists in a controller. There are no new abstractions beyond a port method and a record.
- **[A new class is left unclassified and escapes `ensureHexagonal()` again]** → Rule 2 makes classification mandatory in `..infrastructure..`. Rule 1 derives the port classification from `implements`, so a new repository implemented by a `@SecondaryAdapter` cannot stay unannotated.
- **[`FreezingArchRule` hides violations]** → The store is committed and reviewed with each slice. Task 12.5 requires it empty before the change is archived.
- **[Guidance runs ahead of the code]** → Rules and skills describe the target while most code still follows the old pattern. The transitional note points at the frozen store; names chosen during implementation are reconciled in task 13.1.
- **[The sync split touches the engine's most sensitive paths: conflict detection relies on stable projections]** → `SyncProjectionCodec` hashes and serialises only the canonicalised fields, and it deserialises the stored baseline into the type given by `projectionType()`. The class name is never stored, so moving the projection records to another package is safe as long as field names and types stay. The existing sync adapter and engine tests move with the classes and must pass unchanged.
- **[Notifications delivery is the biggest single slice]** → It is its own slice (e-mail and push together, sharing one service), placed late so earlier slices settle the pattern.
