# Klabis Backend Testing Guide

Testing patterns derived from the `members` module as the canonical reference.

## Test Levels & Placement

Each behaviour is tested **once, at the lowest level that can verify it**.

| Level | Scope | Backend | Frontend |
|-------|-------|---------|----------|
| Unit | Confined to one module, with or without Spring | domain/service tests (no Spring), `@DataJdbcTest`, converter tests, `@<Module>WebMvcTest`, single-module `@KlabisModuleTest` | component, hook and util tests |
| Integration | Backend: real application/domain logic of >1 module. Frontend: Page tests | `@CrossModuleTest`, `@KlabisModuleTest` with business modules in `extraIncludes` / `ALL_DEPENDENCIES` | page tests |
| End-to-end | Backend + frontend together | — | playwright-bdd scenarios in `frontend/e2e` |

Rules:
- **Most tests are unit tests.** Business rules, invariants, validation, edge cases, error branches, security (401/403), response shape and HAL links/affordances belong at unit level.
- **Mock only boundaries.** A unit test may mock only:
  - layer boundaries inside the module: secondary ports (repositories, `@Port`) in application tests, primary ports in REST adapter tests — the mocked implementation (e.g. repository adapter) gets its own unit test;
  - module boundaries: other modules' primary ports;
  - app boundaries: external clients (ORIS, e-mail).
  Never mock other classes of the module under test (domain objects, domain services, mappers, converters, helpers) — use the real ones.
- **A module counts as covered** only when its application/domain logic runs for real. A module loaded only for its web beans with mocked primary ports (`extraIncludes` in `@<Module>WebMvcTest`) does not count — such a test is still a unit test.
- **Higher levels don't repeat lower levels.**
  - Integration test verifies only the cooperation between modules (event delivered and handled, call crossing the module boundary) — happy path only.
  - End-to-end verifies only that a user journey works through UI + API — no validation messages, authorization matrix or field-by-field checks.
- Before writing a higher-level test, name what it verifies that no lower-level test can. If nothing, don't write it.
- **Don't test what the compiler or a framework generates.** No tests of record `equals`/`hashCode`/`toString`, MapStruct null guards, Spring property binding, Spring `Pageable` handling or a one-line delegation. Keep equality tests only for a hand-written `equals`.
- **Relationship rules live in `*RelationshipSource` tests.** In a `@<Module>WebMvcTest`, `@WithKlabisMockUser(targetGrants = …)` emulates the grant, so the slice cannot tell a guardian, a group owner or an adult editing themself apart, and it never reads the date of birth. Who gets which grant (minor, turning 18, guardian, group owner) is tested in the relationship source; the slice needs one test per grant shape.
- **Matrices are one parameterized test.** 400 per invalid field, 401 per endpoint, 403 per required authority → one `@ParameterizedTest` with a readable `name`. Assert the error's field key, not the localized message text.
- **Test data does not depend on the date.** Builder defaults are an adult with a fixed date of birth; build minors and age boundaries relative to `LocalDate.now()` (or a fixed clock where the code takes one). Never hard-code a birth year that makes someone a minor.
- **A new Spring context needs a reason.** Every distinct combination of `@MockitoBean`, `@Import` or properties in a Spring test starts a new context. Prefer the shared ones; `@DataJdbcTest` always uses `includeFilters = @Filter(Repository.class)`. Don't `@MockitoBean` a class of the module under test in an integration test.

| Test Type | Annotation | Level | Use for |
|-----------|-----------|-------|---------|
| Domain and Value object unit | `@ExtendWith(MockitoExtension.class)` | Unit | Business rules, invariants, state transitions |
| Service unit | `@ExtendWith(MockitoExtension.class)` | Unit | Service logic, mock interactions |
| Repository | `@DataJdbcTest` | Unit | CRUD, custom queries |
| Controller (REST adapter) | `@<Module>WebMvcTest` (`@WebMvcTest` + `@ModuleSlicing`) | Unit | HTTP status, request mapping, service calls, security (401/403), HAL links/affordances incl. postprocessors |
| Single-module Spring | `@KlabisModuleTest` | Unit | What needs real wiring inside the module (transactions, listeners, persistence + application together) |
| Cross-module | `@CrossModuleTest` | Integration | Flows crossing module boundaries |

## Domain & Service Unit Tests

```java
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ManagementService Unit Tests")
class ManagementServiceTest {

    @Mock MemberRepository memberRepository;
    @Mock UserService userService;

    private ManagementService testedSubject;
    private Member testMember;

    @BeforeEach
    void setUp() {
        testedSubject = new ManagementServiceImpl(memberRepository, userService);
        testMember = MemberTestDataBuilder.aMember().withFirstName("Jan").build();
    }

    @Nested
    @DisplayName("Suspend Member")
    class SuspendMemberTests {
        @DisplayName("it should suspend user along suspending member")
        @Test
        void shouldSuspendMemberAndSyncUser() {
            when(memberRepository.findById(any())).thenReturn(Optional.of(testMember));
            when(memberRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var command = new Member.SuspendMembership(...);
            testedSubject.suspendMember(testMember.getId(), command);

            verify(memberRepository).save(any(Member.class));
            verify(userService).suspendUser(testMember.getId().toUserId());
        }
    }
}
```

Use `Strictness.LENIENT` when `@BeforeEach` sets up mocks that not every test exercises.

## Repository Tests

```java
@DataJdbcTest(includeFilters = @ComponentScan.Filter(
    type = FilterType.ANNOTATION,
    value = {Repository.class}))
@Transactional
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = "DELETE FROM members")
@ActiveProfiles("test")
class MemberRepositoryTest {

    @Autowired MemberRepositoryAdapter repository;

    @Test
    void shouldSaveAndLoadMember() {
        Member member = MemberTestDataBuilder.aMember().build();
        Member saved = repository.save(member);
        Optional<Member> loaded = repository.findById(saved.getId());

        assertThat(loaded).isPresent();
        MemberAssert.assertThat(loaded.get()).hasFirstName("Jan");
    }
}
```

Notes:
- `@AutoConfigureTestDatabase(Replace.NONE)` — use configured H2, not auto-created
- `includeFilters` with `@Repository` annotation type because jMolecules uses its own `@Repository`
- `DELETE FROM` in `@Sql` rather than relying on rollback for cleaner isolation

## Controller Tests (@WebMvcTest)

The REST adapter is tested by **one primary test per controller: a `@WebMvcTest`** sharing a **single Spring context per module**. Everything that concerns the controller's HTTP contract lives there — request mapping, status codes, security (401/403 via the real filter chain with `@WithKlabisMockUser`), and links/affordances rendered by postprocessors (assert them on the controller's response in a `@Nested` class; no separate postprocessor/link-processor unit tests, no `@KlabisModuleTest` security tests). Cross-module scenarios stay in `@CrossModuleTest` classes in the module root package (e.g. `com.klabis.members.MemberLifecycleCrossModuleTest`), not in `restapi`.

Reference implementation: `com.klabis.members.MembersWebMvcTest` (members module). This module-sliced form is the only form for REST adapter tests. The sole exception are the `common` infrastructure tests with their own test controller (`@WebMvcTest(controllers = ...)` + `CommonInfrastructureWebMvcSetup`), which deliberately keep their own contexts.

### Per-module meta-annotation

```java
@WebMvcTest                                   // no `controllers` filter — all module controllers share one context
@ModuleSlicing(module = "members", extraIncludes = {"groups", "calendar", "sync"},
        mode = ApplicationModuleTest.BootstrapMode.STANDALONE, verifyAutomatically = false)
@ActiveProfiles("test")
@Import({ClockConfiguration.class, EncryptionConfiguration.class, HalFormsSupport.class})
@MembersWebMvcMockitoBeans
@CommonWebMvcMockitoBeans
@GroupsWebMvcMockitoBeans
@CalendarWebMvcMockitoBeans
@SyncWebMvcMockitoBeans
public @interface MembersWebMvcTest {}
```

- `@ModuleSlicing` (Spring Modulith) loads the real beans of the module (controllers, postprocessors, converters) plus shared `common`; use `mode = STANDALONE`. The meta-annotation must live in `com.klabis.<module>` and name `module` explicitly.
- `extraIncludes` — only modules whose postprocessors add links/affordances to the responses the tests actually assert (members: `groups` → `trainingGroup` link, `calendar` → `ical-token` link, `sync` → sync link/state). A module whose port is injected into other modules' controllers (e.g. `sync`'s `SynchronizationPort`) is provided by adding the module to `extraIncludes` and composing its `*WebMvcMockitoBeans` — never by mocking the port directly in the consumer's annotation. Every included module loads **all** its web beans, so each needs its `*WebMvcMockitoBeans`. `@KlabisModuleTest` of a module whose controllers need a foreign primary port (e.g. members' `MemberController` -> `SynchronizationPort`) likewise needs `extraIncludes = "sync"`.
- **Mock only primary ports.** The only beans a REST adapter test mocks are the module's primary ports (`@PrimaryPort`) and the same from other modules, plus infrastructure forced by the framework (`UserDetailsService`). Never mock:
  - beans from the REST adapter package under test (renderers, converters, link-support implementations, mappers) — load the real ones;
  - application/domain internals (repositories, `@Port` secondary ports, domain readers). A controller or postprocessor that needs one is bypassing the primary port — extend the primary port instead of mocking the repository.
  An external client (e.g. `OrisApiClient`) is a justified exception only when the adapter calls it directly.
- `<Module>WebMvcMockitoBeans` (test source of the owning module, e.g. `com.klabis.groups.GroupsWebMvcMockitoBeans`) bundles `@MockitoBean(types=...)` for all ports/repositories the module's web beans need. Consumers compose it without knowing the ports. Each type is mocked in exactly one such annotation — the module that defines it (`common` owns `UserService`, `UserDetailsService`, `PasswordChangePort`, `PermissionService`, `OrisClubKeyPort`). When a web bean of the module gains a dependency, add it there, not in a test.
- Optional / feature-flag / profile-gated beans (injected as `Optional<T>`, e.g. `MemberDiscoveryPort`, `OrisEventImportPort`) never go into a `*WebMvcMockitoBeans` or the `@<Module>WebMvcTest`. The test that needs the feature declares the mock itself (`@MockitoBean` on a dedicated test class, e.g. `MemberOrisImportEnabledApiTest`); a shared-context class such as `MemberOrisImportDisabledApiTest` verifies the "feature off" behaviour (endpoint 404, affordance absent). A required dependency must not be `Optional<T>` just for test convenience.

```java
@MembersWebMvcTest
class MemberDetailApiTest {

    @Autowired ManagementPort managementService;      // mocks are injected with @Autowired, never @MockitoBean
    @Autowired MockMvc mockMvc;

}

// one top-level class per endpoint group, all with the same @MembersWebMvcTest (one shared context):
// MemberEndpointSecurityApiTest              - 401/403 matrix as parameterized tests
// MemberLegalGuardianGroupLinksApiTest       - postprocessor links asserted on the controller response
```

Slice-context rules:
- **One context per module.** Tests declare no `@MockitoBean`, `@Import`, `@ActiveProfiles` or `@TestPropertySource` of their own — any difference creates a new context and loses the sharing. Stub mocks via `@Autowired` fields (`reset` is automatic). A genuinely different configuration (e.g. feature flag on via a locally mocked `Optional` bean) is a separate, deliberately named test class — keep their number minimal, each one is an extra context.
- `Converter<S,T>` beans are always included by `WebMvcTypeExcludeFilter` — never `@Import` or mock a converter. The same visibility is why a `Converter` must have no module-specific constructor dependencies and no `uses = <PlainMapper>` (see `dto-mapping.md`).
- `EntityLinks` comes from the real context; no `@TestBean EntityLinks`.
- 403 tests run against the shared context: stub the primary ports via `@Autowired` mocks so a permitted request would succeed, then assert the real filter chain rejects it.
- Duplicate `@MockitoBean` of the same type (including via two composed annotations) fails context bootstrap — keep type ownership in one `*WebMvcMockitoBeans`.

## Single-module Spring Tests (@KlabisModuleTest)

Unit level — a Spring Boot test of a single module. Never use `@ApplicationModuleTest` directly — use `@KlabisModuleTest` (`com.klabis`), which wraps it with
`verifyAutomatically = false` and `@ActiveProfiles("test")` and exposes `mode`, `module` and
`extraIncludes`. Automatic verification runs a full ArchUnit import per test class; the module structure
is verified once by `ModuleStructureVerificationTest`.

```java
@KlabisModuleTest(mode = ApplicationModuleTest.BootstrapMode.ALL_DEPENDENCIES)
@AutoConfigureMockMvc
@Import(TestApplicationConfiguration.class)
@DisplayName("Member Registration Integration Tests")
class MemberRegistrationIntegrationTest {

    @Autowired MockMvc mockMvc;

    @Test
    @WithKlabisMockUser(username = "admin", authorities = {Authority.MEMBERS_CREATE})
    void shouldRegisterAdult() throws Exception {
        mockMvc.perform(post("/api/members")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                .content("""
                    {"firstName":"Jan","lastName":"Novák",...}
                    """))
            .andExpect(status().isCreated())
            .andExpect(header().string(HttpHeaders.LOCATION, containsString("/api/members")));
    }
}
```

Use `BootstrapMode.DIRECT_DEPENDENCIES` for security/controller tests that don't need the full graph.

Scope rules:
- Test **single module** — mock other modules' primary ports
- Prefer plain unit tests — use this only for what needs real wiring (transactions, listeners, persistence + application together)
- Test only the **happy path** — edge cases and input variations belong in plain unit tests
- **Do not assert unnecessary details** — assert only that the operation ended with expected outcome
- Use MockMvc for controller triggers, direct method calls for listeners/other primary adapters

## Cross-module Integration Tests (@CrossModuleTest)

```java
@CrossModuleTest
@Sql(scripts = "/sql/test-member-lifecycle-setup.sql",
     executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
@DisplayName("Member Lifecycle Cross-Module Test")
class MemberLifecycleCrossModuleTest {

    @TestBean EmailService emailServiceStub;

    // Make async event handlers run synchronously
    @TestConfiguration
    static class SyncConfig {
        @Bean TaskExecutor taskExecutor() { return new SyncTaskExecutor(); }
    }
}
```

`@CrossModuleTest` is a meta-annotation combining `@KlabisModuleTest(mode = ALL_DEPENDENCIES)`, `@AutoConfigureMockMvc`, `@CleanupTestData`, and `@Import(TestApplicationConfiguration.class)`.

Scope rules:
- Exists only for a flow that **crosses modules** — a single-module lifecycle belongs to unit level
- **Verify progression only** — status codes and minimal navigation checks
- **Never inject repositories** — verify state only through API responses
- **Not here:** anything covered by unit tests (response JSON structure, validation, security) or by playwright-bdd scenarios

## Security: @WithKlabisMockUser

```java
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
@WithSecurityContext(factory = WithKlabisMockUserSecurityContextFactory.class)
public @interface WithKlabisMockUser {
    String userId() default "";      // Random UUID if blank
    String memberId() default "";    // Blank = user without member record
    String username() default "";    // Default "ZBM8001"
    Authority[] authorities() default {};      // grants over everything
    TargetGrant[] targetGrants() default {};   // grants over specific targets
}
```

Usage:
```java
@Test
@WithKlabisMockUser(authorities = {Authority.MEMBERS_READ})
void adminCanReadMembers() { }

@Test
@WithKlabisMockUser(memberId = "uuid", username = "ZBM0101")
void memberCanUpdateOwnProfile() { }

@Test
@WithKlabisMockUser(targetGrants = @TargetGrant(authority = Authority.MEMBERS_EDIT_PROFILE,
        type = TargetType.MEMBER, ids = {"<member uuid>"}))
void delegateCanActForThatMemberOnly() { }
```

The annotation builds a `KlabisJwtAuthenticationToken` carrying a fixed `AuthorizationSnapshot`, so `@WebMvcTest`s never touch the permission tables. The `*WebMvcTest` meta-annotations import the shared `KlabisWebMvcSliceConfiguration` (clock, encryption, `HalFormsSupport`, `AuthorizationEvaluator`, `AuthorizationSnapshotProvider`) — a new slice imports that one class instead of listing the beans. Tokens built by hand in unit tests: `KlabisAuthenticationFactory.createAuthenticationToken(JwtParams, AuthorizationSnapshot)`. A `targetGrants` authority must be one with `GrantForm.SPECIFIC` in a real deployment — the test snapshot does not filter. See `authorization.md`.

Never use `@WithMockUser` — it creates a generic principal incompatible with `KlabisJwtAuthenticationToken`.

## Converter Tests

Test `Converter<S,T>` implementations with a plain Spring context importing only the generated impls — no MVC slice:

```java
@ExtendWith(SpringExtension.class)
@Import({MemberDetailsConverterImpl.class})
class MemberMappingTests {

    @Autowired MemberDetailsConverter detailsConverter;

    @Test
    void shouldMapMinorMemberWithGuardian() {
        Member member = MemberTestDataBuilder.aMember().withGuardian(...).build();
        MemberDetailsResponse response = detailsConverter.convert(member);

        assertThat(response.guardian()).isNotNull();
    }
}
```

Test various domain object states — active/suspended, adult/minor, with/without optional fields.

## Test Data Builders

Always use fluent builders — never construct domain objects inline:

```java
// Domain objects
Member member = MemberTestDataBuilder.aMember()
    .withId(UUID.randomUUID())
    .withFirstName("Jan")
    .withLastName("Novák")
    .build();

// Registration command
Member.RegisterMember command = MemberTestDataBuilder.aMember().toRegisterMemberCommand();

```

Builder provides sensible defaults — override only what is relevant to the test.
When adding a new aggregate, create corresponding `<Aggregate>TestDataBuilder`.

Never mock data objects (entities, value objects, DTOs) — always use real instances via builders.

## Custom Assertions

Use `MemberAssert` instead of raw `assertThat` for domain objects:

```java
MemberAssert.assertThat(result)
    .hasFirstName("Jan")
    .hasLastName("Novák")
    .isActive()
    .hasGuardian(null);
```

When adding a new aggregate, create a corresponding `<Aggregate>Assert` extending `AbstractAssert`.

## Memento Round-Trip Tests

Every Memento class needs a round-trip test:

```java
@Test
void shouldPreserveAllDataInRoundTrip() {
    Member original = MemberTestDataBuilder.aMember().withAllOptionalFields().build();

    MemberMemento memento = MemberMemento.from(original);
    Member reconstructed = memento.toMember();

    assertThat(reconstructed).usingRecursiveComparison().isEqualTo(original);
}

@Test
void shouldHandleNullOptionalFields() {
    Member original = MemberTestDataBuilder.aMember().build();  // minimal

    Member reconstructed = MemberMemento.from(original).toMember();

    assertThat(reconstructed).usingRecursiveComparison().isEqualTo(original);
}
```

## SQL Test Data

Pre-populate state for Spring tests via `@Sql` scripts in `src/test/resources/sql/`:

```java
@Sql(scripts = "/sql/test-members-setup.sql",
     executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
void shouldUpdateMember() { }
```

Use `@CleanupTestData` on committing tests (`@CrossModuleTest` includes it) — tests share a single H2 instance.

## Gotchas

| Problem | Solution |
|---------|----------|
| `@WebMvcTest` fails with `UnsatisfiedDependencyException` / `NoSuchBeanDefinition` | A web bean's dependency is missing in a `*WebMvcMockitoBeans` (also check `common` and `extraIncludes` modules) |
| Asserting published domain events | `@RecordApplicationEvents` + `ApplicationEvents`, not a custom `@EventListener` bean (`@Import` on the class splits the context cache key) |
| Domain events not fired in `@CrossModuleTest` | Add `SyncTaskExecutor` `@TestConfiguration` |
| `@DataJdbcTest` doesn't find custom repos | Add `includeFilters = @Filter(type = ANNOTATION, value = Repository.class)` |
| Tests interfere with each other in H2 | Use `@CleanupTestData` or `@Sql(statements = "DELETE FROM ...")` |
| `EntityLinks` not available in a `common` infrastructure `@WebMvcTest(controllers=...)` | Provide `@TestBean EntityLinks` via `HateoasTestingSupport.createModuleEntityLinks()` (not needed with `@ModuleSlicing`) |
| Duplicate-mock error on context bootstrap | Type already mocked by a `*WebMvcMockitoBeans` — use `@Autowired` |
| Test needs a mock of a repository, secondary port or adapter-package bean | Design smell — expose the data via a primary port (and load adapter beans for real); see "Mock only primary ports" |
| Another Spring context is created for a controller test | The test class adds its own `@MockitoBean`/`@Import`/profile — move it into the module's meta-annotation |
| `@WithMockUser` causes ClassCastException | Replace with `@WithKlabisMockUser` |
| Link authorization (`klabisLinkTo`/`klabisAfford`) depends on test order | The static `HalFormsSupport` instance is bound per test method by `HalFormsSupportInstanceTestExecutionListener` (`spring.factories`) and is `null` outside it (`@BeforeAll` code fails fast on `klabisAfford*`/`klabisLinkTo`); plain unit tests (no Spring extension) get one over the `SecurityContextHolder` authentication from the auto-detected `PlainHalFormsSupportExtension`; a class declaring `@TestExecutionListeners` must use `MERGE` |
| `MockMvc` assertion on `$._links`/`$._templates` fails although the endpoint works | Add `.accept(MediaTypes.HAL_FORMS_JSON)` — every HAL response also serves its bare `application/json` payload, which content negotiation picks by default |
