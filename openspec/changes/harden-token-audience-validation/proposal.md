# Proposal

## Why

The API accepts any access token signed by the Klabis authorization server, regardless of which OAuth2 client it was issued to. Only issuer, signature and expiry are checked. A token obtained through the monitoring Grafana client (`grafana`) is therefore accepted by `/api/**` with the full rights of the logged-in user, although Grafana only needs sign-in (`openid profile email`).

Scopes are also incomplete: some permissions (`TAGS:*`, `NOTIFICATIONS:*`) belong to no scope, the frontends list API scopes by hand, and machine tokens (`client_credentials`) map only three scopes to permissions.

## What Changes

- **Known Klabis scopes** are derived from permissions: every permission belongs to the scope named by its prefix (`MEMBERS:READ` → `MEMBERS`). This adds the scopes `TAGS` and `NOTIFICATIONS`; the set is `CALENDAR, MEMBERS, EVENTS, GROUPS, TAGS, FINANCE, NOTIFICATIONS, SYNC, SYSTEM`.
- New scope **`FE`** for the Klabis frontends. When issuing an access token, `FE` is expanded to all known Klabis scopes; the rest of the application never sees `FE`.
- Client registrations: `klabis-web` and `klabis-web-local` get `openid profile email FE`; `apispec` gets `openid profile email` plus all known Klabis scopes and loses the `client_credentials` grant (it is created in every environment with a hardcoded secret; with all scopes it would yield an all-permission machine token). The `KLABIS_OAUTH2_CLIENT_SCOPES` override is removed.
- Frontend requests `openid profile FE` (`VITE_OAUTH_SCOPE`).
- An access token carries the audience `klabis-api` (next to the default client id) when its granted scopes, after `FE` expansion, include a known Klabis scope.
- The API rejects (401) access tokens without the audience `klabis-api`. The OIDC UserInfo endpoint keeps accepting tokens of every registered client.
- Machine tokens (`client_credentials`): every granted known scope expands to all global permissions of that scope — those grantable over everything; permissions held only over specific targets (e.g. `MEMBERS:EDIT_PROFILE`) are left out, as there is no user (today only `MEMBERS`, `EVENTS`, `CALENDAR` with a subset of permissions). A new local-only machine client `test` (secret `heslo`, `client_credentials`, may request any Klabis scope or `FE`) is registered only with the `local-dev` or `test` profile, for trying machine access locally and for integration tests.

## Capabilities

### New Capabilities

### Modified Capabilities
- `users-authentication`: new requirements — access token audience for API access, frontend scope, scope-to-permission mapping for machine clients

## Impact

- Backend: `common.users.Authority` (scope per permission), `authorizationserver` (token customizer: `FE` expansion, `aud`, machine authorities; client bootstrap incl. local-only `test` client), `common.security` (`JwtDecoder` validator), `common.OpenApiConfig` (Swagger scope list), `application.yml` / `.env.example` (remove scopes override).
- Frontend: `VITE_OAUTH_SCOPE` in `.env`, `.env.development.local.example`, default in `klabisUserManager.ts`; docs (`frontend/CLAUDE.md`, developer manual). Existing local `frontend/.env.development.local` files must be updated by hand.
- No API or database schema change; storage is in-memory, so clients are re-registered on restart.
