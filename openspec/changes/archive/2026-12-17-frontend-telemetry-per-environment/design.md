## Context

`frontend/src/telemetry.ts` starts Grafana Faro only when it has a receiver URL:
- in dev mode, `VITE_FARO_URL` or the default `http://localhost:12347/collect` (local Alloy);
- in the production build, `VITE_FARO_URL` read at build time. It is not set today, so Vite removes Faro from the bundle entirely.

The backend serves the same bundle in every environment, out of the JAR (`backend/src/main/resources/static`). A URL baked in at build time would send every environment to one receiver.

Other constraints:
- Faro posts JSON batches (`POST <url>`, `Content-Type: application/json`) from `fetch`, without a bearer token, and before login as well.
- The CSP the backend sends allows `connect-src 'self'` only. A telemetry URL on another origin would need a CSP change for each environment.
- Backend tracing records only `/api`, `/ical`, `/oauth2`, `/.well-known`, `/userinfo` and `/connect` (`ObservationTracingConfiguration`).

## Goals / Non-Goals

**Goals:**
- One frontend bundle whose telemetry destination is chosen per deployment, without a rebuild.
- Each deployment either lets Spring forward the telemetry or routes it in its own reverse proxy.
- Local development keeps working with the docker-compose Alloy.

**Non-Goals:**
- Changing what Faro collects: instrumentations, sampling, user identification.
- Rate limiting or abuse protection for the telemetry endpoint beyond a body size limit.
- Turning telemetry on or off in the browser at runtime. The browser always sends; the deployment decides where it lands.
- Backend tracing and metrics, which stay as they are.

## Decisions

### D1: How the frontend learns where to send telemetry (variants)

| | A. Runtime config endpoint | B. Same-origin path + proxy (**chosen**) | C. `config.js` replaced at deploy |
|---|---|---|---|
| How | Backend exposes unauthenticated `GET /frontend-config` → `{faroUrl}` from a property. Frontend fetches it before `initTelemetry()`. | Frontend always posts to relative `/faro/collect`. Spring (optional) or the reverse proxy forwards to the environment's Alloy. | `index.html` loads `/config.js`, which sets `window.__KLABIS_CONFIG__`. The deployment overrides the file through an extra static location outside the JAR. |
| Per-environment setting | Spring property | Spring property, or the reverse proxy route | A file mounted into the deployment |
| Browser → receiver | Cross-origin; needs CSP `connect-src` and Alloy CORS per environment | Same origin; no CSP or CORS change | Cross-origin, as in A |
| Startup | Extra request; Faro starts after it returns | No extra request | Extra script load, blocking |
| Ad blockers | Often block `*/collect` on third-party hosts | Same-origin path is rarely blocked | As in A |
| Cost | New endpoint plus a bootstrap step in the frontend | Small proxy controller and a dev-server proxy entry | Deployment plumbing (mounts, static locations); easy to get wrong |

**Why B:**
- It needs no per-environment CSP or CORS.
- It leaves frontend startup unchanged.
- Deployments behind nginx/apache can skip Spring completely.

The price is that the backend carries a small HTTP forwarder.

```mermaid
flowchart LR
    B[Browser - Faro SDK] -->|POST /faro/collect same origin| E{Deployment}
    E -->|target-url set| S[Spring FaroProxyController]
    E -->|target-url empty| N[nginx or apache route]
    S -->|POST target-url| A[Alloy faro.receiver]
    N -->|POST| A
    A --> T[Tempo]
    A --> L[Loki]
```

### D2: Frontend

- `telemetry.ts` always calls `initializeFaro({ url: '/faro/collect', ... })`. `VITE_FARO_URL`, the `localhost:12347` default and the "no URL → no telemetry" branch are removed.
- `vite.config.ts` proxies `/faro` to `https://localhost:8443`, like `/api`. Dev mode therefore uses the Spring proxy as well.
- `.env.development.local.example` drops the `VITE_FARO_URL` comment.

### D3: Backend proxy

- **Property:** a single `klabis.observability.faro-proxy.target-url` (URI), the Alloy `faro.receiver` endpoint. It also switches the proxy: when it is missing or empty, the proxy is off. Outside the `metrics` profile it is not set.
- **`application-metrics.yml`** sets `target-url: ${KLABIS_FARO_PROXY_TARGET_URL:http://localhost:12347/collect}`. The default works for local development with the compose stack. A deployment behind nginx sets `KLABIS_FARO_PROXY_TARGET_URL=` (empty).
- **Controller** `FaroProxyController` in `com.klabis.common.observability`:
  - created only when `target-url` is set and not blank, so when the proxy is off the bean, and with it the mapping, does not exist. Plain `@ConditionalOnProperty` without `havingValue` also matches an empty value, so the condition must test for a non-blank value explicitly, for example with `@ConditionalOnExpression` or a small custom `Condition`;
  - `POST /faro/collect` forwards the body unchanged, along with `Content-Type` and the `x-faro-session-id` header, using a `RestClient` built from Boot's `RestClient.Builder`;
  - it answers with the upstream status code;
  - if Alloy cannot be reached it answers `502` and logs at DEBUG level, so a missing Alloy does not flood the log;
  - it is a plain technical endpoint: not HAL, not in the OpenAPI spec, no HATEOAS links.
- **Body limit:** 1 MiB. Faro batches are a few kB. Larger bodies are refused with `413` before any forwarding.
- **Security:** a dedicated `SecurityFilterChain` with `securityMatcher("/faro/**")`, `permitAll`, CSRF disabled and stateless sessions, like the `/docs/**` chain. The chain stays registered even when the proxy is off, so an unrouted POST gets `404` instead of an authentication challenge.
- **Tracing:** `/faro` is deliberately absent from the traced paths. Telemetry ingestion creates no server spans, and its outbound client call has no parent, so it is dropped as well.

### D4: Local tooling

- The docker-compose Alloy keeps listening on `127.0.0.1:12347`. Only the backend talks to it now, so its `cors_allowed_origins` setting can be removed.
- Faro logs reach Loki through the Loki push API, which carries no labels, so Loki shows them as `unknown_service`. `faro.receiver` sets `extra_log_labels = { service_name = "klabis-web" }`, so they appear under the same service name as the frontend traces.
- `backend/CLAUDE.md` (Application Profiles → metrics) documents the `target-url` property and the nginx alternative.

## API

Technical endpoint, outside the HAL API and the OpenAPI spec.

| Method | Path | Request | Response |
|---|---|---|---|
| `POST` | `/faro/collect` | Faro JSON batch (`application/json`), at most 1 MiB, no authentication | Status from Alloy (normally `202`), `413` when the body is too large, `502` when Alloy cannot be reached. The endpoint exists only when `klabis.observability.faro-proxy.target-url` is set and not empty. |

## Glossary

| Term | Meaning |
|---|---|
| Faro | Grafana's browser telemetry SDK: errors, web vitals, frontend traces. |
| Faro receiver | Grafana Alloy component (`faro.receiver`) that accepts Faro batches and writes them to Tempo and Loki. |
| Faro proxy | The optional backend endpoint that forwards `/faro/collect` to the configured Faro receiver. |

## Risks / Trade-offs

- **[Neither the Spring proxy nor a reverse-proxy route is configured]** → Browser POSTs to `/faro/collect` get `404`. The application keeps working, but each batch is a failed request. Mitigation: an environment without telemetry routes `/faro/collect` to a static `204` in its reverse proxy. Verified during implementation: Faro then logs a console error (`Permanent delivery failure`) for every batch, so the `204` route is required for environments without telemetry, not just advisable.
- **[An open endpoint forwards anonymous traffic to Alloy]** → Anyone can post junk telemetry. With the club's load and a fixed upstream this is accepted. The body limit prevents large payloads, and the fixed `target-url` prevents SSRF.
- **[Faro SDK in the production bundle]** → The bundle grows by roughly the Faro SDK size. Accepted as the cost of telemetry in every environment.
- **[Proxied traffic on the backend]** → One extra outbound request per Faro batch. This is negligible for 10–20 concurrent users.

## Migration Plan

1. Ship the backend with the proxy and frontend changes together. The `metrics` profile enables the proxy by default.
2. In each deployment, either set `KLABIS_FARO_PROXY_TARGET_URL` to its Alloy, or set `KLABIS_FARO_PROXY_TARGET_URL=` (empty) and add the reverse proxy route.
3. Rollback: revert the commit. The old bundle has no Faro, so nothing is left behind.

## Open Questions

- ~~Does Faro's fetch transport print browser console errors on repeated `404`/`502`?~~ Resolved: yes, one `Permanent delivery failure` console error per batch. An environment without telemetry routes `/faro/collect` to a static `204`.
