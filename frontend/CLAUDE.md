# Frontend Development Guide

## Rules and skills

Area-specific conventions load automatically from `.claude/rules/` (`frontend-ui.md`, `frontend-tests.md`, `e2e.md`); they point to the `hal-navigator-patterns` and `gherkin-bdd` skills.

## Localization

- **System:** In-house `src/localization/labels.ts` — no i18n framework (single language: Czech)
- **Usage:** `import { labels, getFieldLabel, getTemplateLabel, getNavLabel, getEnumLabel } from '@/localization'`
- **Field override:** `getFieldLabel('eventDate', { eventDate: 'Custom label' })` — per-form override via second arg
- **Legacy:** `constants/messages.ts` re-exports from localization — new code should import `@/localization` directly
- **HAL integration:** `getTemplateLabel` used in `HalFormTemplateButton`, `getFieldLabel` in `HalFormsInput`, `getNavLabel` in `useRootNavigation`

## Development Workflow

**Important:** Backend must be running on `https://localhost:8443` for API proxying to work.

### Testing

**IMPORTANT:** Always use the `test-runner` agent to execute unit tests (Vitest). Never run `npm test` directly. E2E tests are separate — see [E2E Tests](e2e/README.md).

**Test Configuration (Vitest):**

- Test files: `src/**/*.{test,spec}.{ts,tsx}`
- Setup file: `src/setupTests.ts`
- Environment: jsdom
- Coverage provider: v8

Test levels and how to write unit/page tests → `.claude/rules/frontend-tests.md`.

### E2E Tests

Playwright + playwright-bdd scenarios drive a running Klabis instance through the browser. They are never part of `npm test`; see [`e2e/README.md`](e2e/README.md) for commands, rules and the step vocabulary.

### Deployment

```bash
# Build and copy to backend static resources
npm run refresh-backend-server-resources

# This command:
# 1. Runs all tests (npm run test) - MUST PASS before proceeding
# 2. Runs production build (npm run build)
# 3. Clears backend/src/main/resources/static/
# 4. Copies dist/* to backend static resources
# 5. Stages changes in git

# Note: If tests fail, the deployment is aborted (build won't run)
```

- Always run `refresh-backend-server-resources` before commit if frontend files have been changed. 

## API Integration

### OpenAPI Client Generation

```bash
# Bundles docs/openapi/spec/ into ../docs/openapi/klabis-full.json, then generates types from it
npm run openapi

# Outputs: ./src/api/klabisApi.d.ts, ./src/api/halTypes.ts
```

**Important:** `docs/openapi/spec/` is the source of truth; `klabis-full.json`, `klabisApi.d.ts`
and `halTypes.ts` are all gitignored build artifacts. `npm run openapi` regenerates the bundle
and both type files in one command — no separate `./gradlew openapiBundle` step needed. It also
runs automatically as a `pre*` hook before `dev`, `build`, `test` and `lint`, so a fresh checkout
works without a manual step.

### API Setup

API client configured in `src/api/setup.ts`:

- **Base URL:** Auto-detected (`/api` in dev, proxied to backend)
- **Authentication:** OAuth2 Bearer tokens via `authorizedFetch`
- **HATEOAS:** HAL+JSON support in `src/api/hateoas.ts`
- **Klabis API types:** Type definitions in [klabisApi.d.ts](src/api/klabisApi.d.ts). Shall be used for typesafe work with requests and responses (export needed types through [index.ts](src/api/index.ts))

### HATEOAS Conventions

Navigate via `_links` relations, never hardcode URLs. See `hal-navigator-patterns` skill for detailed component patterns.

Key utilities in `src/api/hateoas.ts`: `getLink()`, `getLinkHref()`, `followLink()`, `getEmbedded()`.

## Authentication (OAuth2/OIDC)

### Configuration

OAuth2 client configured in `src/api/klabisUserManager.ts`:

- **Flow:** Authorization Code with PKCE
- **Authority:** `/` (proxied to `https://localhost:8443` in dev)
- **Client ID / Secret / Scopes:** read from Vite env vars `VITE_OAUTH_CLIENT_ID`, `VITE_OAUTH_CLIENT_SECRET`, `VITE_OAUTH_SCOPE`
- **Production defaults** (in `frontend/.env`): `klabis-web` public client, no secret — matches the deployed configuration

### Vite environment variables for OAuth2

| Variable | Default (`.env`) | Local-dev (`.env.development.local`) |
|---|---|---|
| `VITE_OAUTH_CLIENT_ID` | `klabis-web` | `klabis-web-local` |
| `VITE_OAUTH_CLIENT_SECRET` | _(empty — public client)_ | `local-dev-secret-please-change-nothing` |
| `VITE_OAUTH_SCOPE` | `openid profile MEMBERS EVENTS` | `openid profile MEMBERS EVENTS` |

**Local development:** Copy `frontend/.env.development.local.example` to `frontend/.env.development.local` (gitignored via `*.local`). `runLocalEnvironment.sh` does this automatically on first run.

When `VITE_OAUTH_CLIENT_SECRET` is non-empty, `oidc-client-ts` uses `client_secret_post` authentication at the token endpoint, and the backend returns a `refresh_token`. This enables refresh-token-based silent renewal at `http://localhost:3000` (cross-origin from `:8443` where iframe-based renewal cannot carry the session cookie).

**Production** builds use the public `klabis-web` client (empty secret). Silent renewal in production works via the iframe path because the SPA runs same-origin with the backend on `:8443`.

## Key Conventions

- TanStack Query: `refetchOnWindowFocus: false`, `retry: 1`
- Forms: Formik + Yup, bindings via `formik-mui` and `formik-mui-x-date-pickers`

## Gotchas & Best Practices

### 0. Process Management

Always check if frontend is already running before starting — see root `CLAUDE.md`.

### 1. OAuth2 Errors

If getting 401: verify backend is running, check Network tab for `/oauth2/authorize` response, verify `access_token` scopes. Only authorization code flow is supported (not password grant).

### 2. Build Output

After `npm run build`, **always** run `npm run refresh-backend-server-resources` to update backend static files.

Code conventions (HAL links, generated types, localization, icons, TanStack mutations) → `.claude/rules/frontend-ui.md`.

## Related Documentation

- **Backend API:** `../backend/CLAUDE.md`
- **API Specification:** `../docs/openapi/spec/` (source of truth; `klabis-full.json` is the generated bundle)
- **Main Project:** `../CLAUDE.md`