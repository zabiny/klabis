---
paths:
  - "backend/src/test/**"
---

# Backend tests

- Test levels, mocking rules, `@WithKlabisMockUser`, time (`@FixedApplicationClock`) and domain/service/repository tests: `backend-patterns` skill, `references/testing-guide.md`. Controller tests: `references/testing-webmvc.md`.
- Running tests: `backend/CLAUDE.md` → Testing.

## `@WebMvcTest` slices and security

- `AccountStatusValidationFilter` needs a `UserService` bean. Put `@WithPostprocessors` (auto-mocks `UserService` + `UserDetailsService`) on any `@WebMvcTest` that imports or scans security configuration — without it the slice fails with `UnsatisfiedDependencyException` on `accountStatusValidationFilter`.
