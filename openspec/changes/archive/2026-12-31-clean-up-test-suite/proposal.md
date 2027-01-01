## Why

A review of all backend, frontend and E2E tests found 375 places where a test is on a more expensive layer than it needs, repeats another test, cannot fail for the reason it names, or breaks the project's test rules. The suite is slower and larger than the behaviour it protects, and some green tests protect nothing.

This change applies the agreed findings: every behaviour is tested once, at the lowest layer that can verify it.

## What Changes

- **E2E scenarios** whose assertions are covered by both a frontend and a backend test are removed; missing lower tests are written first. Removed scenarios are listed in the feature's "Not automated" header.
- **Tests move to a cheaper layer:** Spring integration tests to WebMvc, repository or plain unit tests; page tests to component tests.
- **Tests that cannot fail** are rewritten, replaced or removed.
- **Duplicates and tests of compiler or framework behaviour** are removed.
- **Mocks of own classes, components and hooks** are replaced by the real ones; only boundaries stay mocked.
- **Matrices** written as separate tests become parameterized tests with the same inputs.
- **New tests** close gaps found on the way, e.g. a stale save of an event (optimistic lock) and the wiring that removes a member who came of age from their legal guardian group.

About 1,370 test methods are removed, moved or merged in 366 findings. The findings are in `findings/`, the rules and exceptions in `design.md`. The final report compares line and branch coverage before and after.

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/users/spec.md`: unaffected. The rule that a password must not contain personal information keeps its tests, although production code does not call the check today (see "Findings outside this change" in `design.md`).
- `openspec/specs/user-groups/spec.md`, `openspec/specs/events/spec.md`, `openspec/specs/event-registrations/spec.md`: unaffected; the rules keep a test at the same or a lower layer.

**Why no spec update is needed:** only test code and test documentation change. No file under `backend/src/main` and no non-test file under `frontend/src` is touched.

## Impact

- **Backend tests:** all modules under `backend/src/test/java/com/klabis`.
- **Frontend tests:** `frontend/src/**/*.test.ts(x)` and shared fixtures.
- **E2E:** features, steps and "Not automated" headers in `frontend/e2e`.
- **Related change:** `remove-unused-backend-code` deletes unused production code together with its 32 tests. Those tests are not touched here. Implement it first if possible, both changes edit some of the same test files.
