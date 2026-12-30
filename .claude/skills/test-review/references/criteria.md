# Test Review Criteria

Binding sources for test levels and mocking — read them first, do not restate them in findings:

- `.claude/skills/backend-patterns/references/testing-guide.md` — levels, "mock only boundaries", "higher levels don't repeat lower levels"
- `.claude/skills/backend-patterns/references/testing-webmvc.md` — what a `@<Module>WebMvcTest` slice verifies
- `.claude/rules/frontend-tests.md` — frontend levels and rules (mocking boundaries)
- `frontend/e2e/README.md` — E2E rules, "Not automated" header

## Contents
- Layers and cost order
- A. Placement (is the test on the right layer?)
- B. Construction (is the test built right?)
- Statistics
- Finding format

## Layers and Cost Order

Levels per stack: backend `testing-guide.md` (Test Levels), frontend `.claude/rules/frontend-tests.md` (unit, page tests in `frontend/src/pages/**`, E2E in `frontend/e2e`).

Cost order inside the backend unit layer: plain JUnit/Mockito < `@DataJdbcTest` < `@<Module>WebMvcTest` < `@KlabisModuleTest` < `@SpringBootTest`.

## A. Placement

For each test (method, `it`, `Scenario`):

1. **State the assertion** in one sentence: the behaviour it proves, not the clicks or calls.
2. **Find the deciding code.** Trace from the assertion to the production code that produces the outcome (aggregate method, service, controller/postprocessor, converter, React component/hook) and read it.
3. **Pick the lowest public entry point** that runs that code for real while mocking only allowed boundaries. Entry points: aggregate/value object, primary port, repository adapter, controller, listener, React component/hook. Never target a converter, mapper, memento or other internal helper — mapping stays in the WebMvc slice, persistence mapping in the repository test. Two exceptions are tested directly as a unit although they are not entry points: a `*RelationshipSource`, because the WebMvc slice only emulates grants, and a **deep component with many variations** (see `testing-guide.md`, "Test only public entry points"). Typical moves:
   - E2E checking a validation message, field visibility, permission matrix, button shown iff link/template, formatting → component test and/or WebMvc test.
   - E2E checking that the backend returns, filters or stores something → WebMvc or `@KlabisModuleTest`; the UI part → component/page test with a mocked HAL response.
   - Page test re-asserting a child component → component test, or drop.
   - `@CrossModuleTest` / multi-module `@KlabisModuleTest` whose assertion stays inside one module → single-module test, WebMvc slice or domain test.
   - `@KlabisModuleTest` checking only status, HAL link or validation error → WebMvc slice.
   - Scheduler, listener or controller test asserting selection, defaults or "today" logic → test on the application service or domain (`@FixedApplicationClock`); WebMvc tests stay as the regression net for status codes and links.
   - Spring test asserting a business rule or invariant → plain JUnit domain test.
4. **Keep it** when the assertion needs the layer: a user journey through UI + API (E2E), an event crossing modules (integration), real wiring/transactions/persistence (`@KlabisModuleTest`). Name what only this layer verifies.
5. **Search for an existing lower-level test** of the same assertion (class, endpoint, component, label). Found → the higher test is a **duplicate** (remove), not a move.

A test may **split**: some assertions move down, a thin journey stays.

**Removal needs a replacement at the same or lower level.** Remove or slim a test only when another test at the same or lower level asserts the same behaviour, including the same inputs and boundary values (a parameterized row counts only if that exact input is among the rows). Name that test in `action`. Coverage only through a higher layer (e.g. a listener's effect in a module test instead of event publication in the repository test) does not count: write the replacement first. A test of framework or generated behaviour may go without replacement only when the user agrees explicitly; mark it `remove (no replacement: <reason>)`.

Never propose a move that needs mocking a class of the module under test, a new Spring context without reason, or asserting localized message text instead of field keys.

## B. Construction

Mark as suspicious a test that:

- tests a method that is not a public entry point of its layer (aggregate/primary port/controller/component API), or a dedicated test of an internal class (converter, mapper, memento, package-private helper) — fold its assertions into the entry-point test. Not a finding when the class is a deep component with a matrix of variations that would only complicate the entry-point test; then check instead that the matrix is parameterized where possible and that the entry-point test has one representative case proving the wiring. When only one or two cases would move, propose the move,
- mocks anything other than `@PrimaryPort` / `@SecondaryPort` (backend) or the boundaries listed in `.claude/rules/frontend-tests.md` (frontend),
- mocks a class of its own module (domain object, domain service, mapper, converter, helper) or its own child component/hook,
- mocks data objects — entities, value objects, DTOs, mementos,
- mocks more than 3 collaborators,
- tests what the compiler or a framework generates (record `equals`/`hashCode`, Spring binding, one-line delegation),
- is a matrix written as separate tests instead of one `@ParameterizedTest` / `it.each`.

## Statistics

Count tests in scope per module:

- Backend: Mockito/plain unit, `@DataJdbcTest`, `@<Module>WebMvcTest`, `@KlabisModuleTest`, `@CrossModuleTest`, `@SpringBootTest`.
- Frontend: component/hook/util tests, page tests, E2E scenarios.

## Finding Format

One entry per candidate:

```
- id: <short id, e.g. P3 / C7>
  test: <path>#<method> | <feature> › Scenario "<title>"
  kind: placement | construction
  asserts: <one sentence>
  problem: <what is wrong; for placement: current → target layer>
  target: <concrete test class/file, new or existing>
  action: move | split (<what stays>) | remove (duplicate of <same-or-lower-level test>) | remove (no replacement: <reason>) | rewrite
  why: <deciding code and why the target exercises it for real>
```

End with: tests reviewed, candidates found, statistics.
