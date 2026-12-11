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
