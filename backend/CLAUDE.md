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

### Starting the Development Server

See root `CLAUDE.md` Quick Start section (`./runLocalEnvironment.sh`). Additional notes:

- Check if running: `lsof -i :8443` or `ps aux | grep bootRun`
- Stop: Ctrl+C or `pkill -f "bootRun"`
- Health check: `curl -k https://localhost:8443/actuator/health`
- DB resets on restart (H2 in-memory)
- Spring DevTools: auto-restart on classpath changes, LiveReload disabled (frontend uses Vite HMR), not included in production JAR

### Database Migrations

- Do not add new migration scripts — see `.claude/rules/db-migrations.md`
- data Bootstrap via `BootstrapDataLoader` (runs in every profile):
  - **Always**: admin user (`UsersDataBootstrap`), OAuth2 registered clients (`OidcRegisteredClientsBootstrap`), event types Závod/Trénink (`EventTypeDataBootstrap`)
  - **Only with `example-data` profile**: demo members, training groups, events, membership fee types

### Testing

**IMPORTANT:** Run tests only through the `developer:test-runner` agent (subagents that cannot spawn agents use the `mcp__plugin_developer_test-runner__run_backend_tests` MCP tool directly). Never run `./gradlew test` directly. Prefer running single tests over the whole suite.

**CRITICAL — never run Gradle / test-runner in parallel tool calls.** Gradle uses a single daemon and a shared `build/` directory; concurrent invocations deadlock on cache locks (`fileHashes.lock`) and require manual cleanup. Always run tests sequentially — even when running multiple test classes, batch them into one invocation or run them one after another.

- `spring.modulith.test.file-modification-detector=default` is configured as system property in `build.gradle.kts` — no
  need to pass it manually. It skips tests in modules it considers unaffected; trust that selection and do not force
  a full run locally. The GitHub pipeline runs the whole suite after push.

Test conventions and `@WebMvcTest` security gotchas → `.claude/rules/backend-tests.md`.

**Gradle Optimization**
- Build without `clean` is faster: `./gradlew build -x test` (vs `clean build -x test`)
- Gradle writes to `build/` directory during execution — may block concurrent builds

## Modules

Spring Modulith application modules under `com.klabis.*`: `members`, `events`, `calendar`, `finance`, `oris` (ORIS integration), `authorizationserver`, and:

- **`sync`** — generic bidirectional synchronisation engine (`com.klabis.sync`). Owns change detection, conflict handling, retry and audit for any entity paired against any external system; entirely unaware of ORIS or any other integration. Synchronisation adapters (`MemberSynchronization`, `EventSynchronization`, `EventRegistrationSynchronization`, `DisciplineSynchronization`) live in `<module>.application.sync` of the module that owns the entity, not in `com.klabis.oris`; they hold the local side and reach ORIS through `@SecondaryPort`s (`Oris*Source`) implemented by `@SecondaryAdapter` readers in `infrastructure.orissync`. Application code depends on no `orisclient` type (ArchUnit). See `docs/design-decisions.md` ADR-005 (as amended by ADR-017) for why and the `backend-patterns` skill (`references/synchronization-adapter.md`) for how to add another one.

`com.klabis.common` is NOT a module: a plain shared package that depends on no module (ADR-018). `*.infrastructure.restapi` packages are module-private.

## Documentation Index

- **Event flows & module dependencies** → [docs/EVENT-DRIVEN-ARCHITECTURE.md](docs/EVENT-DRIVEN-ARCHITECTURE.md)
- **Update conflicts** (metric, log record, "Klabis" Grafana dashboard) → [docs/UPDATE-CONFLICTS.md](docs/UPDATE-CONFLICTS.md)
- **External resources** (Spring Boot/Modulith/HATEOAS/Security reference, RFCs, DDD/outbox patterns) → [docs/README.md](docs/README.md)
- **Getting started** → [README.md](README.md)

## Application Profiles

⚠️ **Development Status**: Application is currently in development. There is no production environment yet.

Feature-based profiles (composable independently):
- **h2** — H2 in-memory database with H2 console
- **postgresql** — PostgreSQL datasource configured from env vars
- **ssl** — HTTPS on port 8443
- **debug** — verbose logging
- **email** — real email sending (without it emails are only logged)
- **metrics** — custom Klabis metrics, export of traces and logs over OTLP, and the proxy for browser telemetry (Faro)
- **oris** — ORIS integration; demo data from `example-data` stands down while it is active
- **test** — integration tests: isolated H2 database, minimal bootstrap data and OAuth2 client `test` with `client_credentials` flow
- **test-bootstrap** — tests that also need the demo data
- **local-dev** — local machines only: confidential OAuth2 client for silent token renewal from `http://localhost:3000` and machine client `test` (secret `heslo`, `client_credentials`, any Klabis scope). **Never in a deployed environment.**
- **example-data** — seeds demo data (members incl. ZBM9000/ZBM9500, training groups, events, fee types)
- **time-travel** — test environments only: a system administrator can move the application time forward by a day. **Never in production.** The first "+1 den" dumps the database to an H2 script file; "Reset" restores it (sign-ins are kept) and returns to real time. H2 only, and it cannot be combined with `oris` (startup guard). See ADR-019 and OpenSpec change `tm-04-time-travel-reset`.

Default active profiles: `h2,ssl,debug,metrics,oris,example-data` (zero-config local dev, HTTPS on 8443, H2 database). Because `oris` is active here, **this default profile set yields an empty database** — no demo members, training groups, events or fee types. `runLocalEnvironment.sh` sets its own profiles, `h2,ssl,debug,metrics,local-dev,example-data` (no `oris`), so it does give demo data.

Getting demo data back: drop `oris` from the active profiles, e.g. `SPRING_PROFILES_ACTIVE=h2,ssl,debug,metrics,example-data ./gradlew bootRun`.

Clean database (ORIS sync scenario): `SPRING_PROFILES_ACTIVE=h2,ssl,debug,metrics,oris ./gradlew bootRun` — equivalent to the default profile set minus `example-data`, since `oris` alone already suppresses demo data.

Production example: `SPRING_PROFILES_ACTIVE=postgresql,ssl,email,metrics` (do NOT include `example-data` in deployed environments)

**Email testing with MailPit:**
1. Start the container: `docker compose up -d mailpit`
2. Use run configuration "Klabis Backend" (profile `email` is active, MailPit SMTP settings are in run config env vars)
3. View captured emails: http://localhost:8025
