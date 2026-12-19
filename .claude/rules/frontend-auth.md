---
paths:
  - "frontend/src/api/klabisUserManager.ts"
  - "frontend/src/api/tokenRenewalState.ts"
  - "frontend/src/api/authorizedFetch.ts"
  - "frontend/src/contexts/AuthContext2.tsx"
  - "frontend/src/contexts/authContext.ts"
  - "frontend/src/components/auth/**"
  - "frontend/.env*"
---

# Frontend authentication (OAuth2/OIDC)

OAuth2 client configured in `src/api/klabisUserManager.ts`:

- **Flow:** Authorization Code with PKCE (no password grant)
- **Authority:** `/` (proxied to `https://localhost:8443` in dev)
- **Client ID / Secret / Scopes:** Vite env vars `VITE_OAUTH_CLIENT_ID`, `VITE_OAUTH_CLIENT_SECRET`, `VITE_OAUTH_SCOPE`

| Variable | Default (`.env`) | Local-dev (`.env.development.local`) |
|---|---|---|
| `VITE_OAUTH_CLIENT_ID` | `klabis-web` | `klabis-web-local` |
| `VITE_OAUTH_CLIENT_SECRET` | _(empty — public client)_ | `local-dev-secret-please-change-nothing` |
| `VITE_OAUTH_SCOPE` | `openid profile FE` | `openid profile FE` |

`.env.development.local` (gitignored via `*.local`) is copied from `.env.development.local.example` by `runLocalEnvironment.sh` on first run.

- **Local dev:** a non-empty `VITE_OAUTH_CLIENT_SECRET` makes `oidc-client-ts` use `client_secret_post` at the token endpoint and the backend returns a `refresh_token`. That enables refresh-token silent renewal at `http://localhost:3000`, which is cross-origin from `:8443`, where iframe renewal cannot carry the session cookie.
- **Production** builds use the public `klabis-web` client (empty secret); silent renewal works via the iframe because the SPA runs same-origin with the backend on `:8443`.
- **401 errors:** verify the backend is running, check the `/oauth2/authorize` response in the Network tab and the `access_token` scopes.
