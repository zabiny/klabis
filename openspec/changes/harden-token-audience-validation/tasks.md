# Tasks

## 1. Scope per permission

- [ ] 1.1 Write failing test: every `Authority` has a `scope()` equal to its prefix; `knownScopes()` equals the set of `*_SCOPE` constants (incl. new `TAGS_SCOPE`, `NOTIFICATIONS_SCOPE`). Implement in `Authority`; verify the test passes.

## 2. Machine client permissions by scope

- [ ] 2.1 Register the local-only `test` client (D5) in `OidcRegisteredClientsBootstrap`; test: present with `local-dev` and with `test` profile, absent without both, `client_credentials` with `test`/`heslo` and any known scope succeeds. Mention the client in the `local-dev` and `test` profile descriptions in `backend/CLAUDE.md`.
- [ ] 2.2 Write failing test: `client_credentials` token of `test` for a granted scope carries all global (`GrantForm.ALL`) permissions of that scope, no specific-only permissions and none of other scopes. Replace `SCOPE_TO_AUTHORITIES` with the `scope()`-based expansion; verify the test passes.

## 3. Frontend scope and audience

- [ ] 3.1 Write failing test: authorization-code token for a client requesting `openid profile FE` has the `scope` claim with all known scopes and no `FE`, and `aud` containing client id and `klabis-api`; refresh-token renewal keeps both; a `grafana` token (`openid profile email`) has neither known scopes nor `klabis-api`; requesting an unregistered scope (incl. `FE` by `grafana`) fails with `invalid_scope`. Implement `FE` expansion and `aud` in `jwtCustomizer`; verify the test passes.
- [ ] 3.2 Change client bootstrap: frontends `openid profile email FE`, `apispec` `openid profile email` + known scopes without `client_credentials` grant (test: `apispec` client_credentials request fails with `unauthorized_client`); rework tests obtaining tokens via `client_credentials` from `klabis-web`/`apispec` (e.g. `OidcUserInfoEndpointTest`) to use `test`; remove `klabis.oauth2.client.scopes` (`OAuth2ClientProperties`, `application.yml`, `.env.example`). Verify by bootstrap test.
- [ ] 3.3 Frontend requests `openid profile FE`: `.env`, `.env.development.local.example`, default in `klabisUserManager.ts`, `frontend/CLAUDE.md`, developer manual. Verify frontend lint + build pass and login works on `http://localhost:3000` (update own `.env.development.local`).
- [ ] 3.4 Update `OpenApiConfig` `@OAuthScope` list to `FE` + known scopes; verify Swagger UI login with `apispec` works.

## 4. API rejects tokens without the audience

- [ ] 4.1 Write failing test: `/api/**` returns 401 for a valid signed token without `klabis-api` in `aud` and accepts one with it. Add the audience validator to `JwtKeysConfiguration.jwtDecoder`; verify the test passes.
- [ ] 4.2 Verify UserInfo still accepts an access token issued to `grafana` (test on the authorization-server chain).
- [ ] 4.3 Update existing tests/fixtures that mint JWTs for `/api/**` so they carry `klabis-api`; verify the backend test suite passes.

## 5. End-to-end check

- [ ] 5.1 Run the Playwright E2E suite against `./runLocalEnvironment.sh` (login, silent renew) and verify it passes.
