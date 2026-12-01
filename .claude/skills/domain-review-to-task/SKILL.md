---
name: domain-review-to-task
description: This skill should be used when the user asks to "review the domain layer of <module>", "audit domain code for maintainability", "review domain code and create fix tasks", or wants a structured review-to-refactoring pipeline for backend modules. Runs parallel reviewers, filters false positives and resolves implementation variants with the user, checks OpenSpec specs for conflicts, and produces a spec-free OpenSpec change ready for implementation.
---

# Domain Review to Refactoring Change

Orchestrates a structured pipeline: **review → filter → decide → spec-check → spec-free change**.

The goal is to turn a domain-layer code review into a well-defined, implementation-ready spec-free OpenSpec change — with the user making every design decision along the way.

## Phase 1: Parallel Domain Review

Launch one `developer:code-reviewer` agent per module **in parallel**. Each agent reviews the module's domain layer with a focused prompt.

The user specifies which modules to review. If not specified, ask.

### Agent prompt template

For each module, spawn a code-reviewer agent with this prompt (adapt module name):

```
Review the domain layer of the "{module}" module in the backend for maintainability issues. Focus on:
- Business rules that are duplicated across multiple places
- Logic that should be in the domain but is in application/infrastructure layer
- Inconsistent patterns or abstractions
- Domain model anemia (logic outside aggregates/entities)
- Any other maintainability concerns

The backend is at {backend_path}

Start by finding all domain-layer files in the {module} module (look for packages like domain, model, aggregate, entity, valueobject, etc.). Read all domain files thoroughly, then also check application services/ports to see if business logic leaked there.

Produce a detailed review with specific file:line references for each issue found.
```

### Presenting results

After all agents complete, compile results into a single summary table per module. Each issue gets:
- Issue number (sequential across all modules)
- Short description
- Severity (Critical / Important / Moderate)
- File reference

Group cross-cutting patterns at the end (e.g., "duplicated business rules appear in 3 modules").

## Phase 2: Filter False Positives

Present the full table to the user and explicitly ask them to identify:
- **Intentional designs** — things that look like issues but are deliberate choices
- **Low-priority items to skip** — not worth fixing now

Remove flagged items from the working list. Acknowledge the user's reasoning for each removal — this avoids re-raising the same concerns later.

Keep track of the final validated issue list for subsequent phases.

## Phase 3: Grill Session — Resolve Implementation Variants

For each remaining issue where there are multiple reasonable implementation approaches, run a grill-me style interview with the user. The purpose is to reach a concrete decision, not to explore open-endedly.

### How to conduct the grill session

Walk through issues one by one. For each issue:

1. **Read the relevant code** — understand the current state before asking
2. **Present 2-3 concrete variants** with trade-offs. Name them (Varianta A/B/C) for easy reference
3. **State your recommendation** with reasoning
4. **Ask one question at a time** — wait for the user's answer before moving to the next issue
5. **If a question can be answered by reading code, read the code instead of asking**

Some issues have obvious fixes (e.g., a clear bug). Don't grill on those — state the fix and confirm. Save the interview for genuinely ambiguous decisions.

When issues are coupled (fixing one affects another), note the dependency and resolve them in the right order.

Record each decision as: issue number + chosen variant + brief rationale.

## Phase 4: OpenSpec Specification Check

Read all relevant OpenSpec specifications from `openspec/specs/` that relate to the affected modules.

For each validated issue, verify:
- The proposed fix does **not** change observable API behavior specified in specs
- If a fix would require spec changes, flag it and recommend either:
  - Adjusting the fix to stay within spec boundaries, or
  - Creating an OpenSpec proposal instead of a task

Only proceed to change creation if all fixes are confirmed as pure refactoring (no functional changes).

## Phase 5: Create a Spec-Free OpenSpec Change

Use the `openspec-ext:propose-refactor` skill to create the change. Provide it with:
- The validated issue list with agreed implementation decisions
- File references for each issue
- The confirmation that specs were checked and no conflicts exist

### Change content expectations

- **Proposal — what changes**: one item per validated issue, describing WHAT to change (not HOW), except where a specific approach was agreed in the grill session — then include that decision
- **Proposal — out of scope**: the false positives and skipped items from Phase 2, so they are not re-raised
- **Tasks**: one task per issue with a testable success criterion, plus "all existing tests pass"; order them by the coupling found in Phase 3 (e.g. "fix #12 before #11 — port signature change affects command records")
