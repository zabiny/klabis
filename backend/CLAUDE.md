# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Test Commands

### Prerequisites

The backend depends on `com.dpolach.api:oris-client` hosted in a private GitLab Maven registry (`gitlab.polach.cloud`). Gradle needs a read token:

```properties
# ~/.gradle/gradle.properties
gitlabZbmToken=<your-personal-token>
```

Alternatively, set env var `GITLAB_ZBM_TOKEN`. CI injects it via the same-named repository secret.

### Building

```bash
# Compile and package
./gradlew clean build

# Skip tests
./gradlew clean build -x test

# Run application (dev profile with H2)
./gradlew bootRun
```

### Starting the Development Server

See root `CLAUDE.md` Quick Start section (`./runLocalEnvironment.sh`). Additional notes:

- Check if running: `lsof -i :8443` or `ps aux | grep bootRun`
- Stop: Ctrl+C or `pkill -f "bootRun"`
- Health check: `curl -k https://localhost:8443/actuator/health`
- DB resets on restart (H2 in-memory)
- Spring DevTools: auto-restart on classpath changes, LiveReload disabled (frontend uses Vite HMR), not included in production JAR

### Database Migrations

**Migrations:** Three layers - V001 (domain: 6 tables), V002 (OAuth2: 3 tables), V003 (Modulith: 1 table). 
- H2 resets on restart
- data Bootstrap via `BootstrapDataLoader` (runs in every profile):
  - **Always**: admin user (`UsersDataBootstrap`), OAuth2 registered clients (`OidcRegisteredClientsBootstrap`), event types Závod/Trénink (`EventTypeDataBootstrap`)
  - **Only with `example-data` profile**: demo members, training groups, events, membership fee types
- do not add new migration scripts - update best fitting script (domain DDL into V001)

### Testing

**IMPORTANT:** Always use the `test-runner` agent to execute tests. Never run `./gradlew test` directly.

**CRITICAL — never run Gradle / test-runner in parallel tool calls.** Gradle uses a single daemon and a shared `build/` directory; concurrent invocations deadlock on cache locks (`fileHashes.lock`) and require manual cleanup. Always invoke test-runner sequentially — even when running multiple test classes, batch them into one invocation or run them one after another.

- `spring.modulith.test.file-modification-detector=default` is configured as system property in `build.gradle.kts` — no
  need to pass it manually

**Authorization** — see `backend-patterns` skill (`authorization.md`, `field-security.md`) and ADR-010. Key gotchas:
- Every decision goes through `AuthorizationEvaluator` (permission snapshot carried by the authentication token); `AuthorizationArchitectureTest` (ArchUnit) fails the build when code outside `common.authorization`/`common.security` reads security annotations or `Authentication.getAuthorities()`
- The permission snapshot is loaded lazily by `KlabisJwtAuthenticationToken` (memoized, once per token = once per request) through `AuthorizationSnapshotLoader`; the converter bean resolves the loader through an `ObjectProvider` because `@WebMvcTest` slices have no permission tables
- Field rules are `@HasAuthority` / `@TargetId` / `@ReadAuthority` only — SpEL `@PreAuthorize` on a field is not supported (on a method it still works over `getAuthorities()`)
- `@WithKlabisMockUser(authorities = …, targetGrants = @TargetGrant(…))` builds a token with a fixed snapshot (`KlabisAuthenticationFactory.createAuthenticationToken(jwtParams, snapshot)`) — `@WebMvcTest`s need no permission tables; slice tests get the authorization beans from `KlabisWebMvcSliceConfiguration`
- Denial texts come from `AuthorizationEvaluator.describeRequirement(...)` — never compose "Required authority …" from annotations in a caller
- `HalFormsSupport.klabisAfford*`/`klabisLinkTo` fail fast when no `HalFormsSupport` bean is bound (the static instance is bound per test by `HalFormsSupportInstanceTestExecutionListener`); `@WebMvcTest` slices get it from `KlabisWebMvcSliceConfiguration`
- Owner access is a self-grant (`SelfRelationshipSource` in members), not a rule of the evaluator: list the `SPECIFIC` authority next to the administrator one; an operation may carry one `@TargetId` per `TargetType`, each authority is checked over the target of its own kind (ADR-013)
- Tests of owner access need `@WithKlabisMockUser(memberId = "...", targetGrants = @TargetGrant(…))` giving the user the grant over themself — `@WithMockUser` creates plain token without `memberIdUuid`
- Record component annotations with `@Target(METHOD)` propagate to accessor method per JLS §8.10.1

**@WebMvcTest slice + security configuration**
- `AccountStatusValidationFilter` requires a `UserService` bean (per-request account status check from `ResourceServerSecurityConfiguration` filter chain)
- `WebSecurityCommonConfiguration` owns the API filter chain and is discovered via `WebMvcConfigurer`; `ResourceServerSecurityConfiguration` provides the JWT converter and `AccountStatusValidationFilter`
- `@WithPostprocessors` test annotation auto-mocks `UserService` + `UserDetailsService` — use it on any `@WebMvcTest` that imports/scans security configuration classes
- Without it, slice tests fail with `UnsatisfiedDependencyException` on `accountStatusValidationFilter` bean

**Gradle Optimization**
- Build without `clean` is faster: `./gradlew build -x test` (vs `clean build -x test`)
- Gradle writes to `build/` directory during execution — may block concurrent builds

## Modules

Spring Modulith application modules under `com.klabis.*`: `members`, `events`, `calendar`, `finance`, `oris` (ORIS integration), `authorizationserver`, `common` (shared kernel), and:

- **`sync`** — generic bidirectional synchronisation engine (`com.klabis.sync`). Owns change detection, conflict handling, retry and audit for any entity paired against any external system; entirely unaware of ORIS or any other integration. Adapters today (both in `com.klabis.events.infrastructure.orissync`): `OrisEventSyncAdapter` (moves the existing ORIS event synchronisation behind the engine) and `OrisEventRegistrationSyncAdapter` (pairs one event participation with the member's ORIS entry, ORIS to Klabis only). It lives in the module that owns the entity, not in `com.klabis.oris` — see ADR-005 and openspec `relocate-oris-event-sync-adapter` for why. See `docs/design-decisions.md` ADR-005 and the `backend-patterns` skill (`references/synchronization-adapter.md`) for how to add another one.

## Documentation Index

- **Backend conventions** (aggregates, controllers, HATEOAS affordances, JDBC mementos, field-level authorization, testing) → load **`backend-patterns`** skill — single source of truth
- **Event flows & module dependencies** → [docs/EVENT-DRIVEN-ARCHITECTURE.md](docs/EVENT-DRIVEN-ARCHITECTURE.md)
- **External resources** (Spring Boot/Modulith/HATEOAS/Security reference, RFCs, DDD/outbox patterns) → [docs/README.md](docs/README.md)
- **Getting started** → [README.md](README.md)

## Development Guidelines

### Spring Security 7 Notes
- Authorization Server uses `http.oauth2AuthorizationServer(...)` DSL (not `new OAuth2AuthorizationServerConfigurer()`)
- Auth server chain (`securityMatcher(getEndpointsMatcher())`) cannot include `/login` — login requires separate filter chain

### Test-Driven Development

- **Always use `test-runner` agent to run tests** — never invoke Gradle test commands directly
- Prefer running single tests and not the whole test suite - for performance

### Large Refactorings with OpenSpec

- Use `backend-developer` agent for multi-file refactoring (50+ files)
- Agent runs tests automatically and fixes failures
- OpenSpec tasks.md must be updated manually after completion (CLI doesn't auto-detect)
- Provide `design.md`, `proposal.md`, and `tasks.md` context files to agent
- Expect 1-4 hours for major refactoring across multiple modules

### Common Module Changes

The `common` package is a shared kernel used by every module (security primitives, HATEOAS helpers, value-object converters, validation, GDPR encryption, rate limiting). When you change anything in `common`, update the `backend-patterns` skill (and this file if behaviour changes) so future sessions stay accurate.

### Domain Type Safety Pattern

See `backend-patterns` skill for detailed patterns including type-safe IDs, Memento, application services, and REST controllers.

## Security Extension Points

These are the Klabis-specific hooks on top of Spring Security / Spring Authorization Server. The mainline filter-chain / JWT theory lives in the Spring docs (see [docs/README.md](docs/README.md)).

- **`KlabisAuthorizationServerCustomizer`** (`com.klabis.authorizationserver`) — Spring AS customizer that wires Klabis-specific behaviour into the authorization server chain (registered clients, token customizers).
- **JWT custom claims** — user access tokens carry `registrationNumber`, `memberIdUuid` and `user_id`, but no `authorities`: `KlabisJwtAuthenticationToken.getAuthorities()` reads them per request from the `AuthorizationSnapshot` (so permission changes apply without re-login; outside an HTTP request a user token grants nothing). `client_credentials` tokens keep scope-derived `authorities`. `Authority.isKnownAuthority()` filters out the `FACTOR_PASSWORD` authority that `DaoAuthenticationProvider` auto-adds for the MFA framework.
- **`MemberIdToUuidConverter` + `CurrentUserArgumentResolver`** (`members.infrastructure.mvc`) — resolve `@CurrentUser Member` parameters in controllers from the JWT subject (`memberIdUuid` claim). See `backend-patterns` skill.
- **`AuthorizationEvaluator`** (`common.authorization`) — the single place that answers authorization questions, over the `AuthorizationSnapshot` of the current authentication (loaded lazily, once per request, by the user token) (grants over everything from `PermissionService` + grants over specific targets from `RelationshipSource` beans). Used by method security, affordances, field security and application code (`has(authority)`, `has(authority, target)`, `isSelf(target)` for presentation only). See ADR-010, ADR-013.
- **`@HasAuthority({Authority.X, …})`** — any of the listed authorities; with a `@TargetId(TargetType.X)` parameter an authority may also be held over just that target. Generated from `x-klabis-authority` / `x-klabis-target-id` in the spec. See `backend-patterns` skill.
- **Field-level authorization** — `@HasAuthority`, `@TargetId`, `@ReadAuthority`, `JsonNullable<T>` on record components. See `backend-patterns` skill.
- **`KlabisUserDetailsService`** (`com.klabis.authorizationserver`) — bridges `users` aggregate + `Authority` enum into Spring Security `UserDetails`.
- **Custom `AuthenticationEntryPoint`** — validates the OAuth2 `redirect_uri` against `RegisteredClientRepository` before redirecting (prevents open-redirector).
- **Event coordinator grants** — `EventCoordinatorRelationshipSource` (`events.infrastructure`) grants `EVENTS_EDIT` and `EVENTS_REGISTRATIONS_OVERVIEW` (SPECIFIC, EVENT) over every event the user coordinates; operations list them beside `EVENTS_MANAGE` / `EVENTS_REGISTER_MEMBER`, and application code asks `AuthorizationEvaluator.isAllowed(…, TargetRef.event(id), false)`. Never on the wire, never assignable. This includes publishing and cancelling the event (`publishEvent`, `cancelEvent` accept `EVENTS_EDIT`) and seeing its DRAFT. Changing an event's coordinators, creating events, ORIS import and synchronisation stay `EVENTS_MANAGE` only. See ADR-010.
- **Group ownership grant** — `GROUPS_OWNER` (SPECIFIC, `TargetType.GROUP`) is held over every group the user owns (free group owner), guards (legal guardian group guardian) or trains (training group trainer), added by `FreeGroupRelationshipSource`, `LegalGuardianGroupRelationshipSource` and `TrainingGroupRelationshipSource` through `DelegatedGrants.ownershipOf`. Free group owner operations declare `GROUPS_OWNER` (plus `MEMBERS_MANAGE` for `addGroupOwner` / `deleteGroup`) on the `x-klabis-target-id: GROUP` path parameter; `removeMember` (self or owner) and `getGroup` (owner, member or `MEMBERS_MANAGE`) stay imperative. Never on the wire, never assignable, not delegatable.
- **`Authority.NOTIFICATIONS_MANAGE_SETTINGS`** (`NOTIFICATIONS:MANAGE_SETTINGS`, SPECIFIC, `TargetType.MEMBER`) — "may change this member's notification settings". Self-granted by `SelfRelationshipSource` to everyone except a minor member, delegated by `LegalGuardianGroup.delegatedAuthorities()` (guardian over each child), not in `FreeGroup.delegatableAuthorities()`, never assignable, not held by administrators. The settings update operation declares it on the `x-klabis-target-id: MEMBER` path parameter. See ADR-013, ADR-014.
- **`Authority.SYNC_MANAGE`** (`SYNC:MANAGE`, held over everything only) — gates every `sync` module operation (`/api/{entityType}/{id}/sync…`): reading state, triggering a pass, acknowledging/resolving a conflict, resetting a terminally failed record.

### Synchronisation Engine Configuration (`sync` module)

`SyncProperties` (`com.klabis.sync.application`, `@ConfigurationProperties(prefix = "klabis.sync")`) — operational limits, all with coded defaults per `docs/design-decisions.md` ADR-005 / D19:

- `max-attempts` (default `5`), `claim-lease` (`5m`), `history-retention` (`30d`), `retry-delay.initial`/`multiplier`/`max` (`15m` / `2` / `24h`) — configurable but not wired to env vars in `application.yml`; override via `klabis.sync.*` properties directly if needed.
- `scan-cron` (nightly full pass, default `0 0 2 * * *`) and `due-scan-interval` (frequent due scan, default `15m`) — externalized via `KLABIS_SYNC_SCAN_CRON` / `KLABIS_SYNC_DUE_SCAN_INTERVAL` env vars in `application.yml`.

### ORIS Event Registration Sync Configuration (`events` module)

Both under `klabis.events.*` in `application.yml`:

- `oris-entries-discovery-cron` (env `KLABIS_EVENTS_ORIS_ENTRIES_DISCOVERY_CRON`, default `0 30 * * * *` = hourly at :30) — schedule of `OrisEventRegistrationDiscoveryJob`, which pulls in ORIS entries of paired club members for every ACTIVE ORIS-synced event (also runs once 30 s after startup). Already-paired registrations are kept in step by the engine's own scans, not by this job.
- `oris-entries-cache-ttl` (env `KLABIS_EVENTS_ORIS_ENTRIES_CACHE_TTL`, default `5m`) — TTL of the per-event ORIS entries cache (`OrisEventEntries`) shared by the discovery job and the adapter, so one ORIS read serves a whole pass and on-demand registration loads.

## Application Profiles

⚠️ **Development Status**: Application is currently in development. There is no production environment yet.

Feature-based profiles (composable independently):
- **h2** — H2 in-memory database, H2 console enabled
- **postgresql** — PostgreSQL datasource with env-var configuration
- **ssl** — HTTPS on port 8443, keystore config (overridable via `KLABIS_SSL_*` env vars)
- **debug** — verbose logging (`com.klabis: DEBUG`, `spring.security: DEBUG`)
- **email** — activates real email sending via JavaMailSender (requires `KLABIS_SMTP_HOST` env var; without this profile, `LoggingEmailService` is used)
- **metrics** — enables custom Klabis metrics (Modulith event counters, listener latency)
- **test** — for integration tests, isolated H2 database (auto-includes `h2` and `debug` via profile group). `BootstrapDataLoader` runs with only the necessary initializers (admin user, OAuth2 clients, event types).
- **test-bootstrap** — test-only addition: activates `example-data` via profile group so tests can also bootstrap demo data (`@ActiveProfiles({"test", "test-bootstrap"})`)
- **local-dev** — **local developer machines only**. Registers a second OAuth2 client `klabis-web-local` (confidential, `CLIENT_SECRET_POST`, PKCE required, `AUTHORIZATION_CODE` + `REFRESH_TOKEN` grants). This enables refresh-token-based silent token renewal when the frontend runs on `http://localhost:3000` (cross-origin from the backend on `:8443`). Spring AS refuses to issue refresh tokens to public clients, so this profile adds a confidential workaround client that stays out of production entirely. See `openspec/changes/enable-refresh-tokens-for-local-dev` for full rationale. **Never activate in any deployed environment.**
- **example-data** — seeds demo data (17 members incl. ZBM9000/ZBM9500, 4 training groups, 27 events, 3 membership fee types) via the profile-gated `BootstrapDataInitializer`s. Without it the database starts empty apart from always-bootstrapped data (admin user, OAuth2 clients, event types). The four initializers (`MembersDataBootstrap`, `TrainingGroupDataBootstrap`, `EventsDataBootstrap`, `MembershipFeeTypesDataBootstrap`) are gated `@Profile("example-data & !oris")`: **demo data stands down whenever `oris` is also active**, so ORIS-imported members never collide with sample registration numbers. Sample and ORIS-sourced data are alternatives, never both at once.

Default active profiles: `h2,ssl,debug,metrics,oris,example-data` (zero-config local dev, HTTPS on 8443, H2 database). Because `oris` and `example-data` are both active here, the `!oris` gate above means **this default profile set now yields an empty database** — no demo members, training groups, events or fee types. `runLocalEnvironment.sh` adds `local-dev` and `example-data` automatically, but does not drop `oris`, so the same applies there.

Getting demo data back: drop `oris` from the active profiles, e.g. `SPRING_PROFILES_ACTIVE=h2,ssl,debug,metrics,example-data ./gradlew bootRun`.

Clean database (ORIS sync scenario): `SPRING_PROFILES_ACTIVE=h2,ssl,debug,metrics,oris ./gradlew bootRun` — equivalent to the default profile set minus `example-data`, since `oris` alone already suppresses demo data.

Production example: `SPRING_PROFILES_ACTIVE=postgresql,ssl,email,metrics` (do NOT include `example-data` in deployed environments)

**Email testing with MailPit:**
1. Start the container: `docker compose -f docker-compose.mailpit.yml up -d`
2. Use run configuration "Klabis Backend" (profile `email` is active, MailPit SMTP settings are in run config env vars)
3. View captured emails: http://localhost:8025

## Web Push (VAPID) operations

Web push in the `notifications` module is active only when both `KLABIS_VAPID_PUBLIC_KEY` and `KLABIS_VAPID_PRIVATE_KEY` are set; `KLABIS_VAPID_SUBJECT` (default `mailto:admin@example.org`) should be a real contact `mailto:`/`https:` URL.

- Generate a key pair once: `npx web-push generate-vapid-keys --json` (public key = base64url uncompressed P-256 point, private key = base64url 32 bytes). Store both as secrets.
- `runLocalEnvironment.sh` sets a fixed dev pair; never reuse it in a deployed environment.
- **Rotation invalidates every existing push subscription** (they are bound to the public key) - users must re-enable notifications on each device. Rotate only when the private key leaked.

## Key Technologies

- **Java 21+**
- **Spring Boot 4.1.1**
- **Spring Modulith 2.1.1** - Event-driven modular application using hexagonal architecture
- **Spring Security 7** - OAuth2 Authorization Server + Resource Server
- **Spring Data JDBC** - Lightweight JDBC-based persistence
- **Spring HATEOAS** - HAL+FORMS hypermedia
- **PostgreSQL** (prod) / H2 (dev/test)
- **Flyway** - Database migrations
- **Resilience4j** - Rate limiting
- **Spring Security Crypto** - `AesGcmBytesEncryptor` (AES-256-GCM) field encryption for GDPR data
- **MapStruct** - DTO mapping
- **Gradle** (Kotlin DSL) - Build tool
- **JUnit 5** + **AssertJ** + **Mockito** - Testing
- **TestContainers** - Integration test database
