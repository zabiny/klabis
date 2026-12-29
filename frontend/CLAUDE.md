# Frontend Development Guide

## Rules and skills

Area-specific conventions load automatically from `.claude/rules/` (`frontend-ui.md`, `frontend-tests.md`, `frontend-auth.md`, `e2e.md`); they point to the `hal-navigator-patterns` and `gherkin-bdd` skills.

Localization (`src/localization/labels.ts`, Czech only) → `.claude/rules/frontend-ui.md`.

## Development Workflow

**Important:** Backend must be running on `https://localhost:8443` for API proxying to work.

### Testing

**IMPORTANT:** Run unit tests (Vitest) only through the `developer:test-runner` agent (subagents that cannot spawn agents use the `mcp__plugin_developer_test-runner__run_frontend_tests` MCP tool directly). Never run `npm test` directly. E2E tests are separate — see [E2E Tests](e2e/README.md).

Test levels and how to write unit/page tests → `.claude/rules/frontend-tests.md`.

### E2E Tests

Playwright + playwright-bdd scenarios drive a running Klabis instance through the browser. They are never part of `npm test`; see [`e2e/README.md`](e2e/README.md) for commands, rules and the step vocabulary.

### Deployment

```bash
# Build and copy to backend static resources
npm run publish-frontend-resources

# This command:
# 1. Runs all tests (npm run test) - MUST PASS before proceeding
# 2. Runs production build (npm run build)
# 3. Clears backend/src/main/resources/static/
# 4. Copies dist/* to backend static resources
# 5. Stages changes in git

# Note: If tests fail, the deployment is aborted (build won't run)
```

## Related Documentation

- **Backend API:** `../backend/CLAUDE.md`
- **Main Project:** `../CLAUDE.md`
