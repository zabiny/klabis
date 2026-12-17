## Why

The observability stack (Prometheus, Tempo, Loki, Alloy, Grafana) exists only as a local docker compose, so deployed Klabis environments have nowhere to send telemetry. It should run on a small VPS. Measured locally, the stack uses ~950 MiB RAM, and ~680 MiB of that is Grafana. Running only ingest and storage on the VPS (~280 MiB) and Grafana on the developer's PC makes a small VPS enough.

## What Changes

- **New VPS compose** runs only Alloy, Prometheus, Loki and Tempo, with persistent volumes and longer retention.
  - Every port binds to `127.0.0.1`.
  - The VPS's existing reverse proxy is the single public entry point: HTTPS 443 with basic auth, routed to Alloy.
- **Alloy becomes the single ingest gateway**, both locally and on the VPS.
  - It receives OTLP over HTTP (traces, logs, metrics) and Faro.
  - It forwards each signal to Tempo, Loki or Prometheus.
  - Tempo's OTLP host ports are no longer published. Claude Code locally points to Alloy.
- **Klabis pushes metrics over OTLP.** `micrometer-registry-otlp` replaces `micrometer-registry-prometheus`.
  - Prometheus no longer scrapes the backend. It receives metrics through its OTLP receiver.
  - The scrape job, the pinned compose subnet and the ufw rule it depends on are removed.
- **Ingest authentication in the backend.** One env var holds the ingest `Authorization` header. It is sent with OTLP traces, logs and metrics, and with requests forwarded by `FaroProxyController`.
- **VPS stays within 500 MB of disk** for 20–30 daily users:
  - retention is Prometheus 30d (plus a 200 MB size cap), Loki 14d, Tempo 7d;
  - `http.server.requests` keeps a few SLO buckets instead of the full percentile histogram;
  - Tempo span metrics are collected every 60s;
  - the VPS Prometheus scrapes nothing.
- **Local Grafana against the VPS:** a separate compose file runs a Grafana instance on the host network. Its datasources point at an SSH tunnel to the VPS's `127.0.0.1` query ports.
- **Documentation:**
  - deployment of the VPS stack;
  - the reverse proxy routes it requires (apache2 example);
  - Klabis env vars per environment;
  - Claude Code telemetry settings;
  - the SSH tunnel.

```mermaid
flowchart LR
  K[Klabis backend] -->|OTLP + Faro, 443, basic auth| RP[VPS reverse proxy]
  CC[Claude Code] -->|OTLP, 443, basic auth| RP
  RP --> A[Alloy]
  A --> T[Tempo]
  A --> L[Loki]
  A --> P[Prometheus]
  G[Grafana on developer PC] -->|SSH tunnel| P
  G -->|SSH tunnel| L
  G -->|SSH tunnel| T
```

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/non-functional-requirements/spec.md`: unaffected. It has no requirements on metrics, tracing, log export or monitoring infrastructure.
- `openspec/specs/application-navigation/spec.md` and `openspec/specs/users-authentication/spec.md`: unaffected. Browser telemetry still posts to same-origin `/faro/collect` and nothing visible to users changes.
- No other spec under `openspec/specs/` mentions observability, actuator or telemetry. The search covered `prometheus|metric|observab|telemetr|otlp|actuator`.

**Why no spec update is needed:**
The change touches deployment topology and where telemetry is exported. API endpoints, responses, authorization and UI stay the same. The one externally visible difference is that `/actuator/prometheus` disappears. Only the local Prometheus scrape used it, and no spec covers it.

## Impact

- **Backend:**
  - `build.gradle.kts` (registry dependency);
  - `application.yml` (actuator exposure);
  - `application-metrics.yml` (metrics endpoint, `Authorization` headers, SLO buckets);
  - `FaroProxyProperties` / `FaroProxyController` (optional `Authorization` header, plus its test).
- **Tooling:**
  - `docker-compose.yml`;
  - `tools/alloy/config.alloy`, `tools/prometheus/prometheus.yml`, `tools/tempo/tempo.yaml`, `tools/loki/loki.yaml` (env-expanded retention, span metrics interval);
  - new `tools/observability-vps/` with the VPS compose, remote Grafana compose, datasources, tunnel script and README.
- **Dashboards:** metric names and labels change from scrape to OTLP (`job`, `instance`, units). The RED and Spring Boot dashboards need checking and may need fixing.
- **Developer workflow:**
  - local Claude Code telemetry endpoints change to Alloy;
  - the `klabis: Prometheus scrape backend` ufw rule becomes obsolete;
  - `backend/CLAUDE.md` keeps only a one-line description of the metrics profile. Deployment details live in the VPS README.
