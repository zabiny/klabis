## Why

Spring Modulith Insight (added with the OpenTelemetry integration) proxies every bean a module exposes in order to record spans at module boundaries. To keep it from proxying shared infrastructure (servlet filters, HAL support) and REST adapter beans, `common` stopped being a Modulith module and the `*.infrastructure.restapi` packages lost their `@NamedInterface`. The rest of the code base was not adapted to that: 128 backend tests now fail (test contexts no longer get `common` beans, tests address a module `common` that no longer exists, a test configuration leaks a second auto-proxy creator that Insight rejects) and `ApplicationModules.verify()` breaks because generated group API interfaces in `common` reference `members` types and other modules still reach into foreign `restapi` packages.

Target state:

1. `common` is a shared kernel, not a module, and depends on no module.
2. `<module>.infrastructure.restapi` is module-private; no other module references it.
3. All backend tests pass, including the Modulith structure verification.
4. Traces show Insight spans at module boundaries (controllers, exposed module API, cross-module event listeners) and nothing else.
5. No hand-written code replaces what Spring Boot / Micrometer provide out of the box.

```mermaid
flowchart LR
    subgraph today [Today]
        G1[common.groups GroupsApi] -->|MemberId, CurrentUserData| M1[members]
        M1 -->|GroupsApi links| G1
        F1[finance / membershipfees / traininggroup] -->|EntityModel of MemberDetailsResponse| R1[members.restapi]
        E1[events / calendar / groups] -->|methodOn MembersApi, EventsApi| R1
    end
    subgraph target [Target]
        FG[groups.freegroup.restapi GroupsApi, InvitationsApi] --> M2[members API]
        TG[groups.traininggroup.restapi TrainingGroupsApi] --> M2
        F2[finance / membershipfees / traininggroup] -->|implement link contributor port| M2
        E2[events / calendar / groups] -->|MemberLinks, EventLinks ports| M2
    end
```

## What Changes

- **Test infrastructure**
  - The nested `@Configuration` in `HasAuthorityAspectTest` becomes a `@TestConfiguration`, so its `DefaultAdvisorAutoProxyCreator` no longer leaks into full-context tests.
  - `@KlabisModuleTest` also bootstraps the beans of `com.klabis.common`. The Modulith test bootstrap only includes module packages, so this is done with an explicit component scan that excludes test types.
  - A reusable "common only" test slice, based on a `TypeExcludeFilter` that excludes all module types, replaces every `module = "common"` usage (`@KlabisModuleTest`, `@ModuleSlicing`) and every `@KlabisModuleTest` placed in a `common.*` package.
- **Group API placement**
  - Generated `GroupsApi` and `InvitationsApi` are generated into `groups.freegroup.infrastructure.restapi`, and `TrainingGroupsApi` into `groups.traininggroup.infrastructure.restapi`, next to their single implementing controller. The group models and the group building block (`common.groups` domain, application, jdbc) stay in `common`.
  - The group-specific branches of `MembersExceptionHandler`, which build links to free or training groups, move to the existing exception handlers of the group modules.
- **Module-private REST adapters**
  - Links to another module's resource go through a port in the target module's API, following the existing `MemberLinks`. This covers `MembersApi` (events, finance, groups, membershipfees), `EventsApi` (calendar), `GroupMemberOptionsApi` (groups) and `TrainingGroupsApi` (events).
  - The `members` API offers a link-contributor port for member resources. The finance, membershipfees and traininggroup processors that decorate `EntityModel<MemberDetailsResponse>` / `EntityModel<MemberSummaryResponse>` become implementations of that port, so `members` response DTOs stay private.
  - `SyncEntityDescriber` and `EntityDescription` move into the public API of `sync`. `SyncLinks` becomes a port there, with its adapter remaining in `sync.infrastructure.restapi`.
  - `restapi` packages carry no `@NamedInterface`. `ModuleStructureVerificationTest` and `FinanceModuleStructureTest` pass without new exceptions.
- **Observability cleanup**
  - `RequestLoggingFilter` stops writing `traceId` / `spanId` into MDC, because Boot's `otelSlf4JEventListener` already does that.
  - `TracedRequestFilter` / `TracedRequestScope` are reviewed against Boot's standard observation configuration and replaced by it where it gives the same result (no spans or trace ids for actuator scrapes and static assets).

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/members/spec.md`, `user-groups/spec.md`, `legal-guardians/spec.md`: unaffected. Member and group resources keep the same links, affordances and error responses; only the Java location of the code producing them changes.
- `openspec/specs/member-accounts/spec.md`, `membership-fees/spec.md`: unaffected. Account and fee-history links on member resources are still added under the same rels and authorization conditions.
- `openspec/specs/events/spec.md`, `event-registrations/spec.md`, `calendar-items/spec.md`: unaffected. Coordinator, member, training-group and event links keep their rels and conditions.
- `openspec/specs/data-synchronization/spec.md`, `member-synchronization/spec.md`: unaffected. Sync links and entity descriptions are unchanged; only their types move.
- `openspec/specs/non-functional-requirements/spec.md`: unaffected. It has no requirement on log format, correlation ids or module structure.

**Why no spec update is needed:**
The change moves code between packages and modules, replaces direct references with ports, fixes test bootstrap and removes duplicated observability code. HAL responses, status codes, authorization and log content (trace id in log lines) stay identical. Existing controller and integration tests act as the regression guard.

## Impact

- **Backend modules:** `members`, `groups.freegroup`, `groups.traininggroup`, `events`, `calendar`, `finance`, `membershipfees`, `sync`, `common` (groups, logging, observability).
- **Build:** the codegen configuration for `groups.yaml` splits API interfaces from models across packages.
- **Tests:** shared test annotations (`KlabisModuleTest`, `CommonWebMvcTest`, `CommonInfrastructureWebMvcSetup`), all tests addressing module `common`, and `HasAuthorityAspectTest`.
- **Docs:** `docs/design-decisions.md` gets an ADR covering "common is not a module, restapi is private, cross-module links via ports". The `backend-patterns` skill rules on cross-module HAL links need updating accordingly.
