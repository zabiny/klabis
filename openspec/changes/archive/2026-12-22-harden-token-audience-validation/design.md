# Design

## Context

- API chain (`WebSecurityCommonConfiguration`, `/api/**`) validates JWTs with the `JwtDecoder` bean from `JwtKeysConfiguration`: issuer + timestamps only. The authorization-server chain validates UserInfo bearer tokens with its default decoder.
- Spring Authorization Server (SAS) sets `aud=<client_id>` on access tokens and rejects (`invalid_scope`) requested scopes not registered on the client, so authorized scopes ⊆ registered scopes. On `refresh_token` the original authorized scopes are reused.
- User access tokens carry no authorities; permissions come from the user's snapshot per request. Scopes in a user token are not used for authorization — they only decide the audience (new). Machine tokens (`client_credentials`) carry an `authorities` claim built from `SCOPE_TO_AUTHORITIES` (only `MEMBERS`, `EVENTS`, `CALENDAR`, partial).
- `klabis-web`, `klabis-web-local` and `apispec` share `resolveScopes()` (`openid profile email MEMBERS EVENTS SYNC`, overridable by `KLABIS_OAUTH2_CLIENT_SCOPES`).

See proposal.md - Why.

## Goals / Non-Goals

**Goals:**
- Every permission has a scope; known scopes derived from permissions.
- `FE` scope for frontends, expanded only inside the authorization server.
- `aud=klabis-api` derived from granted known scopes; API requires it.
- Machine tokens get all global permissions of granted scopes.

**Non-Goals:**
- Using scopes to restrict user tokens (permissions stay snapshot-based).
- Validating `aud` on UserInfo; `/ical/**` token auth.
- Compatibility with tokens issued before deployment (in-memory storage, restart already forces re-login).
- Removing `apispec`.

## Decisions

### D1: Scope is the permission prefix

`Authority` gets `scope()` = part of the value before `:`; `Authority.knownScopes()` = set of all `scope()` values. Existing `*_SCOPE` constants stay as names for annotations (`@OAuthScope`) and are kept consistent by a test (every constant ∈ `knownScopes()` and vice versa); `TAGS_SCOPE` and `NOTIFICATIONS_SCOPE` are added.

Alternative: explicit scope list maintained by hand — rejected, a new permission area could miss its scope.

### D2: `FE` expanded in the access-token claim

`jwtCustomizer` (access-token branch) computes effective scopes = authorized scopes with `FE` replaced by `knownScopes()`, and writes them to the `scope` claim. SAS's stored authorization, refresh handling and the token response `scope` field keep `FE` (token response is only read by the frontend). The resource server sees only effective scopes.

Alternative: expand at authorization (custom authentication validator / stored authorized scopes) — rejected, deeper intervention into SAS internals for no observable benefit.

`FE` is a constant in `authorizationserver` (not in `Authority`), so the rest of the application cannot depend on it.

### D3: Audience `klabis-api` from effective scopes

If effective scopes (D2) intersect `knownScopes()`, `klabis-api` is added to `aud`; the default `<client_id>` stays (`aud` is an array per RFC 7519 §4.1.3, e.g. `["klabis-web","klabis-api"]`). Applies to all grant types.

### D4: Validator only on the API `JwtDecoder`

`JwtKeysConfiguration.jwtDecoder` composes the issuer validator with an audience validator requiring `klabis-api`; failure yields the standard 401 `invalid_token`. The authorization-server chain is untouched, so UserInfo works for `grafana`.

### D5: Client registrations

- `klabis-web`, `klabis-web-local`: `openid profile email FE`.
- `apispec`: `openid profile email` + `knownScopes()`; grants `authorization_code` + `refresh_token` only (`client_credentials` removed). Swagger UI keeps working through the user login, so every `apispec` token acts with the user's own permissions.
- `grafana`: unchanged (`openid profile email`).
- `test` (new, only with the `local-dev` or `test` profile; non-localhost warning like `klabis-web-local`): confidential, `client_secret_basic`, secret `heslo`, grant `client_credentials` only, scopes = `knownScopes()` + `FE` — it may request any of them. OIDC scopes are not registered (no user in a `client_credentials` token).
- `KLABIS_OAUTH2_CLIENT_SCOPES` / `klabis.oauth2.client.scopes` removed; frontends request `openid profile FE`.

### D6: Machine authorities by scope

`SCOPE_TO_AUTHORITIES` is replaced by: for each effective scope, all `Authority` values with that `scope()` that are grantable over everything (`GrantForm.ALL`, i.e. `Authority.grantableOverAll()`). Permissions holdable only over specific targets (`GrantForm.SPECIFIC` only, e.g. `MEMBERS:EDIT_PROFILE`, `EVENTS:EDIT`) are excluded: they are defined relative to a user or target, which a machine token has none of.

```mermaid
flowchart LR
  FEc[klabis-web / -local<br/>openid profile FE] -->|FE expanded<br/>aud: client, klabis-api| API[/api/** requires klabis-api/]
  AS[apispec<br/>known scopes] -->|aud: apispec, klabis-api| API
  G[grafana<br/>openid profile email] -->|aud: grafana| API
  G --> UI[UserInfo: any registered client]
  API -->|401 for grafana| G
```

## Risks / Trade-offs

- `apispec` with all known scopes + D6 would yield an all-permission machine token (incl. `SYSTEM:ADMINISTRATOR`) from a hardcoded secret present in every environment → `client_credentials` removed from `apispec` (D5).
- Only the local-only `test` client has `client_credentials` → machine access is not available in deployed environments; D6 is exercised locally and by tests using `test`.
- `test` has a hardcoded weak secret and can obtain every permission → registered only with the `local-dev` or `test` profile, neither of which may be active in a deployed environment.
- D6 widens existing machine mappings to every global permission of the area (e.g. `EVENTS` now also gives `EVENTS:REGISTER_MEMBER`) → intended by the "scope = area" model.
- Stale local `frontend/.env.development.local` requesting `MEMBERS EVENTS SYNC` fails with `invalid_scope` → documented in tasks; `runLocalEnvironment.sh` only copies the example when the file is missing.
- A deployment relying on `KLABIS_OAUTH2_CLIENT_SCOPES` loses its override → env var currently unused in repo config; mention in release notes.

## Glossary

- **Klabis scope**: scope of one permission area (`MEMBERS`, `EVENTS`, …), derived from permission prefixes.
- **Frontend scope** (`FE`): scope registered for Klabis frontends, expanded to all Klabis scopes when issuing an access token.
- **Effective scopes**: granted scopes after `FE` expansion; what the access token carries.
- **Klabis API audience** (`klabis-api`): `aud` value marking a token as issued for the Klabis API.
