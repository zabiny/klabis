---
paths:
  - "backend/src/main/java/**"
---

# Backend production code

- Load the `backend-patterns` skill before changing backend code (the `backend-developer` agent has it preloaded). It is the single source of truth for backend conventions — read the reference for the layer you change.
- Before writing a PATCH endpoint, read `references/field-security.md` of that skill: `JsonNullable` fields handled the wrong way silently bypass field-level authorization.
- A new or changed endpoint starts in the OpenAPI spec (`docs/openapi/spec/`, `klabis-api-spec` skill), never in the controller.

## Spring Security 7

- The authorization server uses the `http.oauth2AuthorizationServer(...)` DSL, not `new OAuth2AuthorizationServerConfigurer()`.
- The auth server chain (`securityMatcher(getEndpointsMatcher())`) cannot include `/login` — login needs its own filter chain.

## Authorization

Full rules: `backend-patterns` skill (`authorization.md`, `field-security.md`) and ADR-010/ADR-013. Gotchas:

- Every decision goes through `AuthorizationEvaluator`. `AuthorizationArchitectureTest` (ArchUnit) fails the build when code outside `common.authorization`/`common.security` reads security annotations or `Authentication.getAuthorities()`.
- The permission snapshot is loaded lazily by `KlabisJwtAuthenticationToken` (once per token = once per request) through `AuthorizationSnapshotLoader`; the converter bean resolves the loader through an `ObjectProvider` because `@WebMvcTest` slices have no permission tables.
- Field rules are `@HasAuthority` / `@TargetId` / `@ReadAuthority` only — SpEL `@PreAuthorize` on a field is not supported (on a method it still works over `getAuthorities()`).
- Denial texts come from `AuthorizationEvaluator.describeRequirement(...)` — never compose "Required authority …" from annotations in a caller.
- Owner access is a self-grant (`SelfRelationshipSource` in members), not a rule of the evaluator: list the `SPECIFIC` authority next to the administrator one. An operation may carry one `@TargetId` per `TargetType`; each authority is checked over the target of its own kind.
- Record component annotations with `@Target(METHOD)` propagate to the accessor method (JLS §8.10.1).

## Application time

Full rules: ADR-016. `ApplicationClockArchitectureTest` fails the build on a direct `now()`.

- Domain objects (aggregates, value objects, domain-event factories) read `ApplicationClock.instant()` / `today()`; beans inject `java.time.Clock` (`LocalDate.now(clock)`). Never `Instant.now()` / `LocalDate.now()` or `Clock.systemDefaultZone()`.
- Technical time (tokens, metrics, GDPR access audit, iCal `DTSTAMP`) stays on the real clock: add the class to the category C allow-list in `ApplicationClockArchitectureTest` and say why.
