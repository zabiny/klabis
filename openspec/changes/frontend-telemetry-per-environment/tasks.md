## 1. Telemetry through the Spring proxy (local, end to end)

- [x] 1.1 Write failing tests for `POST /faro/collect` with `target-url` set. Stub the upstream (e.g. MockRestServiceServer or a local HTTP stub) and check that:
  - the body, `Content-Type` and `x-faro-session-id` reach the configured `target-url` unchanged;
  - the upstream status is returned;
  - a body over 1 MiB gets `413` and is not forwarded;
  - an unreachable upstream gives `502`;
  - the request needs no authentication and no CSRF token.
- [x] 1.2 Implement the `klabis.observability.faro-proxy.target-url` property, `FaroProxyController` (created only when `target-url` is set and not blank) and the `/faro/**` security chain (`permitAll`, no CSRF, stateless) until 1.1 passes.
- [x] 1.3 Write a failing test that, with `target-url` missing, and again with it empty, there is no `FaroProxyController` bean and `POST /faro/collect` gets `404`, not an authentication challenge. Make it pass.
- [x] 1.4 Add `target-url` (`KLABIS_FARO_PROXY_TARGET_URL`, default `http://localhost:12347/collect`) to `application-metrics.yml`.
- [x] 1.5 Frontend: `telemetry.ts` always sends to `/faro/collect`. Remove `VITE_FARO_URL`, its default and the `.env.development.local.example` comment. Add the `/faro` dev proxy to `vite.config.ts`.
- [x] 1.6 Remove the no-longer-needed `cors_allowed_origins` from `tools/alloy/config.alloy`.
- [x] 1.7 Label Faro logs in Loki with `service_name=klabis-web` (`extra_log_labels` in `tools/alloy/config.alloy`), and check in Loki that they no longer appear as `unknown_service`.

## 2. Verification

- [x] 2.1 Run the backend tests for the new controller and the security configuration, then the full backend suite.
- [x] 2.2 Frontend: run `npm run lint` and `npm run build`; confirm the production bundle contains Faro, then run `publish-frontend-resources` and commit the bundle.
- [x] 2.3 Manual check with the `metrics` profile and the compose stack, Alloy included:
  - a browser session on `http://localhost:3000` (dev proxy) and on `https://localhost:8443` (production bundle) produces Faro traces in Tempo and Faro logs in Loki;
  - `/faro/collect` creates no backend server span.
- [x] 2.4 Manual check with `KLABIS_FARO_PROXY_TARGET_URL=` (empty): the app works, `/faro/collect` answers `404`. Record whether Faro logs console errors, which answers the design's open question.

## 3. Documentation

- [x] 3.1 Document the `target-url` property and the nginx/apache alternative (route `/faro/collect` to Alloy, or to a static `204` when there is no telemetry) in `backend/CLAUDE.md` under the `metrics` profile.
