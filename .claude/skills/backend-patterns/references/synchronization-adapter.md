# Adding Synchronisation for an Entity

How to plug a new entity type into the `sync` engine (`com.klabis.sync`), which owns change detection, conflict handling, retry and audit generically. Background: ADR-005 in `docs/design-decisions.md`, `openspec/changes/add-bidirectional-sync-engine/design.md`.

The reference implementation is `EventSynchronization` (`com.klabis.events.application.sync`) with its ORIS side `OrisEventSource` (port) and `OrisEventDetailsReader` (reader, `events.infrastructure.orissync`) — read them alongside this page. `MemberSynchronization` (`members.application.sync`, port `OrisMemberSource`, reader `OrisMemberSourceAdapter`) shows the projection-returning variant; `DisciplineSynchronization` is the smallest example.

`EventRegistrationSynchronization` (same package) is the second reference, for a **child entity reached only through its aggregate** (a registration is loaded and saved via `Event`, never its own repository), with a composite entity id (`<eventId>:<memberId>`) and external id (`<orisEventId>:<clubUserId>`) that survive deleting and re-creating the record. It is pull-only with `containsSensitiveData = true`, resolves the EVENT/MEMBER pairings through `SyncPairingLookup` (not `SynchronizationPort`, which depends on every adapter), injects `SynchronizationPort` `@Lazy` only for the one `markDirty` it needs, and has no external version token (ORIS offers none per entry). New records come from a scheduled discovery job (a discovery application service triggered by a `@ScheduledJob` method in infrastructure, `klabis.events.oris-entries-discovery-cron`) calling `pullAndEnroll`; a short-TTL cache (`OrisEventEntries`, a `@SecondaryAdapter` in `events.infrastructure.orissync` behind `OrisEventEntrySourceAdapter`, `klabis.events.oris-entries-cache-ttl`) shares one ORIS read per event across the job and the adapter.

## Contents
- Before starting
- 1. Add the entity type
- 2. Write the projection
- 3. Write the adapter (application side, source port and reader; failures; traps: dependency direction, bean-construction cycle)
- 4. Enrol and retire
- 5. Mark dirty on update
- 6. Expose it over REST
- 7. Test it (trap: `cleanup.sql`)

## Before starting

Read `com.klabis.sync.domain` in full — `SynchronizationAdapter`, `SyncCapabilities`, `SyncProjection`, `SyncEntityType`, `SyncRecord`. `@NamedInterface("sync.domain")` exports the whole package deliberately (ADR-005); depend on these types directly.

## 1. Add the entity type

Add a value to the closed `SyncEntityType` enum with an explicit REST path segment equal to the entity's own resource root, so `/api/{entityType}/{id}/sync…` reads as a sub-resource of `/api/{entityType}/{id}`:

```java
public enum SyncEntityType {
    EVENT("events"),
    MEMBER("members");   // new value
}
```

Add the same wire value to `SyncEntityTypeParam` in `docs/openapi/spec/sync.yaml` and regenerate — never a second hand-written enum.

## 2. Write the projection — only fields the external system owns

A `SyncProjection` is a record serialised by `SyncProjectionCodec`, not a DTO of the aggregate. It holds exactly the fields the *external* system owns:

```java
public record MemberProjection(
        String firstName,
        String lastName,
        String birthNumber,
        String orisClubMembershipId
        // NOT: membership fee tier, internal notes, roles — Klabis owns those
) implements SyncProjection {
    @Override public SyncEntityType entityType() { return SyncEntityType.MEMBER; }
}
```

- **Omission is the mechanism.** The engine hashes and diffs the projection, never the entity — a field absent from the projection can never raise a conflict (design D3).
- **Plain JSON-friendly types only** (`String`, `LocalDate`, `BigDecimal`), as in `OrisEventProjection`. `SyncProjectionCodec` has no wiring for domain value objects; reusing them breaks serialisation silently.
- **`@SyncTransient` for write-time-only values.** A value computed during `readExternal` and needed by `applyToLocal` travels on the same projection instance as a `@SyncTransient` component (`com.klabis.sync.domain`, e.g. `OrisEventProjection.resolvedEventTypeId` and `orisId`) — `SyncProjectionCodec` skips it, so it is excluded from hash, persisted column and diffs. Use the marker, never `@JsonIgnore`: the application layer has no Jackson dependency. Never use it for a Klabis-owned business field, and never carry such values in thread-local state.
- **Canonicalise for hashing.** `BigDecimal` `100` and `100.00` must hash identically — this is not automatic (see step 7).
- **Projections live in `application.sync`** (`MemberProjection`, `OrisEventProjection`, `OrisEventRegistrationProjection`, `DisciplineProjection`), so moving or renaming a record never touches stored baselines: the codec stores field names and values, never the class name. Renaming a *component* does, which is why the hash is pinned by a test (step 7).

## 3. Write the adapter — application side and external side

`SynchronizationAdapter` has two halves, placed in different layers:

- **Local side** (`readLocal`, `applyToLocal`, `createLocal`) and the projection ↔ domain mapping are application logic. The `*Synchronization` class lives in `<owning module>.application.sync` as `@Application` (e.g. `MemberSynchronization`, `EventSynchronization`, `EventRegistrationSynchronization`, `DisciplineSynchronization`) — never in `sync`, and in an integration package only when no Klabis module owns the entity. The projection record lives next to it, so the application layer depends on no ORIS type (ArchUnit: `..application..` must not depend on `com.dpolach.api.orisclient..`).
- **External side** (`readExternal`, `externalVersion`, `applyToExternal`) is technology. The implementation delegates it to a `@SecondaryPort` declared next to it in `application.sync` (`OrisMemberSource`, `OrisEventSource`, `OrisEventEntrySource`, `OrisDisciplineSource`). The port is implemented in `<module>.infrastructure.orissync` as a `@SecondaryAdapter` reader (`OrisMemberSourceAdapter`, `OrisEventDetailsReader`, `OrisEventEntrySourceAdapter`, `OrisDisciplineSourceAdapter`; mapper and normaliser helpers such as `MemberProjectionMapper`, `PhoneNumberNormalizer` stay beside them): it calls the ORIS client and translates ORIS DTOs (anti-corruption layer), nothing else.
- **What the port returns** depends on whether business choices exist. If the ORIS data needs them, the port returns raw ORIS-free data (`OrisEventData`, `OrisEventEntryData`, `OrisClubMembership`) and the `*Synchronization` class builds the projection. If the reader only translates fields (`OrisDisciplineSource` → `DisciplineProjection`, `OrisMemberSource` → `MemberProjection`), it returns the projection directly.
- **ORIS business choices** (maximum class fee as base entry fee, `UNKNOWN_ORGANIZER` fallback, event-type resolution) sit in the `*Synchronization` class or the domain, never in the reader.
- **Listeners and triggers** that start synchronisation (`EventsSyncListener`, `EventRegistrationsSyncListener`, `DisciplineSyncListener`) stay in `infrastructure.orissync` as `@PrimaryAdapter` and call primary ports only.
- Discovery job bodies are application services; only the `@ScheduledJob` trigger stays in infrastructure (`domain-events.md`).

```java
@Application
class MemberSynchronization implements SynchronizationAdapter {

    private static final SyncCapabilities CAPABILITIES =
            new SyncCapabilities(
                    true, true,     // readsLocal, readsExternal
                    true, true,     // writesLocal, writesExternal
                    false, false,   // createsLocal, createsExternal
                    true);          // containsSensitiveData — birth number, name

    private final OrisMemberSource orisMemberSource;   // secondary port, implemented in infrastructure.orissync

    @Override public SyncEntityType entityType() { return SyncEntityType.MEMBER; }
    @Override public ExternalSystem system() { return ExternalSystem.ORIS; }
    @Override public SyncCapabilities capabilities() { return CAPABILITIES; }
    @Override public Class<? extends SyncProjection> projectionType() { return MemberProjection.class; }

    @Override public SyncProjection readLocal(String entityId) { /* aggregate -> projection */ }
    @Override public SyncProjection readExternal(String externalId) { return orisMemberSource.read(externalId); }
    @Override public Optional<ExternalVersionToken> externalVersion(String externalId) { /* see below */ }
    @Override public void applyToLocal(String entityId, SyncProjection projection) { /* aggregate command */ }
    @Override public void applyToExternal(String externalId, SyncProjection projection) { /* idempotent write */ }
}
```

- **Declare `SyncCapabilities` honestly** — the engine decides which directions to attempt from them. A wrong `writesExternal` silently drops a write path or triggers a call the adapter cannot perform.
- **`containsSensitiveData = true` for any personal data.** Projection columns are encrypted regardless (D13), but the flag keeps the access-audit obligation visible. Event data is public, so `EventSynchronization` declares `false`.
- **External version token.** Return a cheap per-record version when the external API has one; the engine then skips the full read while it is unchanged and the record is not dirty. Verify availability against the client library JAR, not the design doc. When none exists, return `Optional.empty()` with a comment stating why (see `EventSynchronization`) — a bare `empty()` reads as unfinished.

### Failures

Let exceptions propagate. `SyncFailurePolicy` (`com.klabis.sync.application`) is the only place that inspects exception types; it walks the cause chain (a `ConnectException` or `IOException` wrapped in Spring's `ResourceAccessException` counts as itself, also for the in-attempt retry) and decides the category, the retry within the attempt and whether the `sync-adapter` circuit breaker ignores the failure:

| Failure | Category | Retried in-attempt | Breaker |
|---|---|---|---|
| Open circuit breaker | outage | no | not reached |
| Connection failure, unknown host, timeout | outage | yes | counts |
| `DependencyNotReadyException` | retryable | no | ignored |
| Spring `ConcurrencyFailureException` (optimistic lock) | retryable | no | ignored |
| Other `IOException`, `RetryableSyncFailureException`, HTTP 5xx and 429 | retryable | yes | counts |
| Anything else, including other 4xx | terminal | no | ignored |

- **Do not translate concurrency failures.** The next pass re-reads both sides and re-runs the concurrent-edit guard.
- **Throw `DependencyNotReadyException` for missing references** (or a subclass, e.g. `OrisCategoryNotYetSynchronisedException`), when another synchronisation has to bring the referenced record in first.
- **`RetryableSyncFailureException` only for what the exception type cannot say**, e.g. `EventRegistrationSynchronization.readExternal` translating ORIS's non-OK answer (`IllegalStateException`).
- A new kind of failure is a change to the policy and `SyncFailurePolicyTest`, not a `catch` in an adapter.

### Trap: dependency direction

The implementation is driven by `sync` and calls the owning module's `@PrimaryPort`, so it is `@Application` — neither adapter stereotype fits, and that is correct (ADR-005 as amended; no `@Application` class in `infrastructure`). ORIS types stay behind the `*Source` ports; the reader never calls a primary port.

### Trap: the bean-construction cycle

When the owning module's service also needs `SynchronizationPort` (e.g. `syncMemberFromOris` delegating to the engine), wiring forms a loop: service → `SynchronizationPort` → `SynchronizationAdapterRegistry` → adapter → service's port.

Never break it with `@Lazy` — that trades fail-fast startup for a failure on the first sync. Split the port along its two roles (precedent: the `sync-followup-oris-import-cycle` change):

```java
@PrimaryPort
interface MemberOrisFieldsGateway {              // what the adapter calls — no SynchronizationPort dependency
    MemberOrisFields readMemberFields(int orisId);
    Member applyMemberSync(MemberId memberId, MemberOrisFields fields);
}

@PrimaryPort
interface MemberOrisImportPort {                 // orchestration — may depend on SynchronizationPort
    Member importMemberFromOris(int orisId);
    void syncMemberFromOris(MemberId memberId);
}
```

The adapter injects only the gateway, so wiring stays eager and acyclic.

## 4. Enrol and retire

- **Enrol on the import path**, not on a generic "created" event — `OrisEventImportService` calls `SynchronizationPort.pullAndEnroll(entityType, externalReference, actingUser)` when importing. Manually created entities are never enrolled.
- **Retire from a self-listener in the owning module** reacting to its own lifecycle events (`EventsSyncListener` on `EventFinishedEvent`/`EventCancelledEvent`). Look the record up first — unimported entities have none:

```java
@ApplicationModuleListener
void handle(MemberDeactivatedEvent event) {
    synchronizationPort.findByTarget(targetFor(event.memberId()))
            .map(SyncRecord::getId)
            .ifPresent(synchronizationPort::retire);
}
```

## 5. Mark dirty on the entity's own update event

Call `synchronizationPort.markDirty(target)` from a listener on the owning module's update event (`EventUpdatedEvent` for events), so a burst of edits collapses into one pass (D9). If the module publishes no such event yet, add it as part of the integration. `markDirty` is only a scheduling signal — the engine's re-read-before-write rules handle ordering.

## 6. Expose it over REST

The `sync` controller already serves every entity type at `/api/{entityType}/{id}/sync…` — no new endpoint code.

- Add the wire value to `SyncEntityTypeParam` in `sync.yaml` (step 1).
- Add a `sync` link on the entity's own resource when paired: the owning module's postprocessor calls the `com.klabis.sync.SyncLinks` port, `addTo(model, target)` (adapter in `sync.infrastructure.restapi`), which adds the link unless `pairingOf` is `NONE`. Express rules that depend on pairing via `SyncPairingLookup.pairingOf` (`NONE`/`ACTIVE`/`RETIRED`), not by querying records. Discovery-style rules (`== ACTIVE`) assume one external system per entity type; revisit them if a second adapter is added for the same type.
- Keep response mappers with sync-specific dependencies out of the `Converter` bean pool — `SyncStateResponseConverter` is a plain class for this reason (`dto-mapping.md`).

## 7. Test it

1. **Projection hash pin** — independently built equal projections hash equally, including `BigDecimal` scale differences, and a fixed projection hashes to a literal canonical JSON / hash (`MemberProjectionHashTest`, `OrisEventProjectionCanonicalJsonTest`, `OrisEventRegistrationProjectionHashTest`). The pin guards stored baselines against accidental component renames or reordering. Tests *this* projection's serialisation, not the engine.
2. **Adapter mapping** — agreeing local and external data map to the same projection. The `*Synchronization` class is tested with the `*Source` port mocked (`MemberSynchronizationTest`); the `@SecondaryAdapter` reader is tested for its ORIS DTO → port data translation only (`OrisMemberSourceAdapterTest`, `OrisDisciplineSourceAdapterTest`).
3. **Capabilities honesty** — an operation declared unavailable throws instead of silently doing nothing.
4. **Conflict path** — a local edit to a projected field, run through a full pass, raises a conflict (or resolves per capabilities) instead of being overwritten. This is the guarantee the engine exists for.
5. **Version-token fallback** (if a token exists) — full read skipped when unchanged, performed when changed or absent.

### Trap: `cleanup.sql` must clear the sync tables

Integration tests relying on `src/test/resources/db/cleanup.sql` need `sync.sync_attempt` and then `sync.sync_record` cleared there. Otherwise records leak between test classes and `runFullPass` (which iterates every active record) processes rows the current test never enrolled.
