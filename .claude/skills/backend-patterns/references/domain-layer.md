# Domain & Application Layers

The pure domain (aggregates, value objects, identifiers) and the application services that
orchestrate it. Nothing here may import Spring, with the single exception noted under the
aggregate rules.

## Contents
- Aggregate root, audit metadata
- Type-safe identifiers, value objects
- Service port with command record, service implementation
- Exception hierarchy (→ `user-facing-errors.md`)

## Aggregate Root

```java
@AggregateRoot
public class Member extends KlabisAggregateRoot<Member, MemberId> {

    // Commands as nested records INSIDE aggregate, annotated @RecordBuilder
    @RecordBuilder public record RegisterMember(MemberId id, RegistrationNumber regNum, ...) {}
    @RecordBuilder public record SuspendMembership(UserId suspendedBy, DeactivationReason reason, String note) {}

    // Factory method — validates and registers domain event
    public static Member register(RegisterMember command) {
        Member member = new Member(command.id(), ...);
        member.registerEvent(MemberCreatedEvent.fromAggregate(member));
        return member;
    }

    // Reconstruction — bypasses validation, for persistence loading
    public static Member reconstruct(MemberId id, ..., AuditMetadata auditMetadata) { ... }

    // Command handlers — mutate state, register events
    public void handle(SuspendMembership command) {
        this.active = false;
        this.suspendedAt = ApplicationClock.instant();
        registerEvent(MemberSuspendedEvent.fromAggregate(this));
    }

    // Time-dependent condition: no-arg variant reads ApplicationClock, parameterised one is for domain tests
    public boolean isAdult() { return isAdult(ApplicationClock.today()); }
}
```

## Audit Metadata

All aggregates inherit `AuditMetadata` from `KlabisAggregateRoot` — populated by the persistence layer after save via `updateAuditMetadata()`. The aggregate itself never sets it. Fields: `createdAt`, `createdBy`, `lastModifiedAt`, `lastModifiedBy`, `version` (optimistic locking).

In `reconstruct()`, pass the stored `AuditMetadata` and call `group.updateAuditMetadata(auditMetadata)`. For new aggregates (factory method), leave it null — the Memento sets it after the first save.

### Every aggregate is versioned

Two changes of one aggregate processed at the same moment must not overwrite each other, so every aggregate is stored with a version:

- The aggregate carries `version` to and from persistence — through `AuditMetadata` for a `KlabisAggregateRoot`, as its own `Long version` field otherwise (`CalendarFeedToken`).
- The stored form has a `@Version` field backed by a `version BIGINT NOT NULL DEFAULT 0` column, and its `from()` copies the version back (`jdbc-adapter.md`). The only exemption is the insert-only `SyncAttempt`.
- `PersistenceArchitectureTest` fails for a stored form without `@Version`. A stored class of a repository that is not an aggregate is listed there explicitly.
- A version that is not carried back fails on the first update: the template refuses it with `InvalidDataAccessApiUsageException` and an ERROR log. It is a programming error, not a user conflict.
- A conflict raises `OptimisticLockingFailureException` (409 `/errors/concurrent-update`). After `save`, continue with the returned instance: the one passed in is outdated.

Key rules:
- No Spring annotations in domain classes (exception: `org.springframework.util.Assert` is allowed in command records for validation)
- Commands are nested records in the aggregate, holding **plain domain types only** — never `JsonNullable` or any other adapter/wire type.
- A PATCH command carries a full end-state snapshot: `update(cmd)` applies every field unconditionally, no per-field "was it set?" branching. It ships a `.from(Aggregate)` factory returning every field at its current value (the baseline). The REST adapter overlays the changed fields onto that baseline — see `rest-controller.md`, "PATCH endpoints".
- Separate business factory method (`register()`, `create()`, etc) methods (with validations) and `reconstruct()` (bypass validation, used for loading from DB) factory methods
- Domain events registered via `registerEvent()` inherited from `KlabisAggregateRoot`

## Type-Safe Identifiers

```java
@ValueObject
public record MemberId(UUID value) implements Identifier {
    public UserId toUserId() { return new UserId(value); }  // present only when aggregates have 1:1 relation
    public static MemberId fromUserId(UserId userId) { return new MemberId(userId.uuid()); }  // present only when aggregates have 1:1 relation
}
```

Always create a dedicated `<Aggregate>Id` record. Never pass raw `UUID` between aggregates.

## Value Objects

```java
@ValueObject
public record EmailAddress(String value) {
    public EmailAddress {  // Compact constructor validates
        Objects.requireNonNull(value);
        if (!value.matches(EMAIL_PATTERN)) throw new IllegalArgumentException("...");
        value = value.trim();
    }
    public static EmailAddress of(String value) { return new EmailAddress(value); }
}
```

## Service Interface (Port) with Command Record

```java
@PrimaryPort
public interface RegistrationPort {

    record RegisterNewMember(
        PersonalInformation personalInformation,
        EmailAddress email,
        PhoneNumber phone
    ) {}

    Member registerMember(RegisterNewMember command);
}
```

## Service Implementation

```java
@Service
class ManagementService implements ManagementPort {

    private final MemberRepository memberRepository;
    private final UserService userService;  // Cross-module dependency

    @Transactional
    @Override
    public Member suspendMember(MemberId memberId, Member.SuspendMembership command) {
        Member member = memberRepository.findById(memberId)
            .orElseThrow(() -> new MemberNotFoundException(memberId));
        member.handle(command);
        Member saved = memberRepository.save(member);

        userService.suspendUser(member.getId().toUserId());  // Cross-aggregate coordination
        return saved;
    }
}
```

Key rules:
- `@Transactional` on implementation methods
- Cross-aggregate coordination in the same transaction inside service
- Constructor injection only — no field injection

## Exception Hierarchy

Unchecked base classes in `com.klabis.common.exceptions`, each mapped globally by `MvcExceptionHandler` (ProblemDetail `detail` = exception message):

| Base class | HTTP | Example |
|---|---|---|
| `BusinessRuleViolationException` | 400 | `CannotRemoveLastOwnerException` |
| `ConflictException` (extends `BusinessRuleViolationException`) | 409 | `EventTypeInUseException`, `DisciplineNotEditableException` |
| `ResourceNotFoundException` | 404 | `MemberNotFoundException`, `EventTypeNotFoundException` |
| `InvalidDataException` | 400 | `DateOfBirthInFutureException`, `InvalidAgeRangeException` |
| `AuthorizationException` | 403 | `InsufficientAuthorityException`, `AccommodationListAccessDeniedException` |

Pick the base class matching the wanted status; do not add a module-level `@RestControllerAdvice` for it. A module-level advice is only for non-standard bodies (e.g. `SuspensionBlockedException` returning a structured warning, or `DuplicateRegistrationException` with an intentionally empty detail) and needs `@Order(Ordered.HIGHEST_PRECEDENCE)` to win over the global handler.

No manual conversion in the service layer — exceptions propagate to the handler.

Every concrete exception must also implement `UserFacingError` — follow `user-facing-errors.md` when adding one.

