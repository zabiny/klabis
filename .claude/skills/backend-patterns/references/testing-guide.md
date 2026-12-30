# Klabis Backend Testing Guide

Test levels, mocking rules and per-layer conventions. Controller tests (`@<Module>WebMvcTest`) are in
`testing-webmvc.md`. Canonical examples live in the `members` module test sources.

## Contents
- Test levels & placement
- Per-layer tests (domain, service, repository)
- `@KlabisModuleTest`, `@CrossModuleTest`
- Security: `@WithKlabisMockUser`
- Test data
- Gotchas

## Test Levels & Placement

Each behaviour is tested **once, at the lowest level that can verify it**.

| Level | Scope | Backend |
|-------|-------|---------|
| Unit | Confined to one module, with or without Spring | domain/service tests (no Spring), `@DataJdbcTest`, `@<Module>WebMvcTest`, single-module `@KlabisModuleTest` |
| Integration | Real application/domain logic of >1 module | `@CrossModuleTest`, `@KlabisModuleTest` with business modules in `extraIncludes` / `ALL_DEPENDENCIES` |

Frontend and end-to-end levels: `.claude/rules/frontend-tests.md`.

Rules:
- **Test only public entry points.** A test calls an entry point of its layer: aggregate or value object, primary port (service), repository adapter, controller (REST API), listener. Converters, mappers, mementos and other internal helpers get no dedicated test; they are verified through the entry point that uses them (request/response mapping in the `@<Module>WebMvcTest`, persistence round-trip in the repository test). Tests must survive replacing such a class.
  - **Exception: a deep component with many variations.** An internal class whose own logic has a matrix of input combinations (e.g. `CapacityAllocation`, `EventTransport`, `ICalendarRenderer`, `PhoneNumberNormalizer`) keeps its dedicated plain unit test when building those combinations through the entry point would only complicate the setup. The entry-point test then checks just that the component is wired in, with one representative case. One or two cases do not justify the exception: they belong in the entry-point test.
- **Most tests are unit tests.** Business rules, invariants, validation, edge cases, error branches, security (401/403), response shape and HAL links/affordances all belong at unit level.
- **Mock only boundaries.** A unit test may mock only:
  - layer boundaries inside the module: secondary ports (repositories, `@SecondaryPort`) in application tests and primary ports in REST adapter tests. The real implementation behind the mock (e.g. the repository adapter) gets its own unit test.
  - module boundaries: other modules' primary ports;
  - app boundaries: external clients (ORIS, e-mail).
  Never mock other classes of the module under test (domain objects, domain services, mappers, converters, helpers) or data objects (entities, value objects, DTOs). Use real instances.
- **A module counts as covered** only when its application/domain logic runs for real. A module loaded only for its web beans with mocked primary ports (`extraIncludes` in `@<Module>WebMvcTest`) does not count; such a test is still a unit test.
- **Higher levels don't repeat lower levels.**
  - An integration test verifies only the cooperation between modules (an event delivered and handled, a call crossing the module boundary), happy path only.
  - An end-to-end test verifies only that a user journey works through UI + API. No validation messages, authorization matrix or field-by-field checks.
- Before writing a higher-level test, name what it verifies that no lower-level test can. If nothing, don't write it.
- **Don't test what the compiler or a framework generates.** No tests of record `equals`/`hashCode`/`toString`, MapStruct null guards, Spring property binding, Spring `Pageable` handling or a one-line delegation. Keep equality tests only for a hand-written `equals`.
- **Relationship rules live in `*RelationshipSource` tests** — the one exception to the entry-point rule. In a `@<Module>WebMvcTest`, `@WithKlabisMockUser(targetGrants = …)` emulates the grant. The slice therefore cannot tell a guardian, a group owner or an adult editing their own profile apart, and it never reads the date of birth. Test who gets which grant (minor, turning 18, guardian, group owner) in the relationship source; the slice needs one test per grant shape.
- **Matrices are one parameterized test.** 400 per invalid field, 401 per endpoint, 403 per required authority → one `@ParameterizedTest` with a readable `name`. Assert the error's field key, not the localized message text.
- **Test data does not depend on the date.** Builder defaults are an adult with a fixed date of birth. Build minors and age boundaries relative to `LocalDate.now()` (or a fixed clock where the code takes one). Never hard-code a birth year that makes someone a minor. To pin time, use `@FixedApplicationClock("2026-06-15T10:00:00Z")` (`com.klabis.common`, method or class level, `zone` for the date line): it installs a fixed `ApplicationClock` source and resets it after each test, which covers both domain objects (`ApplicationClock`) and beans that inject `Clock`. Replacing the `Clock` bean with `@TestBean` affects bean-injected code only — domain objects keep reading `ApplicationClock`, so a test whose path also stamps a domain timestamp or domain event must pin `ApplicationClock` as well (ADR-016). `ApplicationClock` API: `instant()`, `today()`, `asClock()`, `useSource(Clock)`, `useDayOffset(long)` (shifted system clock, used by the `time-travel` profile only) and `reset()`; a test that installs any of them must reset afterwards.
- **A new Spring context needs a reason.** Every distinct combination of `@MockitoBean`, `@Import` or properties in a Spring test starts a new context, so prefer the shared ones. Don't `@MockitoBean` a class of the module under test in an integration test.

| Test Type | Annotation | Level | Use for |
|-----------|-----------|-------|---------|
| Domain and value object | plain JUnit | Unit | Business rules, invariants, state transitions |
| Service | `@ExtendWith(MockitoExtension.class)` | Unit | Orchestration; repositories and foreign ports mocked |
| Repository | `@DataJdbcTest` | Unit | Persistence round-trip (incl. memento mapping), domain event publication on save, custom queries |
| Controller (REST adapter) | `@<Module>WebMvcTest` → `testing-webmvc.md` | Unit | HTTP status, request mapping, security (401/403), HAL links/affordances incl. postprocessors |
| Single-module Spring | `@KlabisModuleTest` | Unit | What needs real wiring inside the module (transactions, listeners, persistence + application together) |
| Cross-module | `@CrossModuleTest` | Integration | Flows crossing module boundaries |

## Per-layer Tests

- **Service:** `ManagementServiceTest`. The service is constructed by hand with `@Mock` ports. Use `@MockitoSettings(strictness = LENIENT)` only when `@BeforeEach` stubs mocks that some tests don't use.
- **Scheduler and listener logic** (selection, loop, per-item failure isolation, date resolution) is tested on the application service under `@FixedApplicationClock`, with mocked secondary ports. The trigger (`@ScheduledJob` method, `@ApplicationModuleListener`) is one delegating call and needs no logic test.
- **Repository:** `MemberRepositoryTest`:
  ```java
  @DataJdbcTest(includeFilters = @ComponentScan.Filter(type = FilterType.ANNOTATION, value = {Repository.class}))
  @AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)   // configured H2
  @Sql(executionPhase = BEFORE_TEST_METHOD, statements = "DELETE FROM members")
  @ActiveProfiles("test")
  ```
  `includeFilters` is needed because the adapters carry jMolecules' own `@Repository`. Autowire the `*RepositoryAdapter`, not the Spring Data interface.
  Every aggregate gets a round-trip test here: save, read back, compare by `usingRecursiveComparison()`, once with all optional fields set and once with them empty (`MemberRepositoryTest.RoundTrip`). This covers the memento mapping; no separate memento test.
  The repository test also asserts that saving publishes the aggregate's pending domain events and clears them (`@RecordApplicationEvents` + `ApplicationEvents`, `MemberRepositoryTest.DomainEvents`). A higher-layer test that only sees a listener's effect is not enough.

## Single-module Spring Tests (`@KlabisModuleTest`)

Use `@KlabisModuleTest` (`com.klabis`), never `@ApplicationModuleTest` directly. It imports the `common` beans through `CommonComponentsTestConfiguration`. `common` is not a module, so a test of `common` classes uses `@SpringBootTest` + `@CommonSliceTest` (all module types excluded), never `module = "common"`. The wrapper sets `verifyAutomatically = false` (module structure is verified once by `ModuleStructureVerificationTest`) and `@ActiveProfiles("test")`, and exposes `mode`, `module` and `extraIncludes`.

```java
@KlabisModuleTest(mode = ApplicationModuleTest.BootstrapMode.ALL_DEPENDENCIES)
@AutoConfigureMockMvc
@Import(TestApplicationConfiguration.class)
class MemberRegistrationIntegrationTest { … }
```

- Use it only for what needs real wiring (transactions, listeners, persistence + application together). Everything else belongs in plain unit tests.
- Happy path only; assert the outcome, not unnecessary details. Mock other modules' primary ports.
- Trigger controllers through MockMvc; call listeners and other primary adapters directly.

## Cross-module Integration Tests (`@CrossModuleTest`)

`@CrossModuleTest` = `@KlabisModuleTest(mode = ALL_DEPENDENCIES)` + `@AutoConfigureMockMvc` + `@CleanupTestData` + `@Import(TestApplicationConfiguration.class)`. Reference: `com.klabis.members.MemberLifecycleCrossModuleTest` (module root package). It stubs `EmailService` via `@TestBean` and makes async listeners synchronous with a `SyncTaskExecutor` `@TestConfiguration`.

- Use it only for a flow that **crosses modules**.
- Verify progression only: status codes and minimal navigation.
- Never inject repositories; verify state through API responses only.
- Do not repeat what unit tests or playwright-bdd scenarios cover (JSON structure, validation, security).

## Security: `@WithKlabisMockUser`

```java
@WithKlabisMockUser(authorities = {Authority.MEMBERS_READ})                // grants over everything
@WithKlabisMockUser(memberId = "<uuid>", username = "ZBM0101")             // own-data tests; isSelf compares userId/memberId
@WithKlabisMockUser(targetGrants = @TargetGrant(authority = Authority.MEMBERS_EDIT_PROFILE,
        type = TargetType.MEMBER, ids = {"<member uuid>"}))                // grants over specific targets
```

- Owner access is a self-grant: a test of a user acting on their own data needs `memberId` plus a `targetGrants` entry over that member.
- The annotation builds a `KlabisJwtAuthenticationToken` with a fixed `AuthorizationSnapshot`, so slice tests never touch the permission tables. Defaults: random `userId`, no member, username `ZBM8001`.
- The test snapshot does not filter: a `targetGrants` authority must be one with `GrantForm.SPECIFIC` in a real deployment.
- To build a token by hand, use `KlabisAuthenticationFactory.createAuthenticationToken(JwtParams[, AuthorizationSnapshot])`. Never build a `Jwt` and a converter yourself.
- Plain unit tests of a hand-built component use `SecurityContextAuthorizationEvaluator.create()`, which decides over the `SecurityContextHolder` authentication.
- Integration tests with real tokens use the real snapshot provider and relationship sources.
- Never use `@WithMockUser`: its principal is not a `KlabisJwtAuthenticationToken` (ClassCastException).

## Test Data

- Build domain objects with fluent builders (`MemberTestDataBuilder.aMember().withFirstName("Jan").build()`, `.toRegisterMemberCommand()`). Override only what the test cares about.
- Assert domain objects with custom assertions (`MemberAssert.assertThat(m).hasFirstName("Jan").isActive()`).
- A new aggregate gets `<Aggregate>TestDataBuilder` and `<Aggregate>Assert extends AbstractAssert`.
- Pre-populate Spring tests with `@Sql` scripts in `src/test/resources/sql/`. Committing tests use `@CleanupTestData` (included in `@CrossModuleTest`), because all tests share one H2 instance.

## Gotchas

| Problem | Solution |
|---------|----------|
| Asserting published domain events | `@RecordApplicationEvents` + `ApplicationEvents`, not a custom `@EventListener` bean (an `@Import` on the class splits the context cache key) |
| Domain events not fired in `@CrossModuleTest` | Add the `SyncTaskExecutor` `@TestConfiguration` |
| Tests interfere with each other in H2 | `@CleanupTestData` or `@Sql(statements = "DELETE FROM ...")` |
| `@DataJdbcTest` slice fails on a missing `Clock` | `ClockConfiguration` is registered by an auto-configuration `.imports` file in test resources; do not `@Import` it per test |
| Link authorization (`klabisLinkTo`/`klabisAfford`) depends on test order | `HalFormsSupportInstanceTestExecutionListener` binds the static `HalFormsSupport` instance per test method; it is `null` outside the method (so `@BeforeAll` fails fast). Plain unit tests get an instance from the auto-detected `PlainHalFormsSupportExtension`. A class declaring `@TestExecutionListeners` must use `MERGE`. |
