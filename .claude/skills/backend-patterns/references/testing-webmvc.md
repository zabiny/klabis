# Controller Tests (`@<Module>WebMvcTest`)

REST adapter tests: one shared Spring context per module. Test levels and general rules are in
`testing-guide.md`.

## Contents
- One test context per module
- Per-module meta-annotation
- What to mock
- Slice-context rules
- Gotchas

## One test context per module

Each controller has **one primary test, a `@WebMvcTest`**, and all controllers of a module share **one Spring context**. Everything about the controller's HTTP contract goes there: request mapping, status codes, security (401/403 through the real filter chain with `@WithKlabisMockUser`), and links/affordances rendered by postprocessors. Assert links on the controller's response in a `@Nested` class. Do not write separate postprocessor unit tests or `@KlabisModuleTest` security tests. Cross-module scenarios go in `@CrossModuleTest` classes in the module root package, not in `restapi`.

Reference: `com.klabis.members.MembersWebMvcTest`, plus `MemberDetailApiTest`, `MemberEndpointSecurityApiTest` (401/403 matrix) and `MemberLegalGuardianGroupLinksApiTest` (postprocessor links). Only the `common` infrastructure tests are exempt: `common` is not a module, so they use `@CommonSliceTest` with their own test controller (`@WebMvcTest(controllers = ...)` + `CommonInfrastructureWebMvcSetup`).

## Per-module meta-annotation

```java
@WebMvcTest                                   // no `controllers` filter — all module controllers share one context
@ModuleSlicing(module = "members", extraIncludes = {"groups.freegroup", "groups.traininggroup", "calendar", "sync"},
        mode = ApplicationModuleTest.BootstrapMode.STANDALONE, verifyAutomatically = false)
@ActiveProfiles("test")
@Import(KlabisWebMvcSliceConfiguration.class)
@MembersWebMvcMockitoBeans
@CommonWebMvcMockitoBeans
@FreeGroupWebMvcMockitoBeans
@TrainingGroupWebMvcMockitoBeans
@CalendarWebMvcMockitoBeans
@SyncWebMvcMockitoBeans
public @interface MembersWebMvcTest {}
```

- `@ModuleSlicing` loads the module's real beans (controllers, postprocessors, converters) plus the `common` beans (`common` is not a module; they are imported explicitly). The meta-annotation lives in `com.klabis.<module>` and names `module` explicitly.
- `KlabisWebMvcSliceConfiguration` provides the clock, encryption, `HalFormsSupport`, `AuthorizationEvaluator` and `AuthorizationSnapshotProvider`. A new slice imports this one class instead of listing those beans.
- List a module in `extraIncludes` only if its postprocessors add links that the tests assert (members: `groups.traininggroup` → `trainingGroup`, `calendar` → `ical-token`, `sync` → sync link). The same applies to a module whose port another module's controller injects, such as `sync`'s `SynchronizationPort`. Add that module and compose its `*WebMvcMockitoBeans`; do not mock the port directly. An included module loads **all** its web beans, so each one needs its `*WebMvcMockitoBeans`. A `@KlabisModuleTest` whose controllers need a foreign port likewise needs `extraIncludes = "sync"`.

## What to mock

The test mocks only **primary ports** (`@PrimaryPort`, its own module's and other modules'), plus `UserDetailsService`, which the framework requires.
- Never mock beans of the REST adapter package (converters, renderers, mappers); load the real ones.
- Never mock repositories or secondary ports. If a controller or postprocessor needs one, it is bypassing the primary port: extend the primary port instead.
- An external client (`OrisApiClient`) may be mocked only when the adapter calls it directly.

`<Module>WebMvcMockitoBeans` lives in the owning module's test sources (e.g. `com.klabis.groups.freegroup.FreeGroupWebMvcMockitoBeans`). It bundles `@MockitoBean(types=...)` for every port that the module's web beans need. Each type is mocked in exactly one such annotation, the one of the module that defines it. For example, `common` owns `UserService`, `UserDetailsService`, `PasswordChangePort`, `PermissionService` and `OrisClubKeyPort`. When a web bean gains a dependency, add the mock there, not in a test.

Optional, feature-flag and profile-gated beans (`Optional<T>`, e.g. `MemberDiscoveryPort`) never go into a `*WebMvcMockitoBeans`. A dedicated test class declares that mock itself (`MemberOrisImportEnabledApiTest`). A shared-context class (`MemberOrisImportDisabledApiTest`) covers "feature off": endpoint 404, affordance absent. Do not make a required dependency `Optional<T>` just to simplify tests.

## Slice-context rules

- **One context per module.** A test declares no `@MockitoBean`, `@Import`, `@ActiveProfiles` or `@TestPropertySource` of its own, because any difference creates a new context. Inject mocks with `@Autowired` and stub them; `reset` happens automatically. A genuinely different configuration (e.g. a feature flag) gets a separate, deliberately named test class. Keep these to a minimum.
- `Converter<S,T>` beans are always in the slice, so never `@Import` or mock one (see `dto-mapping.md`).
- `EntityLinks` comes from the real context.
- For 403 tests, stub the primary ports so a permitted request would succeed, then assert that the filter chain rejects the request.
- PATCH controllers without `If-Match`: stub both `prefilledUpdateCommand(...)` and the update method. With `If-Match`: stub the update method with `doAnswer` which applies the passed function to a stored aggregate (see `rest-controller.md`).

## Gotchas

| Problem | Solution |
|---------|----------|
| `UnsatisfiedDependencyException` / `NoSuchBeanDefinition` | A web bean's dependency is missing from a `*WebMvcMockitoBeans`. Check `common` and the `extraIncludes` modules too. |
| Duplicate-mock error on context bootstrap | The type is already mocked by a `*WebMvcMockitoBeans`; use `@Autowired` |
| An extra Spring context is created | The test class adds its own `@MockitoBean`/`@Import`/profile; move it into the meta-annotation |
| A test needs a mock of a repository or an adapter-package bean | Design smell: expose the data through a primary port |
| Assertion on `$._links`/`$._templates` fails although the endpoint works | Add `.accept(MediaTypes.HAL_FORMS_JSON)`. Every HAL response also serves a bare `application/json` payload, which content negotiation picks by default. |
| `EntityLinks` missing in a `common` `@WebMvcTest(controllers=...)` | `@TestBean EntityLinks` via `HateoasTestingSupport.createModuleEntityLinks()` |
