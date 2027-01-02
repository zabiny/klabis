# Design Decisions (ADRs)

This file records non-obvious architectural choices for the Klabis backend as Architecture Decision Records (ADRs). Read it before proposing significant architectural changes — the reasoning behind existing decisions is documented here. Add a new `ADR-NNN` section for any similarly-sized decision introduced in the future.

## ADR-001: Cross-module ports live in `<module>.application`, consume primary ports only

**Status:** Accepted (amended by ADR-018: REST adapters are not cross-module API; `common` is not a module)

**Context:**

The Modulith exposes module functionality to other modules through jMolecules ports (`@PrimaryPort` / `@SecondaryPort`). Before this decision the convention was inconsistent: some cross-module ports lived in the module root package, others in `<module>.application`, and at least one consumer reached past a module's public API straight into a foreign repository. `KlabisUserDetailsService` (authorizationserver) injected `com.klabis.common.users.domain.UserPermissionsRepository` directly — a secondary port — carrying a standing `// TODO` acknowledging it should not depend on another module's repository.

This inconsistency made dependency rules unpredictable, let new modules couple to foreign repositories, and weakened the named-interface boundaries that Spring Modulith can verify.

**Decision:**

1. Cross-module ports (ports consumed across Modulith module boundaries) live in the `<module>.application` package, exposed via `@org.springframework.modulith.NamedInterface("application")` declared in that package's `package-info.java`. The module root package is NOT used for cross-module ports.

   ```java
   // com/klabis/<module>/application/package-info.java
   @org.springframework.modulith.NamedInterface("application")
   package com.klabis.<module>.application;
   ```

   `finance/application/package-info.java` is the reference. As part of this change `EventDataProvider`, `EventScheduleQuery`, and `MemberFinancialStatePort` moved from their module root packages into the respective `<module>.application` packages.

2. A module consumes another module's **primary port**, never a foreign repository or any other secondary port. The motivating example: `KlabisUserDetailsService` now consumes `com.klabis.common.users.application.PermissionService` (a primary port) instead of `UserPermissionsRepository` (a secondary port), removing the standing `// TODO`.

**Consequences:**

- Uniform, predictable dependency rules across the Modulith: cross-module collaboration always flows through a primary port published in `<module>.application`.
- Future modules cannot quietly depend on a foreign repository; the secondary-port/persistence layer of a module stays private to that module.
- The Modulith `ModuleStructureVerificationTest` enforces the named-interface boundary, so violations fail the build rather than being caught only in review.
- Slightly more indirection: a module that only needs read data must still expose (or reuse) a primary port rather than letting consumers reach into its repository.

**References:** OpenSpec change `unify-cross-module-ports`.

## ADR-002: Controllers return plain DTOs; `HalResponseBodyAdvice` wraps them into HAL models

**Status:** Accepted

**Context:**

The backend is migrating from code-first (springdoc) to spec-first OpenAPI generation: `docs/openapi/spec/` becomes the source of truth, and both Java DTOs and frontend types are generated from it. The `openapi-generator` `spring` generator produces Java **interfaces** for controllers to implement, with return types derived strictly from the OpenAPI response schemas — plain payload DTOs (records), never `EntityModel<T>`/`PagedModel<EntityModel<T>>`.

This conflicted with the project's existing HATEOAS convention (see the `backend-patterns` skill before this change): controllers built `EntityModel`/`PagedModel` directly — via `entityModelWithDomain(dto, domain)` for single items, or `PagedResourcesAssembler` plus an inline `klabisLinkTo(...).withSelfRel().andAffordances(...)` call for collections — and returned that wrapped type from the method signature.

Three ways to reconcile this with the generator were evaluated and rejected:

1. **`hateoas=true` generator option.** Decompiling `openapi-generator` showed this makes generated model classes `extend RepresentationModel<T>` — a single line in `pojo.mustache`. Records cannot extend a class, so this is incompatible with the project's record-based DTOs, and would additionally break `FieldSecurityBeanSerializerModifier` (reads annotations off record accessors only), `@RecordBuilder`, and MapStruct mapping.
2. **`schemaMappings` to a custom HAL wrapper type.** No generic parameter support in the generator's schema-mapping mechanism — cannot express `EntityModel<GeneratedDto>` this way without hand-writing every wrapper permutation.
3. **`responseWrapper` config option.** Verified experimentally: `responseType.mustache` places the configured wrapper **outside** `ResponseEntity`, not inside — it is designed for `CompletableFuture<ResponseEntity<T>>`, not `ResponseEntity<Wrapper<T>>`. Produces the wrong nesting (`EntityModel<ResponseEntity<T>>`) and cannot be corrected via configuration.

A fourth option — permanently forking the schema to carry both a plain DTO and a HAL envelope, verified only at the boundary — was rejected earlier in the same investigation as adding a permanent dual-mode maintenance burden for no runtime benefit.

**Decision:**

Controllers return the plain DTO type the generated API interface requires (`ResponseEntity<SomeResponse>` / `ResponseEntity<Page<SomeResponse>>`). Before returning, a controller stashes the domain object(s) backing the DTO in a request-scoped `HalResponseContext` (`com.klabis.common.ui`):

```java
HalResponseContext.setDomain(member);                    // single item
HalResponseContext.setDomainList(memberPage.getContent()); // Page content, same order
```

`HalResponseBodyAdvice`, a `ResponseBodyAdvice<Object>` registered as `@MvcComponent @ControllerAdvice`, runs in `beforeBodyWrite` and:

- Passes through unchanged anything that is not a HAL/HAL-FORMS media type (checked via `MediaTypes.HAL_JSON`/`HAL_FORMS_JSON` against `selectedContentType`), or any `ProblemDetail` error body — clearing the context in both cases so nothing leaks into a later request on the same thread.
- For a single DTO with a stashed domain object: wraps it in `EntityModelWithDomain<T, D>` (the same class the pre-existing postprocessor pattern already used) and runs it through every `RepresentationModelProcessor` bean via `RepresentationModelProcessorInvoker` — so existing `ModelWithDomainPostprocessor<Dto, Aggregate>` postprocessors require no changes.
- For a `Page<Dto>` with a stashed domain list: runs it through `PagedResourcesAssembler`, pairing each DTO with its domain object by index, then derives the **collection self link directly from the current request's path and parameters** (`HttpServletRequest.getRequestURI()` + a sorted `getParameterMap()`, decoded and re-encoded together to avoid double-encoding) — no `klabisLinkTo` authorization re-check is needed for the self link itself, since the controller method already ran and passed authorization for exactly this request. Collection-level affordances to *other* endpoints (which remain authorization-sensitive) are added separately by a plain `RepresentationModelProcessor<PagedModel<EntityModel<Dto>>>` (e.g. `MemberListPostprocessor`), not by the advice.

Why this works without an ordering conflict: Spring HATEOAS's own postprocessing (`RepresentationModelProcessorHandlerMethodReturnValueHandler`) only recognizes return values that are already a `RepresentationModel`. A plain DTO never satisfies that check, so HATEOAS skips postprocessing entirely for these endpoints — `HalResponseBodyAdvice` is the only thing invoking postprocessors for them, not something racing or double-running against the framework's own mechanism.

**Consequences:**

- A module can adopt spec-first OpenAPI generation for its controllers without abandoning the existing HATEOAS postprocessor pattern — `ModelWithDomainPostprocessor` subclasses are reused unchanged.
- Two request-scoped context slots (`setDomain`/`setDomainList`) are a new implicit contract: a controller **must** call them after all code that can throw, or a subsequent exception leaves stale context data that the `ProblemDetail` guard must clear defensively rather than the controller guaranteeing correctness by construction.
- Collection self-link construction moved out of controllers entirely and became generic (path + parameters from the request), removing a `klabisLinkTo(methodOn(...).listMembers(pageable, q, status, null))` call that had to be kept in sync with the method's own parameter list by hand.
- Not yet a project-wide requirement: as of this ADR, only two `MemberController` endpoints (`getMember`, `listMembers`) use this pattern; the rest of the codebase still returns `EntityModel`/`PagedModel` directly. Migrating the remaining modules to spec-first generation (and this pattern) is a separate, module-by-module decision.
- No dedicated abstraction yet exists for the collection-level `RepresentationModelProcessor<PagedModel<EntityModel<Dto>>>` postprocessor (unlike `ModelWithDomainPostprocessor` for single items) — `MemberListPostprocessor` is a one-off; a shared base class is worth introducing once a second module needs the same shape.

**References:** PR #299 (`worktree-hal-response-advice`), `backend-patterns` skill.

## ADR-003: HAL affordances resolve against the generated `*Api` interface, not the controller

**Status:** Accepted

**Context:**

After the spec-first migration (ADR-002), every REST controller implements a generated `*Api` interface that carries `@RequestMapping`, `@RequestBody`, `@HasAuthority` and `@TargetId`. Affordances, however, still recorded the **controller** method: `klabisAfford(methodOn(MemberController.class).updateMember(...))`.

`HalFormsSupport.modifyAffordanceForHalForms` walks the parameters of whatever method `methodOn(...)` recorded, looking for `@RequestBody`. Java does not inherit parameter annotations from an interface, so the lookup only succeeds when the override happens to repeat the annotation. When it does not, the method returns the affordance untouched and `HalFormsInputPayloadMetadata` never runs — the code that supplies inline `options`, `@HalForms(access = …)` and the `readOnly` flag.

The failure is silent. No exception, no failing link assertion; the `_templates` entry is still present, still points at the right URL, still has the right name. Only its `properties` come back wrong. Three modules had shipped in that state:

| Endpoint | Symptom |
|---|---|
| `PUT /api/users/{id}/permissions` | `authorities` — the only field the endpoint exists to change — rendered `readOnly: true` |
| `POST …/account/transactions` (deposit, charge, reverse) | every field including the required `amount` rendered `readOnly: true` |
| `POST /api/calendar-items`, `PATCH …/{id}` | all four fields rendered `readOnly: true` |

**Decision:**

`methodOn(...)` takes the generated interface. Spring HATEOAS supports this directly: `DummyInvocationUtils.getProxyWithInterceptor` branches on `type.isInterface()`, and `WebMvcLinkBuilder.linkTo` resolves the path from `method.getDeclaringClass()`, which for an interface proxy is the interface itself.

Consequently `@RequestBody` is removed from the overrides — the interface becomes the single declaration site. `@Parameter` / `@Operation` / `@ApiResponse` stay on the controller, because springdoc scans the concrete class and `klabis-full.json` would otherwise lose its descriptions. That asymmetry is deliberate and documented in the `backend-patterns` skill, since "remove the annotations the interface already has" is the intuitive but wrong generalization.

Bean Validation forces the removal to be all-or-nothing. Hibernate Validator rejects an override that *redefines* the parameter constraint configuration of the method it overrides (`ConstraintDeclarationException: HV000151`) and compares the parameter list as a whole, so dropping `@RequestBody` while leaving `@NotNull` on a sibling parameter fails **at request time**. `@Valid` is exempt — it is a cascade marker, not a constraint.

**Consequences:**

- A controller override can no longer silently drop HAL-FORMS input metadata; the annotation it would have to forget now lives somewhere it cannot forget it.
- `HalFormsSupport.METHOD_AUTH_CACHE` is keyed on `Method` alone, sound only while callers derive `targetClass` from `method.getDeclaringClass()`. That class is now the interface rather than the controller — still self-derived, so the invariant holds, but the authorization outcome is asserted explicitly in `AffordanceAuthorizationTest` rather than assumed.
- Two guards enforce this going forward: `AffordanceRoutingArchitectureTest` fails the build if any production call site passes a `*Controller.class` to `methodOn(...)` (source-level, because ArchUnit sees the call but not the class literal argument), and `AffordanceAuthorizationTest.InterfaceRoutedInputMetadata` exercises the mechanism end to end against an override that deliberately omits `@RequestBody`.
- Every `Link` in a response body now goes through `klabisLinkTo`. The one call that had bypassed the authorization check — the `event` rel on `EventController`'s accommodation list — was switched over: reaching that list requires `EVENTS:REGISTER_MEMBER` or `EVENTS:MANAGE_REGISTRATIONS` over the event (the coordinator), while reading the event needs `EVENTS:READ`, and neither implies the other, so the link was being offered to callers who would get 403 by following it. Plain `linkTo` remains correct for `Location` headers, which must be returned regardless of whether the caller may `GET` the target.
- Test-local controllers in `AffordanceAuthorizationTest`, `FieldLevelAuthorizationTest` and `HalFormsExpectationsTest` deliberately have no interface — they exercise `HalFormsSupport` directly and are excluded from the architecture guard, which only scans `src/main/java`.

**References:** `openspec/changes/affordance-interface-routing/`, `backend-patterns` skill.

## ADR-004: HAL envelope structure lives solely in the bundler

**Status:** Accepted

**Context:**

Under ADR-002 controllers return plain DTOs and Spring HATEOAS builds the HAL envelope at runtime, so the backend never needs an envelope *type*. The envelopes exist in the OpenAPI document for one audience only: the frontend's generated TypeScript types and Swagger UI.

Nevertheless the hand-written specs in `docs/openapi/spec/` spelled every envelope out — an `EntityModel*` wrapper around each payload, a `CollectionModel*`/`PagedModel*` around that, a bare-array `*List` sibling, and a second `application/prs.hal-forms+json` content entry per operation. 56 envelope schemas and 105 hal-forms content entries across 9 module files, all mechanically derivable from the payload plus two facts stated elsewhere: whether the response is a collection (`x-spring-paginated`) and what the `_embedded` key is called (`x-klabis-relation`).

The redundancy was paid twice. Authors wrote the `_embedded` key in two places and kept them in sync by hand — nothing checked agreement, and a mismatch produced frontend types naming a property no response contains, with no error at any stage. And `KlabisSpringCodegen` spent `HalEnvelopeDetector` (233 lines) plus `EnvelopeUnwrap` and four test classes structurally re-deriving the payload back out of those envelopes so the generated Java records would be payloads again. The information made a full round trip and came back unchanged.

**Decision:**

Module specs declare only the `application/json` payload. `tools/openapi-bundle/lib/derive.mjs` derives the hal-forms content entry and the `EntityModel`/`CollectionModel`/`PagedModel` schemas into `docs/openapi/klabis-full.json`, and is the only place in the repo encoding envelope structure.

HAL is the **default**: every 2xx response carrying an `application/json` schema is enveloped. Three facts are not derivable from a payload and are declared:

- `x-klabis-hal: false` on an **operation** — the sole opt-out. Opt-in would mean 105 markers and one silent failure per forgotten marker; opt-out means 6 (`getMySchedule`, the four pre-auth password endpoints, `listOrisEvents`).
- `x-hal-entity-items: true` on an array **property** — its items are independently addressable resources. The deriver emits `EntityModel<Item>` for them and `KlabisSpringCodegen.fromProperty` resolves the property to `List<EntityModel<Item>>`, replacing 7 `schemaMappings` + 7 `extraImportMappings` entries. An explicit per-module `schemaMappings` entry on the item `$ref` still wins.
- `x-hal-embedded: {items, suffix}` on a **response** — a nested collection the controller assembles at runtime via `HalResponseContext.embed`, which cannot be inferred from the payload. The `_embedded` key comes from the item payload's own `x-klabis-relation`, never restated on the marker.

**The codegen reads `docs/openapi/spec/<module>.yaml` directly, not the bundle.** Deriving in the bundler and reading the module YAML in the generator are two halves of the same decision: the alternative — derive for both, so the generator sees the document the frontend sees — means the generator immediately unwrapping what the bundler just wrapped, which is precisely the round trip the 233 lines of detection existed to perform. The Java side is better served by the source, where the envelope never appears.

`HalEnvelopeDetector` and `EnvelopeUnwrap` are deleted along with their tests; `KlabisSpringCodegen` went from ~950 to 419 lines, losing the `getContent` override and `postProcessAllModels`/`envelopeAndFragmentNames` with them.

Two hand-written envelopes remain, both in `common.yaml`: `EntityModelRootModel` and `EntityModelDashboardModel`. `GET /api` and `GET /api/dashboard` are pure navigation whose response is nothing but `_links`, so they have no `application/json` payload for the deriver to build from — and giving them one collapses the generated return type to `ResponseEntity<Void>`. `common`'s `schemaMappings` keeps both from being emitted as Java classes.

**Consequences:**

- Authoring a HAL endpoint drops from "payload schema + 2-3 envelope schemas + 2 content entries" to "payload schema + 1 content entry". Source specs lost 54 envelope schemas, 18 bare-array `*List` aliases and 41 hal-forms content entries — about 820 lines net.
- The `_embedded` key is declared once and feeds both paths — `pojo.mustache` emits `@Relation` from it, the deriver writes the bundle key from it — so the document and the runtime response cannot disagree. That is structural, not a test.
- Complexity moved rather than disappearing: ~250 lines of Java detection became a comparable amount of JS derivation. The win is that HAL knowledge collapsed from three places to one, not a smaller diff.
- The "is this a HAL response" rule now exists on both sides of a language boundary — `derive.mjs`'s `forEachHalResponse` decides which responses get an envelope, and `KlabisSpringCodegen.isHalResponse`/`isHalOptedOut` decide which get the media type in their `produces` clause. They must stay in agreement; a divergence makes an endpoint answer 406 to the `Accept` header the frontend sends.
- `derive.mjs` is a no-op on already-enveloped input — a response with a hal-forms entry, or a schema already envelope-shaped, is left alone. This let the modules migrate one at a time, and is also what protects the two `common` marker schemas. The cost is that a genuine payload declaring its own `_links` would be mistaken for an envelope and skipped silently; `validate.mjs` reports that case explicitly.
- `_templates` is emitted on every derived envelope, uniformly. The property is an `additionalProperties` map with no named members, so it only declares that a template map may appear — true of every HAL-FORMS resource. The contract that says *which* templates is `x-hal-templates`, which `haltypes.mjs` turns into the named union in `halTypes.ts`.

**References:** OpenSpec change `derive-hal-envelopes-in-bundler`, ADR-002 (why the backend needs no envelope types at all), `klabis-api-spec` skill.

## ADR-005: A generic `sync` module with integration-owned adapters and a record-held identity mapping

**Status:** Accepted — amended by ADR-018: `SyncEntityDescriber`, `EntityDescription` and the `SyncLinks` port live in the `com.klabis.sync` root package, its adapter stays in `sync.infrastructure.restapi`; amended by ADR-017: adapters live in `<module>.application.sync` with the ORIS side behind secondary ports; the `@Application`-in-infrastructure precedent is withdrawn

**Context:**

ORIS event synchronisation existed as one concrete pull path inside the `events` module: `OrisEventImportService.syncEventFromOris` fetched the upstream event and overwrote every ORIS-owned field, protected only by field ownership (`orisId == null` categories survive, an empty event type gets filled) rather than by change detection. A manager's correction to an ORIS-owned field was silently discarded on the next sync — no conflict, no record of the loss.

The ORIS API is also structurally asymmetric: events are pull-only (no `updateEvent`), while persons, club memberships and entries have write operations. A synchronisation mechanism could not assume symmetry between the two sides, and a second integration was expected to need genuinely two-way behaviour that a one-off event-only fix would not generalise to.

**Decision:**

1. **A new top-level `sync` module** (`com.klabis.sync`, `application`/`domain`/`infrastructure` packages, primary port via `@NamedInterface("application")` per ADR-001) owns change detection, conflict handling, retry and audit generically. No type in the module names ORIS or any other external system; a `SyncTarget` addresses the local entity by entity-type enum plus an opaque id string, and an `ExternalReference` addresses the external counterpart by an `ExternalSystem` discriminator plus an opaque id string.

2. **Adapters normally live in the integration's own module** and reach the owning module only through its `events.application` primary ports — the same direction `OrisController` already took — so the owning module gains no new knowledge of the integration's internals. `OrisEventSyncAdapter` was the one exception (superseded by the amendment below): OpenSpec change `relocate-oris-event-sync-adapter` moved it into `events.infrastructure.orissync`, inside the module it writes to, because the port it previously reached through (`OrisEventFieldsGateway`) existed only to cross a package boundary — measurement showed the `sync ↔ events` cycle it was guarding against did not exist (`com.klabis.sync` imports nothing from `com.klabis.events`). The adapter is now a plain module-internal collaborator of `events`, holding `EventManagementPort`, `OrisEventDetailsReader` and `EventRepository` directly. The amendment below makes the module that owns the entity the home of every adapter.

3. **The identity mapping between a Klabis entity and its external counterpart is held only by the synchronisation record** (`SyncRecord`, via its `SyncTarget` and `ExternalReference`), never by either aggregate. `Event` carries no new external-identifier field beyond the `orisId` it already had. This matters most for an external identity that is composite (an ORIS person has both a person id and a club-membership id): the record can hold that pair without forcing either half onto the local aggregate.

4. **Synchronisation resources are addressed uniformly**, at `/api/{entityType}/{id}/sync…`, with `{entityType}` a path parameter constrained to the declared `SyncEntityType` values. One controller in the `sync` module serves every entity type; a new integration becomes reachable by adding an enum value and its adapter, with no new endpoints and no per-module duplication of the same four operations (state, synchronise now, acknowledge conflict, resolve conflict, reset).

An adapter declares what it can actually do — read/write each side, create on either side, whether its projections carry sensitive data — via `SyncCapabilities`, and maps both sides into one shared-shape **canonical projection** (`SyncProjection`) that the engine hashes and diffs without ever looking at the entities themselves. A field only Klabis owns is simply absent from the projection, so editing it is invisible to synchronisation by construction — see `design.md` D3 for the full reasoning, and the `backend-patterns` skill for the adapter/projection authoring contract.

**Three boundary decisions made during implementation, not anticipated in `design.md`:**

- **`@NamedInterface("sync.domain")` deliberately exports the whole `sync.domain` package**, not a narrowed subset. `SynchronizationPort`'s own method signatures already return and accept `SyncRecord`, `SyncTarget`, `SyncEntityType`, `ExternalReference` and `SyncResolution` — types that live in `domain`. Narrowing the named interface without also narrowing the port's signatures would not reduce what a caller depends on; it would just move the compile error from "cannot import the type" to "cannot call the port at all". This was reviewed and deliberately accepted, not an oversight left for later tightening.

- **`OrisEventSyncAdapter` was annotated jMolecules `@Application`, not `@SecondaryAdapter` (withdrawn, see the amendment).** The class holds two hexagonal roles at once: a driven adapter implementing `sync`'s `SynchronizationAdapter` port (called by the engine), and a driving adapter calling `events`' `@PrimaryPort` interface (`EventManagementPort`). jMolecules cannot express both on one class — `@PrimaryAdapter` and `@SecondaryAdapter` are mutually exclusive in the library's own layer predicates, and a `@SecondaryAdapter` may never reach a primary port. `@Application` is the classification that permits the primary-port access the module boundary (point 2 above) requires, while the dependency direction itself is unchanged and still correct.

- **The adapter's field-primitives dependency is a gateway with no sync-engine knowledge.** An interim fix put `@Lazy` on the adapter's import-port dependency to make a bean-construction cycle constructible (`OrisEventImportService` → `SynchronizationPort` → the adapter registry → the adapter → the import port, back) at the cost of fail-fast startup. Change `sync-followup-oris-import-cycle` replaced it by splitting the port along its two roles: the primitives the adapter calls (`readOrisFields`, `applyOrisSync`) moved to a dedicated `OrisEventFieldsGateway` implemented without any dependency on `SynchronizationPort`, while `OrisEventImportPort` keeps the orchestration (`importEventFromOris`, `syncEventFromOris`) and may keep depending on `SynchronizationPort`. The adapter never sees the orchestration bean, the cycle is gone, and wiring is eager again. OpenSpec change `relocate-oris-event-sync-adapter` has since folded that gateway into the adapter itself — `readOrisFields` became `readExternal` and `applyOrisSync` became `applyToLocal`, both now methods on `OrisEventSyncAdapter` — because the adapter had moved inside `events` and the gateway's sole purpose, crossing the package boundary, no longer applied. No cycle reappeared: the adapter still depends on `EventManagementPort` (a primary port) plus the plain `OrisEventDetailsReader` and `EventRepository`, and `OrisEventImportService` still reaches the sync engine only through `SynchronizationPort`.

**Consequences:**

- A future integration follows the same shape: an adapter in `application.sync` of the module that owns the entity, a projection type, capabilities declared honestly rather than implemented as throwing methods, the ORIS side behind secondary ports — and reaches the `sync` module only through its primary port, per ADR-001.
- `Event.syncFromOris` became the inward write the adapter's `applyToLocal` invokes, rather than the whole synchronisation path; its field-ownership merge behaviour for categories is unchanged.
- A conflict — a local edit to an ORIS-owned field that cannot be written outward — now blocks synchronisation and asks a human, instead of being silently overwritten. This is the one user-visible behaviour change (`design.md` D6).
- The `@NamedInterface("sync.domain")` decision is a precedent: the next module exporting a named interface should check whether its primary port's own signatures already force the interface wide before trying to narrow it. The `@Application` precedent is withdrawn by the amendment below.

**Amendment (OpenSpec change `move-business-logic-out-of-infrastructure`, D9):**

A `SynchronizationAdapter` has two halves. The local side (`readLocal`, `applyToLocal`, `createLocal`) loads the aggregate, maps the projection to domain calls and saves; that is application logic. The external side (`readExternal`, `externalVersion`, `applyToExternal`) is the ORIS HTTP client and its DTOs; that is technology. Holding both in one `@Application` class in `infrastructure.orissync` let application logic and the ORIS client mix, and some adapters called the client directly.

- `SynchronizationAdapter` implementations live in `<module>.application.sync` (`MemberSynchronization`, `EventSynchronization`, `EventRegistrationSynchronization`, `DisciplineSynchronization`), still in the module that owns the entity and still reaching `sync` and their own module through primary ports. They keep the local side, the projection records and the domain-to-projection mapping.
- The ORIS side is behind secondary ports declared next to them (`OrisMemberSource`, `OrisEventSource`, `OrisEventEntrySource`, `OrisDisciplineSource`), implemented in `infrastructure.orissync` as `@SecondaryAdapter` readers that call the ORIS client and map ORIS DTOs to the projection (an anti-corruption layer). ORIS business choices (maximum class fee, organizer fallback, event type resolution) stay on the application side.
- Application code depends on no ORIS client type. The sync listeners that trigger synchronisation stay in infrastructure as `@PrimaryAdapter`.
- The projection is stored by field, never by class name (`SyncProjectionCodec`), so moving the records between packages does not touch stored baselines. Projection hashes are pinned by tests.
- A source port returns raw ORIS-free data (`OrisEventData`, `OrisEventEntryData`, `OrisClubMembership`) when business choices exist, so they stay in the `*Synchronization` class, and returns the projection directly when the reader only translates fields (`OrisDisciplineSource`, `OrisMemberSource`). Readers: `OrisEventDetailsReader`, `OrisEventEntrySourceAdapter`, `OrisDisciplineSourceAdapter`, `OrisMemberSourceAdapter`.
- Write-time-only projection components carry `@SyncTransient` (`sync.domain`), honoured by `SyncProjectionCodec`, instead of `@JsonIgnore`, because the application layer has no Jackson dependency.
- ArchUnit enforces that `..application..` depends on no `com.dpolach.api.orisclient..` type. Amended 2026-12-12 with the final class and port names; the superseded `OrisEventSyncAdapter` / `@Application`-in-infrastructure text above is kept as history.

**References:** OpenSpec change `add-bidirectional-sync-engine` (`proposal.md`, `design.md` — D1–D19 — `tasks.md`), ADR-001 (primary-port-only cross-module dependency rule), `backend-patterns` skill.

## ADR-006: Tests substitute the `Clock` bean via `@TestBean`, not a `@Configuration` override

**Status:** Accepted — partially superseded by ADR-016 for domain objects (the bean override still applies to bean-injected code)

**Context:**

The `Clock` dependency-injection seam (`com.klabis.common.ClockConfiguration`) exists so application components read the current instant from an injected `Clock` rather than `Instant.now()`, letting tests control time. The `sync` engine's scheduled-scan and history-retention tests need a fixed, advanceable clock in a full Spring context.

Two approaches were tried and rejected. Registering a test `@Bean Clock clock()` under the production bean's name plus `spring.main.allow-bean-definition-overriding=true` works only by registration-order luck — the flag is also context-wide, silencing every accidental duplicate-bean definition, not just the clock — and moving the test config from a nested class to a shared `@Import` target already flipped the order once, letting the real `Clock.systemDefaultZone()` win silently. Marking the production bean `@ConditionalOnMissingBean` is order-safe only on `@AutoConfiguration` classes; `ClockConfiguration` is a plain component-scanned `@Configuration`, so the condition is evaluated in the same `ConfigurationClassPostProcessor` pass as an `@Import`ed test configuration and Spring's reference documentation explicitly states these conditions cannot be used reliably in a regular `@Configuration` class.

**Decision:**

`ClockConfiguration.clock()` stays a plain, unconditional `@Bean`. A test that needs to control time replaces it with Spring's bean-override infrastructure — `@TestBean` (the non-mock sibling of `@MockitoBean`, already used across the test suite):

```java
@TestBean(enforceOverride = true)
private Clock clock;

static Clock clock() {                       // factory name matches the field name
    return FixedClockTestSupport.fixedClock();
}
```

`@TestBean` replaces the target bean in the `BeanFactory` regardless of configuration registration order, needs no global override flag, and `enforceOverride = true` turns a missing production bean into a hard failure. The field is typed `Clock` because `@TestBean` matches the bean to replace by the field's type (and name), and the production bean is declared `Clock`; a test that needs the mutable API narrows the injected instance back to `MutableClock` (the factory returns one). `com.klabis.sync.fixtures.FixedClockTestSupport` holds only the shared `FIXED_NOW` constant and the `fixedClock()` factory body — it is not a Spring configuration.

**Partially superseded by ADR-016.** Replacing the `Clock` bean remains the correct way to control time for services that read it through injection, but it no longer controls the whole application: aggregates, value objects and domain-event factories cannot get a bean injected and read `com.klabis.common.ApplicationClock` instead, whose source is what the production `Clock` bean delegates to. A test that replaces the bean but also exercises a path that stamps a domain timestamp or domain event must therefore install the same source in `ApplicationClock` (`@FixedApplicationClock` or `ApplicationClock.useSource`) as well — otherwise the injected clock and domain time disagree silently.

**Consequences:**

- Clock substitution is deterministic and local to the test that does it; no context-wide flag, no reliance on evaluation order.
- The production configuration is untouched — no auto-configuration idiom retrofitted onto a hand-written `@Configuration`.
- A test opts in explicitly with a `@TestBean` field plus its static factory method; being on the classpath does nothing.
- The substitution covers bean-injected services only. This stays correct for the two sync tests (`SyncSchedulerTest`, `SyncHistoryRetentionJobTest`), which exercise bean-injected scheduling; everything that also reads domain time pins `ApplicationClock` instead (ADR-016).

**References:** OpenSpec change `sync-followup-clock-injection`, ADR-005 (the `sync` module this seam serves).

## ADR-007: Enum HAL-FORMS options are registered per request type via `HalFormsConfiguration.withOptions`

**Context:**

Enum-typed request properties (gender, driving licence group, deactivation reason, …) used to get their HAL-FORMS `options` from value lists hand-written in controllers. The lists drifted from the generated enums. The explicit per-request options (`klabisAffordWithOptions`) are stored in request attributes keyed by property **name** only, merged across all affordances of one response. Feeding automatically computed options through that channel leaks them into an unrelated affordance that has a property with the same name.

**Decision:**

`EnumOptionsAutoConfiguration` (`common.ui`, an `@MvcComponent`) scans the `*.infrastructure.restapi` packages (where the generated request DTOs live) for record classes at startup, finds enum-typed components (unwrapping `JsonNullable`, `Optional` and collections), and registers their `@JsonValue` values in declaration order through `HalFormsConfiguration#withOptions(Class, String, Function)`. Spring HATEOAS keys that registry by `(payload type, property name)`, so the options cannot collide across affordances. Per-request explicit options still take priority for filtered subsets (assignable authorities, adapter-supported sync resolutions).

**Consequences:**

- A new enum-typed request property gets inline options with no controller code. The frontend localises the values (see `x-hal-input-type`).
- Option order follows enum declaration order in the API spec, so the spec orders enum values for display.
- The record scan runs once per application context. `@MvcComponent` makes it part of every `@WebMvcTest` slice without an `@Import`.

**Superseded in part by ADR-024:** per-request explicit options are now passed as `HalFormsCustomization` to `klabisAfford` and are bound to the one affordance built with them; `klabisAffordWithOptions` no longer exists.

## ADR-008: Legal guardians are modelled by guardian groups; non-member guardians log in with `EXTnnnn`

**Status:** Accepted

**Context:**

A minor's legal guardian used to be a value (`GuardianInformation`) copied into the member record: one guardian per child, no account, data duplicated across siblings. The family group that existed next to it was exclusive (a user in at most one group) and treated the parent as a member of the group, so it could not express a child with two guardians from different households. Guardians who are not club members also need an account, while `common.users.user_name` is a `VARCHAR(7)` holding the registration number, and token customisation and account activation looked the member up by that username.

**Decision:**

1. `FamilyGroup` became `LegalGuardianGroup` (`members.legalguardiangroup`): owners are the guardians (`UserId`), members are minors (`MemberId`). A guardian may be in many groups, a minor in at most one, no two groups share the same guardian set, and the group name is generated from the guardians' surnames. `Member` knows nothing about guardians; it only sees them through the `LegalGuardianGroupPort` and `GuardianContactResolver`.
2. All find-or-create/merge logic lives in `LegalGuardianGroupService` (`setGuardiansOf`, `changeGroupGuardians`): move to an existing group with the same guardian set, else edit in place when all children move, else create a new group.
3. A guardian who is not a member is the separate aggregate `LegalGuardian` (`members.legal_guardians`, `id` = `common.users.id`). A user is a `Member` or a `LegalGuardian`, never both; an adult registration may take a guardian over, keeping the `UserId` and the login.
4. Non-member guardians log in with a generated `EXTnnnn` number from a dedicated DB sequence (`EXT0001`, `EXT0002`, ...), which has the shape of a registration number, so the column, login form and activation form stay unchanged.
5. Because a taken-over guardian keeps `EXTnnnn` as login, username no longer equals the registration number. The token customiser and activation verifier therefore look the member up by `UserId` (shared UUID). `findByRegistrationNumber(EXTnnnn)` must never be used to conclude "not a member".

**Rationale:**

Guardianship is a relation to the child; grouping by the exact guardian set shares it between siblings without errors for divorced or step families and keeps the group as the future anchor for guardian permissions. Reusing the registration-number format avoids schema and UI changes for logins; the lookup by `UserId` follows from the existing invariant `MemberId` = `UserId`.

**Alternatives considered:**

- Guardian relation per child without a group: rejected, the group is the intended place for future guardian permissions.
- Keeping exclusivity of guardians in groups: cannot model a child with two guardians from different households.
- E-mail as login: needs a wider column, collides on shared e-mails, and e-mail change would change the login.
- Assigning a registration number on promotion to member: changes the login of an existing user.

**Consequences:**

- The `EXT` code must never be issued to a real club; the series holds 9,999 numbers.
- Guardian numbers are not sent anywhere; an administrator communicates them (visible on the guardian profile).
- `data_incomplete` is not recomputed when guardians or their contacts change (except when a minor turns 18), an accepted staleness.

**References:** OpenSpec change `legal-guardians-via-groups` (`design.md` D1, D2, D4, D5), ADR-001.


---

## ADR-009: GDPR field encryption uses Spring Security `AesGcmBytesEncryptor` (AES-256-GCM)

**Status:** Accepted

**Context:** Sensitive fields (birth number, bank account) are encrypted at rest through `EncryptionService`. The previous implementation used `jasypt-spring-boot-starter` with password-based CBC encryption (no authentication of ciphertext).

**Decision:** `SharedEncryptionService` wraps `AesGcmBytesEncryptor.withPassword(password, salt)` from Spring Security Crypto, configured by `klabis.encryption.password` and `klabis.encryption.salt` (hex; env `KLABIS_ENCRYPTION_PASSWORD`, `KLABIS_ENCRYPTION_SALT`). Output is hex. Encryption stays non-deterministic (random IV); lookups use separate hash columns.

**Rationale:** GCM is authenticated encryption, so tampered ciphertext fails to decrypt. Spring Security Crypto is already on the classpath, which removes the jasypt dependency.

**Consequences:**

- Losing the password or salt makes stored values unreadable; both must be backed up.
- Ciphertext format differs from the jasypt one; there was no production data, so no migration exists.
- The password is the only real secret: the salt is not secret and only separates derived keys. Use a long random password (e.g. `openssl rand -base64 32`). `AesGcmBytesEncryptor.withPassword` derives the key with PBKDF2WithHmacSHA256, 600,000 iterations, 256-bit key (verified in spring-security-crypto 7.1.1); the count is a private constant and not configurable, so a weak password is not compensated by key stretching.
- The salt must be a non-empty, even-length hex string (generate with `openssl rand -hex 16`); the application fails at startup otherwise. The example salt in dev configs (`.env.example`, run scripts, test properties) is public and must never be reused in a deployed environment.

## ADR-010: Relationship-based authorization over a per-request permission snapshot

**Status:** Accepted

**Context:**

Authorization used global authorities (`MEMBERS:MANAGE`, `EVENTS:MANAGE`, …) plus one hard-wired relation, "the target is me" (a dedicated owner annotation, replaced by self-grants in ADR-013). The club needs permissions that hold only over specific targets and that come from relationships — a legal guardian over their children (ADR-008), owners of a group over its members — with more to follow. At the same time the authorities were a JWT claim frozen at login, so a revoked permission kept working until the token expired, and relationship-derived permissions change whenever a group changes, so they cannot live in a token at all. The decision was also taken in four different places with separate code: `HasAuthorityMethodInterceptor`, `HalFormsSupport` (affordances), field security, and imperative checks in controllers (`CurrentUserData.hasAuthority`, `canManage…` flags). `Authority.Scope` (`GLOBAL` / `CONTEXT_SPECIFIC`) existed but had no runtime effect.

**Decision:**

1. **An authority describes its target and its grant forms.** `Authority` carries `targetType` (`MEMBER`, `EVENT`, `NONE`) and `grantForms` (`ALL` = may be held over everything, including targets created later; `SPECIFIC` = may be held over specific targets). Assignable in the permissions dialog ⇔ `ALL` (minus standard authorities and `SYSTEM_ADMINISTRATOR`); derivable from a relationship (`Authority.holdableOverTargets()`) ⇔ `SPECIFIC`. Whether a `SPECIFIC` authority is also delegatable to others is a separate matter: each kind of group lists explicitly what it delegates (`FreeGroup.delegatableAuthorities()`, `LegalGuardianGroup.delegatedAuthorities()`), and the event coordinator authorities come from the coordinator relationship alone. An administrator authority is `{ALL}`-only and can never be delegated. `Authority.Scope` and `AuthorizationPolicy.checkGlobalAuthorityNotGrantedViaGroup` are removed.
2. **Grants are united into an immutable per-request snapshot.** `AuthorizationSnapshot` holds `overAll` (from `PermissionService`, plus standard authorities) and `overTargets` (the union of all `RelationshipSource` beans — an SPI in `common.authorization` that any module implements in its `infrastructure`, querying its own repositories per ADR-001). `has(A, t) = A ∈ overAll ∨ t ∈ overTargets[A]`. A source's grant is accepted only for a `SPECIFIC` authority whose `targetType` matches, so a misbehaving source cannot hand out an administrator authority. The snapshot is carried by the authentication: the resource server builds a new `KlabisJwtAuthenticationToken` per request, and the token memoizes a supplier that calls `AuthorizationSnapshotLoader` on the first authorization question, so every decision in a request sees one permission set without a request-scoped bean; requests that ask nothing pay nothing. `AuthorizationSnapshotProvider.current()` reads the snapshot from the current authentication. Each source returns all grants of a user in one query. Without an authenticated user (listeners, scheduled jobs) the snapshot is empty and nothing is granted.
3. **Tokens stop carrying authorities.** User access tokens no longer have an `authorities` claim; `KlabisJwtAuthenticationToken.getAuthorities()` returns the snapshot's `overAll` (memoized), so Spring's own `hasAuthority` SpEL stays consistent with the evaluator and a grant or revocation applies on the user's next request. `client_credentials` tokens (no `user_id`) keep their scope-derived authorities and have no targeted grants.
4. **One evaluator answers every authorization question.** `AuthorizationEvaluator` is used by method security (`HasAuthorityMethodInterceptor`), affordances and link filtering (`HalFormsSupport`), response-field visibility (`SecuredBeanPropertyWriter`), request-body field checks (`RequestBodyFieldAuthorizationAdvice`), HAL-FORMS property `readOnly`, and application code (`has(authority)`, `has(authority, target)`, `isSelf(target)`, and `targetIdsOf(authority, targetType)`, which returns the ids of the targets the user holds an authority over so list queries can be restricted to them, e.g. DRAFT events of coordinated events). The rule for an element guarded by `authorities = [A1..An]`, and the targets the operation identifies (`t_Ai` is the target of the kind of `Ai`'s `targetType`) is:

   ```
   allowed ⇔ ∃ Ai: (t_Ai present ? has(Ai, t_Ai) : hasOverAll(Ai))
   ```

   Field rules are expressed only with `@HasAuthority`, `@TargetId` and `@ReadAuthority`; SpEL `@PreAuthorize` on fields is not supported. The target is declared by `@TargetId(TargetType.X)` on a path parameter or record component (spec: `x-klabis-target-id: X`); `@HasAuthority` takes a list (any of). `AuthorizationArchitectureTest` (ArchUnit) forbids reading the security annotations or `Authentication.getAuthorities()` outside `common.authorization` and `common.security`.

```mermaid
flowchart LR
    PS[PermissionService] -->|grants over everything| LD[AuthorizationSnapshotLoader]
    RS[RelationshipSource beans] -->|grants over targets| LD
    LD -->|once per token| TOK[KlabisJwtAuthenticationToken]
    TOK -->|snapshot of the request| SP[AuthorizationSnapshotProvider]
    SP --> EV[AuthorizationEvaluator]
    EV --> MI[HasAuthorityMethodInterceptor]
    EV --> HF[HalFormsSupport affordances and links]
    EV --> FS[field security and request-body advice]
    EV --> APP[controllers and postprocessors]
    TOK -->|overAll as getAuthorities| SPR[Spring method security]
```

**Rationale:**

"Global" becomes simply a grant over every target of a kind, so one model covers administrators, owners and delegates, and the same authority (e.g. `EVENTS_REGISTER_MEMBER`) can be held both ways. Loading permissions per request is what makes revocation immediate; memoizing them makes "one permission set per request" true by construction. A single code path makes an offered action always one the user may perform — parity between separate implementations cannot drift because there is only one.

**Alternatives considered:**

- *Separate enums for global and targeted permissions* (D1): rejected — the same authority must be holdable over everything and over specific targets.
- *Eager snapshot load in `AccountStatusValidationFilter`* (D2): wastes the relationship queries on the many requests that never ask an authorization question.
- *Per-check queries `check(user, A, target)`* (D2): N queries for a list and no single-set guarantee within a request.
- *A materialized grants table maintained by domain events* (D2): risk of drift and a backfill for every new relationship kind.
- *Keep global authorities in the token, load only targeted grants per request* (D4): revocation would still wait for token expiry, and two sources with different freshness break "one set per request".
- *Keep the separate code paths and add a parity test* (D5): parity tests only cover the cases someone thought of.
- *An external authorization engine (SpiceDB, OpenFGA)*: the club has hundreds of members and few relationship kinds; an in-process model is sufficient.

**Consequences:**

- An authenticated request that asks an authorization question costs 1 + N(sources) queries; volume is bounded by club size.
- Application code never reads authorities itself: it injects `AuthorizationEvaluator` (`CurrentUserData` carries no authorities). The ArchUnit rule fails the build otherwise.
- A Spring `@PreAuthorize("hasAuthority(...)")` on a method sees only grants over everything; anything that may be held over a target must go through `@HasAuthority` + `@TargetId` or the evaluator.
- Event coordinators are not special-cased in controllers: `EventCoordinatorRelationshipSource` grants them `EVENTS_EDIT` and `EVENTS_MANAGE_REGISTRATIONS` over the events they coordinate (SPECIFIC, EVENT), and operations list those beside `EVENTS_MANAGE` / `EVENTS_REGISTER_MEMBER`. `EVENTS_MANAGE` deliberately stays ALL-only — it guards catalogue operations with no event to name. Coordinators run the lifecycle of their own event: `publishEvent` and `cancelEvent` accept `EVENTS_EDIT` over the event beside `EVENTS_MANAGE`, and a coordinator also sees their DRAFT events. Changing an event's coordinators (`UpdateEventRequest.coordinators`), creating events, ORIS import and synchronisation stay `EVENTS_MANAGE` only, so the coordinator role cannot propagate itself.
- A new delegated authority needs `SPECIFIC` in its `grantForms`, a `RelationshipSource` producing its grants, and `x-klabis-target-id` on the operations it guards (`validate.mjs` requires a target of the matching type).
- Tests build a token carrying a fixed snapshot through `@WithKlabisMockUser(authorities = …, targetGrants = @TargetGrant(...))`; `@WebMvcTest`s need no database.
- After a rollback to a version that reads the claim, users must log in again, because tokens issued by this version lack it.

**References:** OpenSpec change `rebac-2-target-authorization` (`design.md` D1, D2, D4, D5), ADR-001, ADR-008.

## ADR-011: Group ownership is the relationship authority `GROUPS:OWNER`; free group operations are guarded declaratively

**Status:** Accepted

**Context:**

Free group operations were owner-only through a check inside the `FreeGroup` aggregate (`requireOwner(actingMember)`), invisible to the method guard and the affordances. Resolving a suspension blocker needs a user with `MEMBERS:MANAGE` who is not an owner to add an owner to, or dissolve, any free group. The aggregate check also left a gap: `invite` had no owner check, so any member could invite through the API.

**Decision:**

1. **Ownership is a relationship grant.** `Authority.GROUPS_OWNER` (`GROUPS:OWNER`, target type `GROUP`, `SPECIFIC` only) is derived per request (ADR-010) for the owners of every group type: free group owners (`FreeGroupRelationshipSource`), trainers (`TrainingGroupRelationshipSource`) and legal guardians (`LegalGuardianGroupRelationshipSource`). All group types share one table, so a group id is unique and one `TargetType.GROUP` serves all. It is never assignable (not `ALL`) and never delegatable (free groups delegate only MEMBER-typed authorities).
2. **Powers mostly on free groups.** Free group operations declare it in the spec: `updateGroup`, `removeGroupOwner`, `inviteMember`, `cancelInvitation` require `GROUPS_OWNER`; `addGroupOwner` and `deleteGroup` accept `[MEMBERS_MANAGE, GROUPS_OWNER]`; all on the group id with `x-klabis-target-id: GROUP`. On training groups `GROUPS:OWNER` allows viewing the group and its trainees and moving them (`getTrainingGroup`, the list of the trained groups and the move operation); adding and removing trainees, editing and deleting the group keep `GROUPS:TRAINING`. Legal guardian group operations keep their guards; for them the grant only replaces imperative "is guardian" checks.
3. **Two operations stay imperative.** `removeGroupMember` (the member themselves or `has(GROUPS_OWNER, group)`: owner-visibility needs a MEMBER target and an operation has a single target parameter) and `getGroup` (owner, member, or `MEMBERS_MANAGE`, also without a member profile).
4. **Authorization leaves the aggregate.** `FreeGroup` loses `requireOwner` and its actor parameters and keeps only domain rules (a promoted owner must be a current member; the invitee accepts or rejects their own invitation). Owner templates are offered by `klabisAfford`, so a `MEMBERS:MANAGE` holder automatically gets exactly `addGroupOwner` and `deleteGroup`.

**Rationale:**

One declarative mechanism means the guard, the affordances and the spec cannot disagree, and the admin override is one more entry in the authority list instead of a parallel code path.

**Alternatives considered:**

- *Separate admin-only endpoints with `MEMBERS_MANAGE`*: two endpoints and two templates for one action; the frontend would have to choose between them.
- *Keep the aggregate check and let the service also allow `MEMBERS_MANAGE`*: the rule would be duplicated in the service and the postprocessor, and the aggregate would need actor-free variants just to bypass its own check.

**Consequences:**

- A `MEMBERS:MANAGE` holder may add an owner to, read, or dissolve any free group at any time, not only while suspending a member (same trust level as managing all members).
- A non-owner gets the generic method-security 403 instead of a group-specific problem type; `GroupOwnershipRequiredException` is gone.
- A promoted or removed owner gains or loses the powers on the next request.

**References:** OpenSpec change `resolve-group-ownership-on-suspension` (`design.md` D1), ADR-010.

## ADR-012: Errors are identified by `/errors/{name}` types with named parameters; the frontend words them in Czech

**Status:** Accepted

**Context:**

Every error the SPA showed was English or technical: the exception's English sentence (often with an ID inside) went into `detail`, pages rendered `error.message` (`HTTP 404 (Not Found)`), and `ChangePasswordDialog` matched an English substring of `detail`. The `type` was `about:blank` or one of three ad-hoc styles. The application is Czech-only and the SPA is its only API client.

**Decision:**

1. **The backend says what went wrong, the frontend words it.** A problem detail carries a relative RFC 9457 `type` `/errors/{error-name}` (kebab-case) plus the values the text needs as top-level extension properties — names, labels, dates (ISO-8601) and amounts (`{amount, currency}`), never identifiers. `detail` stays English and developer-facing. The Czech templates live in `labels.ts` (`labels.errorTypes`), next to the rest of the UI language.
2. **`UserFacingError` is the opt-in contract** (`common.exceptions`, framework-free): `errorType()` (default: the class name without `Exception`, kebab-cased; override when one class covers several rules, and list them in `errorTypes()`), `messageParameters()` and an optional `field()`. The five bases (`BusinessRuleViolationException`, `ConflictException`, `ResourceNotFoundException`, `InvalidDataException`, `AuthorizationException`) keep owning the HTTP status; `MvcExceptionHandler` and `UserFacingErrorResponses` turn a `UserFacingError` into the type, parameters and `field`. A parameter must not be named `type`, `title`, `status`, `detail`, `instance` or `field`. Generic types (`validation-failed`, `invalid-request`, `not-found`, `conflict`, `forbidden`, `unexpected`, …) live in `CommonErrorTypes`; internal checks (`Assert`, `IllegalArgumentException`/`IllegalStateException`) become `/errors/invalid-request` with a fixed detail and the raw message only in the log.
3. **`field()` is a deliberate shortcut.** An error bound to one form field returns the request property name itself, so modules without an advice of their own need no handler for it. A reflection test per module checks that each such name is a record component of the generated request DTO, so a spec rename fails the build. Errors whose input is shared by several forms carry no field.
4. **Names are resolved where a port is at hand.** A domain exception that only knows an identifier is handled in a module advice (`@Order(HIGHEST_PRECEDENCE)`) that resolves the name through a port the module already has (`MembershipFeesExceptionHandler`, `FinanceExceptionHandler` via `Members`, `GroupsExceptionHandler` via `MemberNameLookup`, implemented in `members`) and adds it as a parameter. A name that cannot be resolved — or a lookup that fails — is left out, never replaced by the identifier; the Czech template has a wording without it. Authorization runs before the controller body, so an unauthorised caller never reaches a name lookup.
5. **The OpenAPI spec holds the shared list.** `ErrorType` in `docs/openapi/spec/_shared/problem.yaml` enumerates every type, with a comment on parameters, field and status. `ErrorTypeCatalogueTest` requires that every emitted type is in the enum and every enum value is emitted, and that every concrete subclass of the five bases implements `UserFacingError`. The frontend generates a union from the enum, and `labels.errorTypes: Record<ErrorType, …>` makes a type without a Czech text a compile error.
6. **The frontend parses a problem detail once**, in `authorizedFetch`, into `ApiError` (`status`, `type`, `detail`, `field`, `fieldErrors`, `errors`, `params`). `describeError`, `HalFormsForm`, `ErrorDisplay` and the special cases (`/errors/incorrect-current-password`, `/errors/admin-lockout`, the suspension 409) read those fields and never a response body. An unknown type falls back to a Czech text by status.
7. **Bean validation is the exception.** Its messages are generic constraint texts, so the locale resolver is fixed to `cs` and the bundled Hibernate Validator Czech messages are sent as `fieldErrors`/`errors`/`parameterErrors` without constraint-code prefixes; hand-written `message=` texts are Czech.

**Rationale:**

One place owns the UI language, the type is a standard RFC 9457 member rather than a custom code property, and the frontend can format dates and amounts the Czech way. Forgetting any of the three touch points (exception, spec enum, `labels.ts`) fails a backend test or `tsc` instead of silently showing a generic text.

**Alternatives considered:**

- *Czech texts in the backend* (message catalogue or hard-coded): rejected — splits the UI language between two code bases.
- *A hybrid of backend text plus code*: rejected — two mechanisms for one thing.
- *Each consumer parses the body*: rejected — four parsers with their own fallbacks.

**Consequences:**

- A new user-facing error touches the exception, `problem.yaml`, a test and `labels.ts` (see `backend-patterns`, `domain-layer.md`).
- An exception that is not user-reachable can stay on the generic fallback if it does not extend one of the five bases; extending a base obliges it to implement `UserFacingError`.
- `/errors/*` types are relative URIs and need not be dereferenceable.

**References:** OpenSpec change `show-error-messages-in-czech` (`design.md` D1–D9), ADR-001, `backend-patterns` skill.

## ADR-013: Owner access is a self-grant; an operation may identify several targets of different kinds

**Status:** Accepted

**Context:**

ADR-010 left one hard-wired relation outside the relationship model: "the target is me", expressed by an owner annotation on operations and fields and answered by a second branch of the evaluator rule. It worked only for members, forced a second target-discovery path on records (the single UUID-convertible component, collections of owners), and could not say what the owner may do: being the owner opened everything the element offered. Legal guardians already got their rights over minors as relationship grants, so the same data was reachable by two unrelated mechanisms.

**Decision:**

1. **The owner holds authorities over themself.** `SelfRelationshipSource` (members) is a `RelationshipSource` granting the user, over their own `MemberId`, exactly what an owner may do: view the profile, edit it (not a minor), register for events (members), choose the membership fee type (adult members). An element is open to the owner by listing the relevant `SPECIFIC` authority next to the administrator authority; nothing in the evaluator knows about owners. Age-dependent grants are evaluated per request, so they start on the 18th birthday without intervention.
2. **An operation identifies one target per kind.** Several parameters may carry `@TargetId`, at most one per `TargetType`; each listed authority is checked over the target of its own kind (`x-klabis-target-id` on several path parameters; the spec validator requires one parameter per kind demanded by the listed `SPECIFIC` authorities). A response record supplies a single target through its `@TargetId` component.
3. **Removed:** the owner annotation and spec extension, the owner branch of `AuthorizationEvaluator.isAllowed`/`isAllowedOver`, the implicit member target of records and the collection-of-owners target. `AuthorizationEvaluator.isSelf` stays for presentation decisions only (hiding the account link on one's own profile, listing one's own account first).

**Consequences:**

- Who may do what to their own data is visible in `SelfRelationshipSource` and in the spec's authority lists, not in an implicit rule.
- A new owner capability is a new authority plus a line in `SelfRelationshipSource`; it cannot silently widen an element that merely was open to the owner.
- Code deciding on "is this me" for authorization purposes is a bug: ask `has(authority, target)`.
- An operation's declared authorities can be too broad for part of what it does. `EventRegistrationController.getRegistration` with `newRegistration=true` therefore also checks `has(EVENTS_REGISTER_MEMBER, member)` inline: the declared `EVENTS_MANAGE_REGISTRATIONS` over the event admits coordinators, but the defaults expose the name and SI card of any member, so registering rights over that member are required.

**References:** OpenSpec change `replace-owner-visible-with-contextual-authorities` (`design.md` D1, D2, D6), ADR-008, ADR-010.

## ADR-014: Notifications are integrated through domain events, fanned out on write, with auto-registered type handlers

**Status:** Accepted

**Context:**

Several modules will want to tell users something (a balance drops below zero, later event or group news), by feed, push and e-mail, honouring per-user settings and redirecting a minor's notifications to their legal guardians. The `notifications` module has to learn about these happenings without every producing module learning about notifications, and a new notification type must not mean editing shared code.

**Decision:**

1. **Event-based integration.** A producing module publishes a plain domain event about its own domain (`finance.MemberAccountBalanceChanged`). The `notifications` module depends on the producer: a listener (`@ApplicationModuleListener`, `notifications.infrastructure.types`) passes it to the type's domain handler, which decides whether a notification is due, and calls `NotificationPort.notify`. Producers never call a notifications API and never see the notification types.
2. **Fan-out on write.** One stored `Notification` per recipient, created when the event happens. The addressee (whom the notification is about) is set at creation and stored; when it is a minor, `NotificationService` stores a `copyFor(guardian)` per legal guardian, which keeps the minor as the addressee. Channel decisions use the addressee's settings; read state lives on the record. Delivery (push, e-mail) runs in separate listeners reacting to `NotificationCreated`.
3. **Auto-registered type handlers.** A notification type is a domain subtype of `Notification`, a `NotificationTypeHandler` (`notifications.domain`: metadata and the rule deciding when a notification is due, registered as a bean in `NotificationsConfiguration`), a `NotificationTypeMapper` (`notifications.infrastructure.types`: stored attributes, template variables, link), a listener for the producer event and six templates in `templates/notifications/{type key}/`. `NotificationTypeRegistry` collects handlers and mappers and fails the start on a duplicate type key or a handler without a mapper; feed, settings, delivery, persistence and REST pick the type up through it. The memento stores one table with a `type` discriminator and the subtype's attributes as JSON.

**Consequences:**

- A new type touches no shared code and no schema; `NotificationTemplatesTest` fails when a registered type lacks a template.
- The notifications module depends on the producers' events and on the owning module's generated `*Api` (for links), so that module's `infrastructure.restapi` needs a `@NamedInterface` (`finance.rest`). *Superseded by the 2026-12-12 amendment below and ADR-018: `restapi` packages carry no `@NamedInterface`.*
- A user who gains a role later does not see older notifications; with 200 to 300 users the storage volume is negligible.
- Listeners run after the producer commits, so a failing or slow handler or SMTP server never holds the producer's transaction.

**Alternatives considered:**

- A notifications API called by producers: couples every producer to notifications and to the recipient rules.
- A global event log filtered at read time: needs separate per-user read state and shows old events to users who gain a role later.
- A closed `NotificationType` enum or a table per subtype: every new type would edit shared code or the schema.

**Amendment 2026-12-12:** the mappers moved to `notifications.application` and no longer build links. Per-type link construction lives in `notifications.infrastructure.rendering` (`NotificationLinkBuilder`, one per type) as plain string paths pinned against the generated `*Api` constants by `NotificationLinkPathsTest`, so the module no longer needs the owners' `@NamedInterface` on `infrastructure.restapi`. Handlers are looked up through `NotificationTypes`; `NotificationTypeRegistry` indexes mappers only. The e-mail link prefix is read from configuration (`klabis.notifications.base-url`) by the renderer.

**Amendment 2026-12-22:** every handler declares a `NotificationCategory` (`notifications.domain`), and the push/e-mail settings, their defaults and the feed filter work per category; the label, display order and `ChannelDefaults` moved from the handler to the category. Categories are a closed enum, so a new category is a change of shared code; types stay open, and a new type only picks one of the existing categories (OpenSpec change `review-dp03-notification-settings`, `design.md` D1).

**Amendment 2026-12-30:** how a listener reaches its handler is fixed by ADR-023.

**References:** OpenSpec change `introduce-notification-feed` (`design.md` D1, D3, D4, D8, D12), ADR-001, `backend-patterns` skill (`references/notification-types.md`).

## ADR-015: Tags are a generic `common.tagging` component; attaching is authorised by `TAGS:ASSIGN`

**Status:** Accepted

**Context:**

Trainers mark events and manual calendar items as meant for their training group, and the calendar's "Moje skupiny" shows those items to the group's members and their legal guardians. Training groups live in `groups`; `events` and `calendar` do not depend on it and should not start to. Calendar items created from an event must show the event's tags without synchronisation, and later tag kinds (custom tags, other object types) should need no new relation.

**Decision:**

1. **Generic component in `common`.** `common.tagging` owns `Tag` (name, object types, `TagSource` = kind + id of the defining object, at most one tag per source) and the attachments (`common.tag_attachments`: tag id, `TaggableType`, opaque object id). Attachments are rows outside every aggregate; the component never loads the tagged object, and the owner calls `detachAll` when it deletes one. `events` and `calendar` depend only on `TaggingPort`; an event calendar item reads its event's tags (`EVENT`/event id).
2. **Sources own their tags.** The module that owns the source defines, renames and removes its tag in the same transaction as its own change (`TrainingGroupManagementService` → `defineTag` / `renameTagOf` / `removeTagOf`). There is no other writer of the tag name.
3. **Attaching is an ADR-010 authority.** `TAGS:ASSIGN` with target type `TAG` (`ALL` + `SPECIFIC`). Trainers get it over their groups' tags through `TrainingGroupRelationshipSource`; administrators get it over all tags in the permissions dialog. `TaggingService.assignableTags(type)` is the single place that computes what the caller may attach, and `changeTags(ref, selected)` replaces only the assignable part of the object's tags, so tags the caller may not attach survive.
4. **Imperative affordance gate (exception to ADR-010's declarative guard).** The tag operations (`PUT …/tags`), `listTags` and the root `tags` link carry no `x-klabis-authority`: the target is a set of tags and `TAGS:ASSIGN` is `SPECIFIC`-holdable, which the bundle validator allows only with a single `TAG` target id. The service, the postprocessors offering `changeEventTags` / `changeCalendarItemTags` and `listTagOptions?assignable=true` all decide through `assignableTags`, so an offered action is always one the user may perform. Each manual gate carries a one-line "why" comment.
5. **Followed tags through an SPI.** `TagFollowerSource { tagsFollowedBy(UserId) }` is implemented by `groups` (trainee, trainer, wards' groups via `LegalGuardians.wardsOf`); `TaggingPort.tagsFollowedBy` unions the beans. The calendar asks only the tagging component.

**Consequences:**

- A new taggable object type is a new `TaggableType` constant; a new tag kind is a new source kind with its owner calling the definition methods. No new tables, no new read endpoint (`listAssignedTags` is generic).
- `events` and `calendar` stay independent of `groups`; ORIS import and synchronisation leave tags alone by construction.
- The imperative checks need their own tests per endpoint (trainer, administrator, coordinator without a tag, outsider); `TaggingServiceTest` covers the rule itself.
- A `GROUPS:TRAINING` holder can make themself a trainer and so tag for that group; accepted, managing training groups is a trusted role.

**Alternatives considered:**

- `Event.recommendedGroups: Set<TrainingGroupId>`: `events → groups` and `calendar → groups` dependencies, nothing reusable.
- Tags stored inside `Event` and `ManualCalendarItem`: a table and mapping per taggable type, and event calendar items would need tag synchronisation through new domain events.
- An SPI `canAssign(tag, user)` implemented by groups: a second authorization mechanism beside ADR-010 that the evaluator, affordances and field security do not know.
- Per-tag `PUT`/`DELETE …/tags/{tagId}` guarded declaratively: a cleaner guard, but a checkbox dialog would issue several requests; can be added later without changing the model.

**References:** OpenSpec change `recommend-events-to-training-groups` (`design.md` D1–D6, D9, D10), ADR-010, ADR-011.

## ADR-016: ApplicationClock is the single process-wide source of application time

**Status:** Accepted

**Context:**

Only about a fifth of the backend read the current time through the injected `Clock` bean; the rest called `Instant.now()` / `LocalDate.now()` directly. Aggregates, value objects and domain-event factories cannot get a bean injected, so registration deadlines, event completion, coming of age, invitation and audit timestamps could not be driven by a controlled clock — which blocks `tm-03-time-travel-clock`. Two sources of "now" that can drift apart (beans on the injected clock, domain objects on `Instant.now()`) is also the classic way unit tests become non-deterministic.

**Decision:**

1. **One process-wide source.** `com.klabis.common.ApplicationClock` exposes static `instant()`, `today()`, `asClock()`, `useSource(Clock)`, `useDayOffset(long)` and `reset()`. The source defaults to `Clock.systemDefaultZone()`, so production behaviour is unchanged; `useSource` replaces it for tests; `useDayOffset` installs the system clock moved forward by whole calendar days in the system zone (time of day preserved across DST, `0` = plain system clock) and is used by the `time-travel` profile (`tm-03`).
2. **Domain objects call `ApplicationClock`, beans inject `Clock`.** `ClockConfiguration.clock()` returns `ApplicationClock.asClock()`, a delegating `Clock` that reads the current source on every call. A bean injecting `Clock` and a domain object calling `ApplicationClock` therefore never disagree.
3. **Tests pin the source.** `@FixedApplicationClock("2026-06-15T10:00:00Z")` (`com.klabis.common`, test support) installs a fixed source in `beforeEach` and resets it in `afterEach`; it works on a method or a test class and takes `zone = "Asia/Tokyo"` when the date line matters. `ApplicationClockTest` and `FixedApplicationClockExtensionTest` guard the semantics and the no-leak guarantee.
4. **A bean override only covers beans.** A Spring test that replaces the `Clock` bean with `@TestBean` (ADR-006) controls bean-injected code only; domain objects keep reading `ApplicationClock`. If the exercised path also creates domain timestamps or domain events, install the same source in `ApplicationClock` (the annotation, or `ApplicationClock.useSource`) as well. `SyncSchedulerTest` and `SyncHistoryRetentionJobTest` exercise bean-injected scheduling only and stay as they are.
5. **Category C stays on real time.** Password setup tokens and their cleanup, `CalendarFeedToken`, `NotificationDevice`, `CustomMetricsTrackingAspect` and the GDPR `BirthNumberAccessedEvent` deliberately read the real system clock. Where the reader is infrastructure code, the application layer reads it and hands it over (point 9). `ApplicationClockArchitectureTest` enforces that every other direct `now()` and every `Clock.systemDefaultZone()` / `Clock.systemUTC()` is gone (allow-list in tm-01 design D3).
6. **The iCal `DTSTAMP` stays on real time.** `DTSTAMP` states when the feed file was really generated (a technical timestamp), so the application service behind `IcalFeedPort` reads it and returns it with the feed (`generatedAt`), see point 9; the schedule window of the feed follows application time through the injected `Clock`. `CalendarFeedToken` stays on real time too.
7. **Audit dates follow application time.** `JdbcConfiguration` registers a `DateTimeProvider` over the injected `Clock` for `@EnableJdbcAuditing`; without it Spring Data would stamp `@CreatedDate` / `@LastModifiedDate` of every memento from the system clock inside its own `CurrentDateTimeProvider`, which the ArchUnit rule cannot see. A memento's "changed at" column is therefore an audit field (`@LastModifiedDate`), filled on save and only read by the code (e.g. `SystemSettingMemento.updatedAt`). Creation stamps of mementos with a natural key set before insert (`blockedAt` of a registration block, `charged_at` of a yearly fee charge marker) follow the same rule: `@CreatedDate`, with the memento implementing `Persistable` (`isNew = true` on insert) so auditing treats the row as new, and inserted through `JdbcAggregateTemplate` because auditing runs only through Spring Data. Adapters never receive or read a stamp.
8. **Infrastructure never reads time.** A class stereotyped `@PrimaryAdapter` or `@SecondaryAdapter` (listeners, schedulers, controllers, link processors, repository adapters) uses no `Clock`, no `ApplicationClock` and no `now()`, with no exception list. "Today" is resolved in an application service (which injects `Clock`) or in the domain (`ApplicationClock`), and only the resolved value crosses the port: schedulers call date-less port methods, controllers and link processors take default windows (current month, "today to +1 year") from one application or domain definition so link URLs stay unchanged, and query filters with relative periods arrive as absolute ranges. Defaults of commands (`occurredAt`, currency, region) are resolved in the service. `JMoleculesArchitectureTest` enforces it: adapters must not depend on `java.time.Clock` or `ApplicationClock` and must not call `java.time` `now(..)`.
9. **Real time is read in the application layer.** Category C values reach an adapter as arguments: `IcalFeedPort` returns the feed with `generatedAt` for `DTSTAMP`, and the password setup token adapter gets `now` from its caller (`deleteExpiredTokens(now)`; `TokenCleanupJob` only calls `PasswordSetupService.cleanupExpiredTokens()`). The `ApplicationClockArchitectureTest` allow-list names these application classes (`PasswordSetupServiceImpl`, `IcalFeedService`), not infrastructure ones.

**Consequences:**

- Registration deadlines, excuse windows, event completion, age/coming-of-age, invitation and audit timestamps and domain-event `occurredAt` are all controllable from one place; `tm-03` only has to install its shifted source.
- Domain classes depend on a static (global) source of time. Accepted knowingly: `Instant.now()` was the same global state, only not controllable, and threading `now`/`today` through ~35 aggregates and ~430 call sites was rejected for its conflict cost (design D1, options b and c).
- A test that calls `useSource` directly, or that replaces the `Clock` bean, owns its own cleanup; the extension resets after each test.
- A newly added direct `now()` or a second system clock fails the build instead of silently escaping application time, and so does any time access from an adapter.
- Time-dependent rules of triggers and adapters are testable at the application or domain level under `@FixedApplicationClock`, without invoking the scheduler or controller.

**References:** OpenSpec changes `tm-01-refactor-clock-injection` (`proposal.md`, `design.md` D1–D4, `tasks.md`) and `move-business-logic-out-of-infrastructure` (`design.md` D1–D3, D7; points 8 and 9), ADR-017, ADR-006 (bean override of the `Clock` bean), `backend-patterns` skill (`references/testing-guide.md`).

## ADR-017: Infrastructure holds technology adapters only

**Status:** Accepted (amends ADR-005)

**Context:**

An audit of `..infrastructure..` found about 40 classes with application logic: schedulers and listeners that select, loop and save, controllers that decide access or assemble a view from several ports, cross-module adapters that hold domain rules, and classes that read time. The rules already pointed the other way (a controller depends only on primary ports, ADR-001, ADR-016), but ArchUnit did not catch it: jMolecules classifies a class only by annotation on the class or its package, and `ensureHexagonal()` skips dependencies on unclassified classes. Most `*Repository` interfaces and many triggers carried no stereotype, so a listener using a repository went unnoticed.

**Decision:**

1. **Triggers delegate.** A listener, scheduler or job delegates to one primary-port method; the application service owns the selection, the loop, per-item error isolation and the saves. A controller maps the request, makes the port call(s) of the operation, maps the response and builds HAL links. Triggers are `@PrimaryAdapter`. A listener keeps `@ApplicationModuleListener`, so transaction and async semantics are unchanged.
2. **A viewer-dependent read takes the viewer and returns a view.** Where a controller decided access or combined several ports, the application port takes the acting user or member and returns a view record. The service asks `AuthorizationEvaluator` (ADR-010) and throws the same exception types as before, so status codes and error types (403/404) do not change. Inline rules become domain predicates.
3. **Implementations of another module's port, and data bootstraps, live in the application layer.** A class that only connects a foreign port to its own module's core (suspension blockers, guardian cascade, activation contact verifier, group participants) is an application service in `<module>.application`. Data bootstraps (`BootstrapDataInitializer`) live in `<module>.application.bootstrap`, outside the `application` named interface, so they are not public API. `SynchronizationAdapter` implementations follow ADR-005 as amended.
4. **Classification comes from jMolecules stereotypes, not names.** Every class in `..infrastructure..` is a `@PrimaryAdapter` or `@SecondaryAdapter`, on the class or via `package-info.java` (`restapi`, `listeners`, `scheduler` primary; `jdbc` secondary); `@Application` is not allowed there. Every Klabis interface a `@SecondaryAdapter` implements is a `@SecondaryPort` or `@Port`. With that in place `ensureHexagonal()` reports a primary adapter touching a repository. `..application..` does not depend on the ORIS client (`com.dpolach.api.orisclient..`), and adapters do not read time (ADR-016). The rules live in `JMoleculesArchitectureTest`; violations that predate them were tracked by a frozen ArchUnit store until migrated; the store was emptied and removed on 2026-12-12, so the rules now run unfrozen.

**Consequences:**

- A rule that lived in a trigger or controller is testable at the application or domain level; MockMvc tests keep covering the HTTP contract and act as the regression net.
- More port methods and view records, each replacing Java code that already existed in a controller or listener.
- Orchestration and view assembly cannot be checked mechanically; `backend-code.md`, the `backend-patterns` skill and code review cover them.
- Demo data code lives in the application layer, gated by profile.

**Remains in infrastructure (not business logic):**

- `RelationshipSource` implementations (ADR-010, ADR-013): they query their own repositories and are `@SecondaryAdapter`.
- Read-side enrichment through other modules' query ports (`Members`, `LegalGuardians`) in controllers and mappers, and the PATCH prefill and overlay pattern.
- Parsing and validating HTTP input (enum parse, sort whitelists, null flags to false, client IP, cache headers) and exception translation, including duplicate-key idempotence in adapters.
- SQL filter semantics of read models, and in-Java filtering inside a repository adapter.
- Notification type mappers and rendering (ADR-014), and repository adapters publishing aggregate events on save or delete.
- HAL link visibility decided by a domain predicate or a primary-port query (`taggingPort.assignableTags`, `event.getTransportOffer().hasBus()`), and declarative authorization (`@HasAuthority`, `@TargetId`).

**Alternatives considered:**

- Keep `*Access` helper classes in `restapi` and tidy them: the rules stay testable only through MockMvc, and services needing the same rule duplicate it.
- Move `SynchronizationAdapter` classes to `application.sync` unchanged: the application layer would depend on the ORIS client library.
- Pass stamps and the current time through ports from callers: every caller would have to remember them; audit fields and application-resolved time fill them automatically.

**References:** OpenSpec change `move-business-logic-out-of-infrastructure` (`design.md` D1–D10), ADR-001, ADR-005, ADR-010, ADR-014, ADR-016.

## ADR-018: `common` is not a module, `restapi` is module-private, cross-module links go through ports

**Status:** Accepted (amends ADR-001: REST adapters are not cross-module API and `common` is not a module; amends ADR-005: the `sync` REST SPI moves to the `sync` root package; supersedes the `@NamedInterface` on `infrastructure.restapi` in ADR-014)

**Context:**

Spring Modulith Insight (added with the OpenTelemetry integration) proxies every bean a module exposes, to record spans at module boundaries. Proxying servlet filters, HAL support and REST adapter beans broke the application, so `common` stopped being a Modulith module and the `*.infrastructure.restapi` packages lost their `@NamedInterface`. The code base had relied on both: modules called `methodOn(MembersApi/EventsApi/…)` and processed foreign response DTOs across `restapi` packages, and the generated group `*Api` interfaces in `common` referenced `members` types. With `common` outside Modulith, nobody verified its dependencies, and Modulith dependency detection failed on those references.

**Decision:**

1. **`common` is a plain package, not a module, and depends on no module.** It carries no `@ApplicationModule` and `@Modulithic` has no `sharedModules`. Because Modulith does not verify it, the ArchUnit rule `commonDependsOnNoModule` in `ModuleStructureVerificationTest` forbids any `common..` class to reference a module package. Module-specific behaviour is plugged in through ports owned by the module.
2. **`*.infrastructure.restapi` is module-private.** No `@NamedInterface` on it; other modules never import controllers, generated `*Api` interfaces or response DTOs of a foreign module.
3. **Cross-module HAL links and options go through `@PrimaryPort` link ports** in the target module's root package: `members.MemberLinks`, `events.EventLinks`, `sync.SyncLinks`. The adapter is an `@MvcComponent` in the target module's `restapi` and builds the link with `klabisLinkTo(methodOn(...))`, so links stay authorization-aware. `MemberLinks.memberOptions()` / `groupMemberOptions(...)` return `HalFormsOptionsDef.Remote` (from `common`), so callers need no `methodOn` on a foreign API.
4. **Links other modules add to a member resource go through `members.MemberLinkContributor`.** `members.infrastructure.restapi` keeps one processor each for the member detail and summary responses and applies all contributors. The owner of the linked resource implements the contributor and keeps the authorization condition (`AccountMemberLinkContributor` in finance, `MemberFeeHistoryLinkContributor` in membershipfees, `MemberTrainingGroupLinkContributor` in traininggroup). Group links in members' problem responses use `members.application.OwnedGroupLinkPort`, implemented by the group adapters. Like the link ports, both are `@PrimaryPort`: their callers and implementors are REST (primary) adapters.
5. **Group APIs from `groups.yaml` are generated next to their implementors; models stay in `common`.** `openApiModule(modelsOnly = true)` generates the shared models into `common`; `apiPackage` and `apis` generate `Groups`/`Invitations` into `groups.freegroup.infrastructure.restapi` and `TrainingGroups` into `groups.traininggroup.infrastructure.restapi`. The `*Api` interfaces reference `members` types, so they must not live in `common`.
6. **Tests.** `@KlabisModuleTest` imports `common` beans through `CommonComponentsTestConfiguration`; `@CommonSliceTest` (with `@SpringBootTest` or `@WebMvcTest`) restricts a test to `common` by excluding all module types. `@KlabisModuleTest(module = "common")` and `@ModuleSlicing(module = "common")` no longer exist.

**Consequences:**

- Insight proxies only the intended module APIs; link building in `restapi` produces no boundary spans.
- A module reaches another module's REST layer only through a port or contributor, so renaming a controller or generated API does not break foreign modules.
- A new cross-module link means a method on the target's link port or a `MemberLinkContributor`, not a `methodOn` import.
- A `common` class that needs module data defines a port in `common` (or the module's root package) and gets an implementation from the module.
- Notifications still build links as plain paths pinned by `NotificationLinkPathsTest` (ADR-014 amendment).

**Alternatives considered:**

- Keep `common` as an OPEN shared module and exclude it from Insight with a subclassed post-processor: Modulith would keep treating `common` as a module, contradicting decision 1.
- Expose generated `members` DTOs through a type-level `@NamedInterface` so other modules keep their processors: contradicts "`restapi` is private" and couples three modules to a generated class.
- Split `groups.yaml` into `freegroups.yaml` and `traininggroups.yaml`: cleaner in principle, but it touches the bundle, the frontend types and the spec layout for a Java-side packaging problem.

**References:** OpenSpec change `align-modules-with-modulith-insight` (`design.md` D1–D6), ADR-001, ADR-005, ADR-014, ADR-015, ADR-017.

## ADR-019: Time travel reset restores an H2 script snapshot and keeps sign-ins

**Status:** Accepted

**Context:**

The `time-travel` profile (tm-03) moves application time forward; tm-04 adds a return to real time with the data as before the first "+1 den". The only deployed database is H2 in-memory; PostgreSQL is not used anywhere. Restoring the whole database would also drop OAuth2 authorizations issued while travelling, including the administrator's who clicked "Reset", whose OIDC logout (`id_token_hint`) would then fail with 400.

**Decision:**

1. **Snapshot is an H2 `SCRIPT TO` file in `java.io.tmpdir`**, taken in transaction isolation `SNAPSHOT` when the offset goes from 0 to 1. Reset runs `DROP ALL OBJECTS` and `RUNSCRIPT FROM` the file in the same database; at most one snapshot exists. A failed snapshot aborts "+1 den" before any state changes; a failed restore keeps the files and is repeatable.
2. **Sign-ins survive the reset.** Before the restore, `oauth2_authorization` and `oauth2_authorization_consent` are dumped with `SCRIPT DROP` and replayed after the snapshot, replacing the snapshot's versions. `oauth2_registered_client` comes from the snapshot.
3. H2 only; the feature cannot run together with the `oris` profile (startup guard), because ORIS side effects cannot be undone.

**Consequences:**

- Boot's DataSource wiring is untouched; the feature exists only with the `time-travel` profile.
- Introducing PostgreSQL requires a new snapshot adapter.
- Users created while travelling can sign in until the reset removes them.

**Alternatives considered:**

- Switchable (routing) DataSource over a cloned in-memory database: instant reset, but replaces DataSource wiring and needs a second pool.
- Copying tables into snapshot schemas and back: manual FK ordering and sequence reset that the H2 script already handles.
- PostgreSQL `CREATE DATABASE ... TEMPLATE` / `pg_dump`: PostgreSQL is not in use.

**References:** OpenSpec change `tm-04-time-travel-reset` (`design.md` D1, D2), ADR-016.

## ADR-020: Entities inside an aggregate reference each other by domain-local ID, without database foreign keys

**Status:** Accepted

**Context:**

Spring Data JDBC saves an aggregate by deleting and re-inserting its child rows and inserts the rows in an order it chooses, so the database-generated key of a child is not stable and a foreign key between two child tables can be violated during a save. This surfaced in `auta-02-carpooling`: `event_registrations.transport_car_id` referencing `event_cars` broke saving an event because registrations were inserted before cars.

**Decision:**

1. Each entity inside an aggregate has a domain-local ID created in the domain (unique within the aggregate only), and other entities of the same aggregate reference it by that ID.
2. The reference column is a plain column without a foreign key constraint; consistency is guarded by the aggregate.
3. The database primary key of a child is not loaded into the domain unless it is already there.

**Consequences:**

- Saving an aggregate no longer depends on the insert order or on keys regenerated by a re-insert.
- The database does not enforce the reference; the aggregate must reject dangling IDs.

**Alternatives considered:**

- Foreign key to the child's primary key: breaks saves as described above.
- Reusing an existing business ID (e.g. the driver's member ID) as the reference: rejected for `Car` as invasive; possible where the business ID is already unique within the aggregate.

**References:** OpenSpec change `auta-02-carpooling`, PR #499.

## ADR-021: Recurring work runs on JobRunr with in-memory storage, hidden behind `JobEngine`

**Status:** Accepted

**Context:**

Each module declared its own `@Scheduled` methods, some schedules fixed in code, and a system administrator could not see whether a job ran, failed or when it runs next, nor run it again.

**Decision:**

1. **Own annotation, library behind a port.** Modules mark job methods with `@ScheduledJob` (`common.scheduling`). The application plans and runs them through the `JobEngine` secondary port; only `common.scheduling.infrastructure.jobrunr` imports `org.jobrunr` (ArchUnit).
2. **JobRunr with in-memory storage and one worker.** The single worker needs platform threads (`thread-type: PlatformThreads`): with virtual threads, the default on Java 21, the worker count is only a counter. Jobs run one at a time, a delayed run is executed, a failed run is not repeated and runs missed while the application was down are skipped. `ScheduledJobExecutor` records the last run in memory and does not pass failures on to the engine. The settings are in `application.yml` under `jobrunr`.
3. **Unchanged schedules.** A cron expression JobRunr would refuse, or would run at other times than Spring did (both day-of-month and day-of-week restricted, or a step in day-of-week), stops the start-up.
4. **Own page instead of the JobRunr dashboard**, which stays off: it has its own port, is in English and does not use Klabis permissions.
5. **Job runs use the real clock**, an exception to ADR-016: JobRunr plans in real time and the page shows it. The exception is limited to `SchedulingClock`. Work caused by moving the application time is still done synchronously by `ApplicationTimeAdvanced` listeners.

**Consequences:**

- Run history is lost on restart. With a persistent database, storage and clustering are to be reconsidered.
- A long job holds back all others.
- On the days the clocks change a daily job runs exactly once, where Spring skipped it or ran it twice.

**Alternatives considered:**

- Quartz: needs a conversion of the cron values and a careful misfire policy, otherwise it drops a run that only waited for another job.
- JobRunr's `@Recurring` on the trigger methods: ties every module to the library.
- Several workers: jobs planned for the same time would overlap over the same data.

**References:** OpenSpec change `manage-scheduled-jobs` (`design.md` D1–D9), ADR-016, ADR-017, `backend-patterns` skill (`references/domain-events.md`).

## ADR-022: Spring Framework for retry, Resilience4j for circuit breaker and rate limiting

**Status:** Accepted

**Context:**

The same concerns were solved in several ways: a hand-written `PerKeyRateLimiter` next to an unused Resilience4j rate limiter configuration, and retry in `sync` by Resilience4j next to retry of module listeners by Spring Framework 7.

**Decision:**

One mechanism per concern:

1. **Retry: Spring Framework 7.** `@Retryable` on methods (`@EnableResilientMethods`). `ResilientAdapterExecutor` uses `RetryTemplate` instead, because it is called with a function and the retry must stay outside the circuit breaker.
2. **Circuit breaker: Resilience4j.** Spring has none and an outage of an external system has to end the synchronisation run.
3. **Rate limiting: Resilience4j** `@RateLimiter`, which replaces own code.

**Consequences:**

- Resilience4j stays a dependency. Its Spring module (2.3.0) targets Spring Boot 3; the rate limiter annotation was checked to work with Spring Boot 4.1.1, its metrics publisher does not, so `RateLimiterMetricsAutoConfiguration` provides it.
- A rate limit applies to fixed periods, so twice the limit can pass around the end of a period.
- A limiter is kept for every key ever entered, including made-up ones, until the restart.
- A time travel reset does not clear the limits.
- All limiters use the `default` configuration. A named configuration for a computed limiter name needs Resilience4j 2.4.0.
- Rate limiter meters are tagged with the registration number, so `/actuator/metrics` requires login. With the `metrics` profile they also leave through the OTLP export, and made-up numbers add meters until the restart.

**Alternatives considered:**

- Limiters in a Spring cache, so that they expire: needs own code again.
- `includes` in the Spring retry policy of `sync`: it cannot exclude failures whose cause chain shows that a repeat cannot help (a dependency not ready yet, a concurrent local change). A predicate from `SyncFailurePolicy` is used.

**Amendment (2026-12-30, `review-ar05-sync-failure-policy`):** The in-attempt retry and the `sync-adapter` breaker ignore rule both come from `SyncFailurePolicy` (`com.klabis.sync.application`), which walks the cause chain; the earlier top-level-only choice made the retry dead code for `RestClient` failures. HTTP 5xx and 429 are retryable, and terminal failures are ignored by the breaker.

**References:** OpenSpec changes `unify-resilience-mechanisms` (`design.md` D1-D4) and `review-ar05-sync-failure-policy` (`design.md` D1-D2), ADR-019.

## ADR-023: A notification listener calls its handler directly unless the rule needs another module's data

**Status:** Accepted

**Context:**

Notification types are wired in two shapes. Four listeners (`NegativeBalanceListener`, `GroupInvitationsListener`, `GroupChangesListener`, `TrainingGroupPlacementListener`) call the domain handler and `NotificationPort` themselves. Two (`CapacityReachedListener`, `RegistrationsByOthersListener`) go through a `@PrimaryPort` and an application service. An architecture review took the second shape for a pass-through, but both services look data up through another module's primary port (`EventDataProvider`, `LegalGuardians`), which ADR-017 keeps out of listeners. The two shapes are one rule with two outcomes.

**Decision:**

1. **Direct shape:** when the producer event carries everything the rule needs, the listener (`@PrimaryAdapter`, `notifications.infrastructure.types`) calls `handler.onX(fields…)` and passes the result to `NotificationPort`.
2. **Port shape:** when the rule needs data from another module (`Members`, `LegalGuardians`, `EventDataProvider`, …), the listener calls a `@PrimaryPort` (one method per producer event, e.g. `CapacityReachedPort`, `RegistrationsByOthersPort`), and an application service does the lookups, calls the handler and `NotificationPort` (ADR-017 decision 1).
3. **Stays in the listener in both shapes:** reshaping fields of the producer event, mapping a producer enum to the handler's own values, and dispatching over the subtypes of a sealed producer event (e.g. a `switch` over `FreeGroupInvitationEvent`). This is translation, not orchestration.

**Consequences:**

- A new notification type picks its shape by one question: does the rule need another module's data?
- The port interfaces in the port shape have one implementation and one caller; they are the price of the seam that `ensureHexagonal()` requires, not an accident.
- Adding a field to a producer event (as the `groups` events carry `groupName`) can turn a port-shape type into a direct one; that is a choice per type, not a convention.

**Alternatives considered:**

- Every type through a port and a service: eight shallow classes whose only body is `handler.onX(…).forEach(notificationPort::notify)`.
- Lookups inside the domain handler through notifications-owned query ports: two ports and two adapters to remove two services, and I/O in the handler that ADR-014 keeps free of collaborators.
- Resolving the event name at render time in the mapper: the stored name is a snapshot, so old notifications would show a renamed event's new name.
- Dropping the port shape for `capacity-reached` by adding the event name to `EventCapacityReached`: small leverage (two classes), rejected together with the review proposal `review-ar09-notification-type-wiring`.

**References:** ADR-014, ADR-017, `backend-patterns` skill (`references/notification-types.md`).

## ADR-024: HAL-FORMS templates are tailored per request; a property missing from a template is neither rendered nor sent

**Status:** Accepted

**Context:**

The frontend repeated backend rules to decide which template properties to show and send (event offers, who may change a car offer, SI requirement, unregister reason). `HalFormsSupport` had one entry point per kind of tailoring (`klabisAffordWithOptions`, `klabisAffordWithDeleteBody`) and none to drop a property for one instance or actor.

**Decision:**

1. `HalFormsSupport.klabisAfford(invocation, HalFormsCustomization)` is the single entry point for per-request tailoring: hidden, read-only and required properties, options per property, delete body. The customisation is bound to the one affordance built with it. Hidden wins over read-only, read-only over required. Unknown property names fail fast. A delete-body template whose properties are all hidden is a plain DELETE.
2. The backend tailors a template to the instance and the acting user, from domain predicates: a property the actor may not or need not write is absent; one they may see but not change is read-only.
3. The frontend renders exactly the properties a template carries and sends exactly those: a missing property is neither rendered nor sent, and a read-only one is shown and sent back unchanged. The form engine enforces this on submit. Custom layouts and hand-rolled tables check presence and do not re-derive the backend's rules.
4. OpenAPI `x-hal-templates` and the request schemas describe the maximal variant. Descriptions state when a property is absent.

**Consequences:**

- Rules live once, in the backend, and are tested there.
- Request handlers must still accept a body without a hidden property: they ignore it or keep the recorded value.
- A client rule that depends on another value typed in the same form (for example "required unless renting") stays on the client.
- Deriving the delete body from the HTTP method is deferred, because it would change the groups templates (review-ar10).

**Alternatives considered:**

- Keep one helper per kind of tailoring: rejected, the helpers cannot be combined, and one more is needed.
- Let the frontend filter with event settings: rejected, it duplicates rules and diverged in the table.

**References:** OpenSpec change `review-ar02-registration-write-and-transport-mode`; ADR-007, ADR-017; `backend-patterns` skill (`references/hateoas.md`), `hal-navigator-patterns` skill.

## ADR-025: Registrations stay part of the event aggregate

**Status:** Accepted

**Context:**

An event is saved with all its registrations and cars. A save based on an outdated copy removed registrations added meanwhile, without any message. Splitting the aggregate was one way to lower the number of collisions.

**Decision:**

Registrations and cars stay inside the event (variant A). The silent loss is stopped by the version check (ADR-026). Several rules span more registrations: one registration per member, car occupancy, cancelling the car of a driver who unregisters, and the notification about reached capacity. The stop of the loss needs no rebuild.

**Consequences:**

- The event class is large and keeps growing, and every save rewrites all child rows.
- Unrelated changes of one event collide; the later one is refused and the user repeats it.

**Alternatives considered:**

- B, each registration its own aggregate: fewest collisions, but the rules above would span aggregates and need locks or unique keys, with a risk of a missing or duplicate capacity notification.
- C, an "event participation" aggregate per event with all registrations and cars, separate from the event settings: a cleaner model which would win narrowly in a new application. The difference does not justify rebuilding ORIS synchronisation, authorization, registration management and attendance today.

**Reconsider, with C as the preferred direction, when:**

- the measured conflicts (ADR-026) show a real problem which repeating cannot solve,
- more participation rules are added, for example payments or waiting lists,
- events have hundreds of registrations.

**References:** OpenSpec change `lock-concurrent-event-changes` (`design.md` D1), ADR-020.

## ADR-026: Conflicting changes are refused and measured; optimistic locking covers all aggregates

**Status:** Accepted

**Context:**

Two changes can collide when they are processed at the same moment, or when an edit form stays open while somebody else saves. Optimistic locking silently did nothing for some aggregates, because their stored version was not carried back when saving. Nobody knows how often changes collide; an estimate says rarely.

**Decision:**

1. **Every aggregate has one version, and saving checks it.** All saves pass through one place, which refuses to update an aggregate without a version as a programming error. An architecture test checks that every stored aggregate has a version; the synchronisation attempt, which is only inserted, is exempt. Deletion does not check the version.
2. **A collision ends with an error.** A change requested by a user is refused with 409 `/errors/concurrent-update` and the user repeats it. Background work keeps its existing rules; only a listener whose result nobody waits for repeats the change.
3. **Outdated edit forms are refused through `ETag` and `If-Match`** (412). The detail carries the `ETag`, the form sends it back, and it is compared in the saving transaction. Member and event require `If-Match` (428 without it). For a registration it is optional. `ETag` and `If-Match` are a concern of the REST adapter only: the application service takes a function of the change, which it applies to the aggregate loaded in the saving transaction, and the adapter compares there. An architecture test keeps the domain and application layers independent of it.
4. **What the `ETag` is made from.** There are two valid kinds, and every `GET` which returns an `ETag` says in the API specification which one it uses.
   - **Edit request `ETag`** (event, registration): a fingerprint of the current values of all fields accepted by the update of the same resource. For when the version changes also with data outside the form: the event version changes with every registration, presence mark and seat in a car, so forms would be refused although nobody touched the edited values. "Správa přihlášek" saves changed rows one after another and "Prezenčka" saves every tick, so such pages would even refuse their own changes. Not allowed when the fields contain a guessable secret, which its hash would give away.
   - **Version `ETag`** (member): the state marker of the aggregate, its `version` (preferred) or its "last updated at". For when any change of the aggregate may refuse the form, or the edit request kind is not allowed. A member needs it because its fields contain the birth number; the price is that suspending or resuming a membership also refuses an open form. An entity inside an aggregate may use its own "last updated at" for its own read and update; none does today.

   The rules for building either kind are in the `backend-patterns` skill (`references/rest-controller.md`, "Edit forms with `If-Match`"). "Správa přihlášek" gets no `ETag` per registration and "Prezenčka" has no edit form, so neither sends `If-Match`; both are protected by the version only.
5. **Conflicts are measured first.** Each one is logged and counted by `klabis.concurrency.conflicts` with the tags `area` and `kind`, and shown on the Grafana dashboard "Klabis" (`tools/grafana/dashboards/klabis.json`).

**Consequences:**

- A confirmed change is no longer lost because of another one made at the same moment.
- A new field of an update with an edit request `ETag` has to be part of its fingerprint.
- Rows of "Správa přihlášek" can still overwrite the same values changed meanwhile.
- When an event edit changes the ranking, the levels are read from ORIS inside the saving transaction; accepted, because it is rare and the load is small.
- The next step follows from the numbers, after the first season or on complaints: almost no conflicts, keep this; colliding event changes bother users, repeat them automatically; many outdated forms, show what changed or merge different fields; repeating does not help, split the aggregate (ADR-025, variant C).

**Alternatives considered:**

- Row locks when loading for a change: separate loading for reading and changing, while other modules already use the version.
- Automatic repeating right away: code without a proven need.
- A version in the response body and a hidden form field: every response, request and template would have to change.

**References:** OpenSpec change `lock-concurrent-event-changes` (`design.md` D2–D5, D8), ADR-024, ADR-025, `backend/docs/UPDATE-CONFLICTS.md`.
