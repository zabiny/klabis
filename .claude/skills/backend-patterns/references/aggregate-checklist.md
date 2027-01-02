# New Aggregate / Module Checklist

Walk the layers in order when adding a new aggregate or Spring Modulith module. Each item names
*what* to create; the linked reference is the only place that says *how* — read it before the step.

## 1. Domain Layer — `domain-layer.md`

- [ ] `<Aggregate>Id` record implementing `Identifier` (root package if other modules reference it)
- [ ] Aggregate root extending `KlabisAggregateRoot<A, ID>`
  - [ ] Nested `@RecordBuilder` command records
  - [ ] Business factory method(s) + `reconstruct()`
  - [ ] One method per command
  - [ ] Version carried by the aggregate — `domain-layer.md`, "Every aggregate is versioned"
  - [ ] PATCH: `UpdateX.from(Aggregate)` baseline factory
- [ ] Value objects as records with compact-constructor validation
- [ ] `<Aggregate>Repository` interface annotated `@SecondaryPort`
- [ ] Domain exceptions under the base class matching the HTTP status
- [ ] Domain events for significant state changes — `domain-events.md`
- [ ] Time-dependent conditions as no-arg predicates (`isAdult()`) reading `ApplicationClock`; the parameterised variant is for domain tests — `domain-layer.md`

## 2. Application Layer — `domain-layer.md`

- [ ] `@PrimaryPort` interface (+ nested command record when the operation spans aggregates/modules)
- [ ] `@Service` implementation, `@Transactional` methods
- [ ] PATCH without `If-Match`: `prefilledUpdateCommand(<Aggregate>Id)` on the port; with `If-Match` the update method takes `Function<Aggregate, Command>` instead (`rest-controller.md`)
- [ ] Port consumed by another module → `<module>.application` named interface (`SKILL.md`)

## 3. OpenAPI Spec — `klabis-api-spec` skill

- [ ] Paths, request/response schemas, `x-klabis-authority`, field-security extensions
- [ ] Regenerate backend `*Api` interface and frontend types

## 4. REST Adapter

- [ ] Controller `implements <X>Api` — only the annotations listed in "Spec-First"; no business defaults, access rules or time (`rest-controller.md`)
- [ ] PATCH: hand-written `toCommand(request, prefilled, …)` overlay mapper using `common.patch.PatchOverlay` (`rest-controller.md`)
- [ ] `Converter<S,T>` per DTO↔domain conversion (`dto-mapping.md`)
- [ ] `HalResponseContext.setDomain(...)` + `ModelWithDomainPostprocessor` with state-driven affordances (`hateoas.md`)
- [ ] Collection-level affordances / root navigation postprocessors, if needed (`hateoas.md`)
- [ ] Field-level visibility and write authorization — `field-security.md`

## 5. JDBC Adapter — `jdbc-adapter.md`

- [ ] `<Aggregate>Memento` (`@Table`, `Persistable<UUID>`, event delegation; creation/change stamps as `@CreatedDate`/`@LastModifiedDate`)
  - [ ] `@Version` field, copied from the aggregate in `from()` and back on load
- [ ] `<Aggregate>JdbcRepository`
- [ ] `<Aggregate>RepositoryAdapter` (`@SecondaryAdapter @Repository`)
- [ ] Table DDL (incl. `version BIGINT NOT NULL DEFAULT 0`) added to the existing `V001__initial_schema.sql` — do not create new migration files

## 6. Cross-Module Integration (if needed) — `domain-events.md`

- [ ] Consumed events in the module root package
- [ ] `@ApplicationModuleListener` in the consumer's `infrastructure/listeners/`, delegating to one primary-port call
- [ ] Aggregate sharing identity with `User` (1:0-1): create the user first, derive `<Aggregate>Id` via `fromUserId(...)`

## 7. Tests — `testing-guide.md`, `testing-webmvc.md`

- [ ] `<Aggregate>TestDataBuilder` and `<Aggregate>Assert`
- [ ] Domain unit tests, service unit tests
- [ ] Repository test incl. round-trip (covers the memento), refusal of an outdated copy, and domain event publication on save
- [ ] Controller test on the module's shared `@<Module>WebMvcTest` (incl. security, links/affordances and request/response mapping)
- [ ] `@CrossModuleTest` (happy path) only if the aggregate takes part in a cross-module flow
