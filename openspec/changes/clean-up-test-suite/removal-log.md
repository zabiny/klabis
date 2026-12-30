# Removal log

## Baseline

Measured on commit `bc882263514376352899112e59cc4c59dff612a5`, before any test change.

| Suite | Test files | Test methods in source | Executed tests | Result |
|---|---:|---:|---:|---|
| Backend (`backend/src/test/java`) | 569 files with tests (631 Java files) in 1482 test classes incl. nested | 6041 (5831 `@Test`, 210 `@ParameterizedTest`) | 6749 | 6736 passed, 13 skipped, 0 failed |
| Frontend (`frontend/src`) | 244 | - | 3930 | 3930 passed |

The backend test runner reports the run as "6749/6749 passed"; the 13 skipped tests are visible only in the JUnit XML:
`MonitoringEndpointsTests` (3), `OidcFlowCrossModuleTest` (1), `OidcUserInfoEndpointTest` (6), `ModularEventsTest$EventRetryFlowTests` (1), `TokenHashTest$SecurityTimingAttackPrevention` (2).

Not counted: Playwright E2E scenarios and the tests of `tools/openapi-bundle`.

## Removed tests

| Removed test method | Finding id | Replacement test or "none: <reason>" |
|---|---|---|
