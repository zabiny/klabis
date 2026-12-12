---
paths:
  - "backend/src/test/**"
---

# Backend tests

- Test levels, mocking rules and domain/service/repository tests: `backend-patterns` skill, `references/testing-guide.md`. Controller tests: `references/testing-webmvc.md`.
- Running tests (test-runner agent only, never Gradle in parallel): `backend/CLAUDE.md` → Testing.

## `@WebMvcTest` slices and security

- `AccountStatusValidationFilter` needs a `UserService` bean. Put `@WithPostprocessors` (auto-mocks `UserService` + `UserDetailsService`) on any `@WebMvcTest` that imports or scans security configuration — without it the slice fails with `UnsatisfiedDependencyException` on `accountStatusValidationFilter`.
- Slices get the authorization beans and the `HalFormsSupport` bean from `KlabisWebMvcSliceConfiguration`; `HalFormsSupport.klabisAfford*`/`klabisLinkTo` fail fast when no bean is bound (the static instance is bound per test by `HalFormsSupportInstanceTestExecutionListener`).
- `@WithKlabisMockUser(authorities = …, targetGrants = @TargetGrant(…))` builds a token with a fixed permission snapshot, so slices need no permission tables.
- Owner access is a self-grant: tests need `@WithKlabisMockUser(memberId = "...", targetGrants = @TargetGrant(…))` granting the user access to themself. `@WithMockUser` creates a plain token without `memberIdUuid`.

## Time in tests

- Pin time with `@FixedApplicationClock("…Z")` (method or class, `zone` for the date line); it covers both `ApplicationClock` and the injected `Clock` and resets after each test.
- Replacing the `Clock` bean (`@TestBean`) controls beans only — domain timestamps and domain-event `occurredAt` keep reading `ApplicationClock`.
- Scheduler, listener and controller-default logic is tested on the application service under `@FixedApplicationClock`, not through the scheduler or listener. WebMvc tests stay as the regression net for status codes and links.
- Transitional: tests of code in the frozen ArchUnit store (`backend/src/test/resources/archunit_store`) predate this — do not copy their pattern.
- `@DataJdbcTest` slices get `ClockConfiguration` from `META-INF/spring/…AutoConfigureDataJdbc.imports` (test resources); do not `@Import` it per test.
