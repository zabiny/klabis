## Why

The frontend sends browser telemetry (Grafana Faro) to an absolute URL that is fixed when the bundle is built (`VITE_FARO_URL`). A deployed bundle therefore either sends nothing, which is the case today because the production build has no URL, or sends every environment to the same receiver. The same bundle has to work in every deployment, and each environment has to choose its own receiver without a rebuild.

## What Changes

- The frontend always sends Faro telemetry to the same-origin relative path `/faro/collect`. `VITE_FARO_URL` and the hard-coded `localhost:12347` default are removed.
- The backend gets an optional proxy endpoint, `POST /faro/collect`, that forwards the request body to a configured Faro receiver (Grafana Alloy).
  - It is configured by one property in the `metrics` profile, the address to forward to. When the address is missing or empty, the proxy is off.
  - When the proxy is off, its controller bean is not created at all. The deployment then routes `/faro/collect` in its reverse proxy (nginx/apache) instead.
- The `/faro/**` path is reachable without authentication or CSRF token, because the browser sends telemetry before login as well.
- The Vite dev server proxies `/faro` to the backend, like `/api`, so local development uses the same path.
- Local tooling (`application-metrics.yml`, docker-compose Alloy, `backend/CLAUDE.md`) documents the new properties.

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/non-functional-requirements/spec.md`: unaffected. It defines security, profiles and accessibility requirements, and none of them covers observability or telemetry transport.
- `openspec/specs/application-navigation/spec.md`, `openspec/specs/users-authentication/spec.md`: unaffected. The telemetry endpoint is not part of the HAL API, is not navigable, and does not change login or OAuth2 flows.
- No other capability spec mentions monitoring, tracing or telemetry. Grep over `openspec/specs/` for these terms found no match.

**Why no spec update is needed:**
Browser telemetry is operational tooling: it observes the application and is not a capability users interact with. Users see no difference. The change only moves where telemetry is sent and makes that destination a deployment setting. The earlier observability work (Tempo/Loki export, trace scoping) was handled the same way, without spec changes.

## Impact

- **Frontend:** `src/telemetry.ts` (fixed relative URL) and `vite.config.ts` (dev proxy). The production bundle starts including the Faro SDK.
- **Backend:**
  - a new conditional controller plus configuration properties in `com.klabis.common.observability`;
  - a security chain entry for `/faro/**`;
  - `application-metrics.yml`.
- **Deployment:** each environment either enables the Spring proxy with its Alloy URL, or configures a `/faro/collect` route in its reverse proxy. An environment with neither gets failed telemetry POSTs; see design.md.
- **Docs:** `backend/CLAUDE.md` (profile properties).
