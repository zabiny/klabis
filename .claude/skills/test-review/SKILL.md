---
name: test-review
description: This skill should be used when the user asks to "review tests", "review test structure", "find tests that can move to a lower layer", "optimize e2e / integration / unit tests", "check if tests are on the right level", "find duplicate tests", "find suspicious tests" or "zkontroluj testy" — for tests changed on the branch, a backend module or given files, backend and frontend including E2E. Reviews test placement (lowest possible layer, duplicates across layers) and construction (mocking, entry points), walks the user through each finding and produces a spec-free OpenSpec change or applies the agreed fixes.
argument-hint: "[branch | <module> | <test files...>] [apply]"
---

# Test Review

Pipeline: **scope → parallel analysis → report → decide with user → change or apply.**

Goal: every behaviour tested once, at the lowest layer that can verify it, with tests built per project rules. The criteria live in `references/criteria.md`; this file holds only the workflow.

## Phase 1: Scope

Arguments: `$ARGUMENTS`

- empty or `branch` — tests changed on the current branch (default, below)
- `<module>` — a backend root package name, e.g. `members`, `events`
- `<test files...>` — paths or globs of test files / feature files
- `apply` — apply the agreed fixes directly instead of creating an OpenSpec change (Phase 5)

Without arguments, use the scope named in the conversation; if none, take tests changed on the current branch, committed and uncommitted:

```bash
git diff --name-status main...HEAD -- '*Test.java' '*Tests.java' '*.test.ts' '*.test.tsx' 'frontend/e2e/**'
git status --porcelain -- backend/src/test frontend/src frontend/e2e
```

Review added and modified tests; skip deleted ones. For a modified file, focus on the changed tests (`git diff main -- <file>`).

A module scope means one backend root package (`backend/src/test/java/com/klabis/<module>`) plus its frontend and E2E tests when the user asks for them.

## Phase 2: Parallel Analysis

Split the scope into batches: one per backend module, one for frontend unit/page tests, one for E2E. Merge small batches — up to ~15 test files fit one batch.

Spawn one `general-purpose` agent per batch with `model: sonnet`, in parallel. Prompt template:

```
Review these Klabis tests: <file list, with "focus on changed tests: <methods>" where relevant>.
Read .claude/skills/test-review/references/criteria.md (relative to the repository root) and the sources it lists, then apply sections A (placement) and B (construction) to every test in scope.
To judge placement, read the production code that decides each assertion and search the whole repository for existing lower-level tests of it.
Read-only: do not modify any file.
Return only candidates in the "Finding format" of criteria.md, plus the statistics. No prose.
```

Verify each returned finding before reporting it: open the test and the cited target, drop false positives (e.g. a "duplicate" whose lower test asserts something else).

## Phase 3: Report

Show the user, in Czech:

1. Statistics per module.
2. Placement candidates grouped by move (E2E → lower, integration → unit, unit → cheaper unit), slowest test removed first.
3. Construction findings.

Each line: id, test, what it asserts, proposed action and target.

## Phase 4: Decide with the User

Walk through the findings one at a time. For each: show the test details and what exactly is wrong, propose 1–3 fixes with the recommended one first, and let the user decide or suggest another fix. Never decide yourself; one question per message. Group trivially identical findings (same fix, same file) into one question.

Then show the summary of decisions and ask for final confirmation.

## Phase 5: Output

After confirmation, by default create a spec-free OpenSpec change with the agreed fixes via the `openspec-ext:propose-refactor` skill — one task per test file or move, each naming source test, target test and action.

Apply the fixes directly only with the `apply` argument or when the user explicitly asks for it. Then:

- Backend tests follow `backend-patterns`; frontend tests follow `.claude/rules/frontend-tests.md`; E2E follows `frontend/e2e/README.md` and `gherkin-bdd` (delegate E2E work to the `e2e-tester` agent). A removed scenario goes into the feature's "Not automated" header with the test that now covers it.
- Never change production code. A move that needs a production change (missing accessible name, untestable seam) is reported instead.
- Write the lower-level test first and make it pass, then remove or slim the higher-level one. Never remove a test whose behaviour no same-or-lower-level test asserts (`references/criteria.md`, Removal); before finishing, list every removed test method with its replacement.
- Run tests only via the `developer:test-runner` agent, foreground, one module at a time (see `backend/CLAUDE.md` → Testing). E2E needs a running instance (`./runLocalEnvironment.sh`, check ports 8443/3000 first).

## Additional Resources

- **`references/criteria.md`** — layers and cost order, placement and construction criteria, statistics, finding format.
