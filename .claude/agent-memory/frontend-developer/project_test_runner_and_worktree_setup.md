---
name: test-runner-and-worktree-setup
description: run_frontend_tests takes one path substring per run; fresh worktree needs npm ci in tools/openapi-bundle before openapi/build
metadata:
  type: project
---

- `run_frontend_tests` joins several `filters` with `|` into one vitest path substring, so two or more filters give "No test files found". Pass one filter per run.
- In a fresh worktree the generated API types are missing and `npm run openapi` fails on package `yaml` until `npm ci` is run in `tools/openapi-bundle`.
- Sharded full runs on a loaded machine (parallel Gradle from another agent) produce random 5000ms timeouts in userEvent-heavy tests; they pass alone. Keep page integration tests cheap (`fireEvent.change` for filling).
