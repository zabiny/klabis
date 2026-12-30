## Context

The review (skill `test-review`, criteria in `.claude/skills/test-review/references/criteria.md`) covered the whole test suite. The findings were written by reading the code; no test was run. Only a part of them was re-checked against the test bodies, so each finding is a verified-by-reading proposal, not a proven replacement.

Test levels and mocking rules: `.claude/skills/backend-patterns/references/testing-guide.md`, `testing-webmvc.md`, `.claude/rules/frontend-tests.md`, `frontend/e2e/README.md`.

## Goals / Non-Goals

**Goals:**
- Each behaviour is tested once, at the lowest layer that can verify it.
- No behaviour loses its last test unless this was agreed and recorded.

**Non-Goals:**
- Changing production code. A task that turns out to need it is reported and skipped.
- Deleting unused production code and its tests (change `remove-unused-backend-code`).
- Fixing the application defects listed below.

## Decisions

### D1. A test is removed only after its replacement is proven

1. Open the source test and the replacement named in the finding.
2. Compare the assertion and the inputs, including boundary values. A parameterized row counts only when that exact input is among the rows.
3. When something is missing, add it to the lower test first and see it pass.
4. Remove or slim the source test and add a row to `removal-log.md`.

If no equal replacement exists and the finding does not say `no replacement`, the test stays and the reason goes into `removal-log.md`.

A replacement may itself be removed by another finding. Check `removal-log.md` and the other findings of the same file before relying on it.

### D2. E2E scenarios need both halves covered

A scenario is removed only when its frontend part and its backend part are each asserted by a lower test.

### D3. Removal without replacement is limited to what was agreed

Findings marked `no replacement` were agreed: compiler, framework or static-data behaviour, one-line delegation, tests that never run or assert nothing, and removed or unreachable states. Nothing else may be removed without a replacement.

Knowingly left unchecked: the default client addresses in `application.yml` (B07-P1) and the `[trace=` marker in the log pattern (B11-C1).

### D4. Deep components with many variations keep their own unit test

"Test only public entry points" has an exception for an internal class whose logic has a matrix of input combinations (`testing-guide.md`). Review findings that would have moved these tests up were rejected:

| Test | Decision |
|---|---|
| `EventTransportChoiceTest`, `CapacityAllocationTest`, `InterfaceMethodSecurityAnnotationsTest`, `UserAgentDescriberTest`, `PhoneNumberNormalizerTest` | unchanged |
| `ICalendarRendererTest` | stays, three duplicate escaping tests removed |
| `AccommodationListCsvRendererTest` | stays, 11 methods merged into about 6 cases; the controller test asserts one whole row |
| `RegisteredListCsvRendererTest`, `TransportListCsvRendererTest` | stay without the two tests that repeat the controller test |

### D5. Tests of the personal-information password rule stay

`PasswordComplexityValidator#validate` has no production caller, but the `users` spec requires the rule. Its 7 tests and `UsersErrorTypesTest#personalInformation` stay.

### D6. One commit per module, risky frontend rewrites last

Each section of `tasks.md` is committed on its own after its tests pass. Rewrites that replace mocks of own frontend components come last: they remove almost nothing and carry the highest risk. Backend tests run one module at a time.

### D7. The final report compares line and branch coverage

Coverage is measured before the first change and after the last one with the tools the project already has: JaCoCo on the backend, Vitest (v8) on the frontend. `coverage-report.md` shows covered lines and branches before and after, per backend module and per frontend directory.

- Both measurements must be over the same production code. When `main` was merged in the meantime, the baseline is measured again on the merged `main`.
- Every drop is explained by the findings that caused it (e.g. removed tests of generated or trivial code, D3) or fixed by adding the missing lower test. A drop in domain or application logic is always fixed.
- E2E tests are not part of the numbers.
- Unchanged coverage does not prove that nothing was lost: a line can run without being asserted. It is an extra check, D1 stays the rule for every removal.

## Risks / Trade-offs

- [A replacement does not assert the same thing] → D1; when in doubt the test stays.
- [Long-lived branch conflicts with other work on tests] → one commit per module, merge `main` regularly.
- [Line numbers in `findings/` drift] → the method name decides.
- [A few tests move to a more expensive layer] → limited to one or two cases per class, see D4.

## Findings outside this change

Found by reading the code, not reproduced by running it; tracked as issues:

1. #539: a password may contain the user's name or registration number and has no maximum length, although the `users` spec forbids both.
2. #540: `HalSubresourceProvider` renders "not found" while its parent resource is loading. Not visible today, because every page renders it inside `HalPageGate`.
3. #541: assigning an invalid authority does not list the valid ones, although the `users` spec requires it. Decided: the general error stays and the spec is aligned.
