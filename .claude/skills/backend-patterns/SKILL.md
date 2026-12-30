---
name: backend-patterns
description: Klabis backend Java conventions. Use whenever implementing, modifying or fixing backend code — aggregates, application ports/services, spec-first controllers implementing generated *Api interfaces, HAL links/affordances/HAL-FORMS options, PATCH with JsonNullable, DTO converters, mementos/repositories, domain events, authorization and field-level security, notification types, sync adapters, or backend tests (@WebMvcTest, @KlabisModuleTest). Authoritative for HalResponseContext, klabisAfford, ConversionService converters, @HasAuthority/@TargetId and the memento pattern.
user-invocable: false
version: 0.19.3
---

# Klabis Backend Patterns

Project-specific architecture patterns for the Klabis Spring Modulith application, derived from the `members` module as the canonical reference implementation.

This skill covers **Klabis-specific conventions** only.

## Which reference to read

The layer being changed decides what to load. Read the matching file **before** writing code — each one is the authoritative source for its layer, and the patterns differ enough between layers that guessing from a neighbouring layer produces wrong code.

| Working on | Read |
|---|---|
| Aggregates, value objects, type-safe IDs, application services/ports, exceptions | `references/domain-layer.md` |
| Controllers, generated `*Api` interfaces, PATCH endpoints, `@ActingUser`/`@ActingMember`, `@MvcComponent` | `references/rest-controller.md` |
| HAL links/affordances, `HalResponseContext`, postprocessors, HAL-FORMS options, template customisation (`HalFormsCustomization`) | `references/hateoas.md` |
| DTO↔domain `Converter`s, `ConversionService`, Jackson 3 annotations | `references/dto-mapping.md` |
| Adding a domain exception a user can trigger (error type, parameters, Czech template) | `references/user-facing-errors.md` |
| Mementos, repository adapters, Spring Data repositories | `references/jdbc-adapter.md` |
| Publishing or consuming domain events, cross-module listeners, adding a scheduled job | `references/domain-events.md` |
| Who may do what: `@HasAuthority`/`@TargetId`, `AuthorizationEvaluator`, imperative checks, `RelationshipSource` | `references/authorization.md` |
| Hiding/masking response fields, authorizing PATCH request fields, `@ReadAuthority` | `references/field-security.md` |
| Adding a whole new aggregate end-to-end | `references/aggregate-checklist.md` (walks every layer in order) |
| Adding a notification type (feed, push, e-mail) | `references/notification-types.md` |
| Plugging a new entity into the `sync` engine (`SynchronizationAdapter`, projections) | `references/synchronization-adapter.md` |
| Writing tests: levels, mocking rules, domain/service/repository tests | `references/testing-guide.md` |
| Controller tests (`@<Module>WebMvcTest`, `*WebMvcMockitoBeans`) | `references/testing-webmvc.md` |

Adding a REST endpoint also means editing the OpenAPI spec — the `klabis-api-spec` skill covers that side.

Before writing any PATCH endpoint, always read `references/field-security.md` too: `JsonNullable` fields handled the wrong way silently bypass field-level authorization.

## Module Package Structure

Every Spring Modulith module follows this exact layout:

```
com.klabis.<module>/
├── domain/                    # Pure domain — NO Spring imports
│   ├── <Aggregate>.java       # Aggregate root (extends KlabisAggregateRoot)
│   ├── <Aggregate>Repository.java  # Domain port interface
│   └── ...value objects, enums
│
├── application/               # Orchestration layer
│   ├── <Feature>Port.java     # @PrimaryPort, Interface with nested command record
│   ├── <Feature>Service.java  # @Service implementation
│   ├── <Module>Configuration.java  # @Configuration for module beans (if needed)
│   ├── bootstrap/             # Data bootstraps (@Application, profile-gated) — seed data through ports
│   └── sync/                  # SynchronizationAdapter implementations (@Application) + projections + secondary ports to the external system
│
├── infrastructure/            # Technology adapters only; package-info.java carries the jMolecules stereotype
│   ├── restapi/               # @PrimaryAdapter package: REST controllers, converters, postprocessors
│   │   ├── <Aggregate>Controller.java  # @RestController @PrimaryAdapter, implements <X>Api
│   │   ├── <Dto>Converter.java         # MapStruct @Mapper extends Converter<S,T>
│   │   └── ...postprocessors (often nested at the end of the controller file)
│   │   # <X>Api + request/response DTOs are GENERATED from docs/openapi/spec/<module>.yaml
│   │
│   ├── jdbc/                  # @SecondaryAdapter package: persistence
│   │   ├── <Aggregate>RepositoryAdapter.java  # @SecondaryAdapter
│   │   ├── <Aggregate>JdbcRepository.java     # Spring Data interface
│   │   └── <Aggregate>Memento.java            # @Table persistence class
│   │
│   ├── listeners/             # @PrimaryAdapter package: cross-module event listeners (if any)
│   │   └── <Module>EventsListener.java
│   ├── scheduler/             # @PrimaryAdapter package: @ScheduledJob triggers (if any)
│   └── orissync/              # @SecondaryAdapter readers of the external system (if any) — see synchronization-adapter.md
│
├── <Aggregate>Id.java         # Type-safe ID record — in root if referenced by other modules
├── <Aggregate>CreatedEvent.java  # Domain events — in root if consumed by other modules
└── <Module>Dto.java           # Cross-module read DTO (if needed)
```

**Infrastructure = technology adapters only** (HTTP, JDBC, scheduler, Modulith events, ORIS): parse, call the primary port(s) of the operation, map. Business rules, defaults, time and orchestration live in `application`/`domain` (ADR-017). Domain repositories are `@SecondaryPort`; every class under `infrastructure` is a `@PrimaryAdapter` or `@SecondaryAdapter` through its package. Per layer: controllers `rest-controller.md`, listeners and triggers `domain-events.md`, persistence `jdbc-adapter.md`, viewer-dependent access `authorization.md`.

**Root vs. domain decision:** Classes referenced by other modules stay in root package (public API). Everything else goes into `domain/`. To check cross-module usage:
```bash
grep -rh "import com.klabis.<module>" src/main/java/com/klabis/<other-modules>/ --include="*.java" | sort -u
```

### `common` and `restapi` are not cross-module API

`com.klabis.common` is not a Modulith module and depends on no module (`commonDependsOnNoModule` ArchUnit rule); module-specific behaviour reaches it through ports. `*.infrastructure.restapi` is module-private and carries no `@NamedInterface`, so another module's controller, generated `*Api` or response DTO is never referenced — links to foreign resources go through link ports and `MemberLinkContributor` (`references/hateoas.md`, ADR-018). The generated group `*Api` interfaces live next to their implementors (`groups.freegroup` / `groups.traininggroup` `restapi`), their models stay in `common`.

### Cross-Module Ports Live in `<module>.application`

Ports consumed across module boundaries (jMolecules `@PrimaryPort` / `@SecondaryPort` used by another Modulith module) live in the `<module>.application` package, exposed via `@NamedInterface("application")` declared in that package's `package-info.java` — **not** in the module root package.

```java
// com/klabis/<module>/application/package-info.java
@org.springframework.modulith.NamedInterface("application")
package com.klabis.<module>.application;
```

Canonical examples: `events.application` (`EventDataProvider`, `EventScheduleQuery`), `members.application` (`MemberFinancialStatePort`, implemented by finance's `MemberFinancialStateAdapter`), `finance.application`. A consuming module imports the port from the foreign `<module>.application` named interface.

**A module depends only on another module's PRIMARY port — never on a foreign repository or any other secondary port.** Reach for the other module's `@PrimaryPort` application service; do not inject its `<Aggregate>Repository`. Example: `KlabisUserDetailsService` consumes `com.klabis.common.users.application.PermissionService` (a primary port), not `UserPermissionsRepository` (a secondary port). The Modulith `ModuleStructureVerificationTest` enforces these named-interface boundaries.

## Coding Conventions

### General

- Use package-protected visibility as default for new classes — make public only when accessed from another package
- Use `org.springframework.util.Assert` for parameter validation inside methods and command record compact constructors (not raw `if` throws)
- Use `@NonNull` (from `org.jspecify`) on required service parameters; defaults that are business decisions are resolved in the service (`rest-controller.md`)
- Use `@MvcComponent` annotation on components in the presentation (restapi) layer
- Do not use Lombok in domain classes — use records or plain Java
- Use `@RecordBuilder` (from `io.soabase.recordbuilder`) on command records, events, and response DTOs — generates builder classes
- If object has builder, prefer builder to constructor (especially for generated classes)

## Maintaining this skill

After editing the skill or renaming a class it mentions, run `scripts/check-refs.sh` (unknown classes, members and reference links; intentional exceptions in `scripts/check-refs.allow`).
