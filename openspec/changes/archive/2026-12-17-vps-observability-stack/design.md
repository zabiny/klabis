## Context

The observability stack exists only as the root `docker-compose.yml`. Its services are Prometheus, Tempo, Loki, Alloy and Grafana. Each storage service receives data on its own port:

| Source | Signal | Current target |
|---|---|---|
| Klabis backend | traces | Tempo `:4318` (OTLP HTTP) |
| Klabis backend | logs | Loki `:3100/otlp/v1/logs` |
| Klabis backend | metrics | Prometheus scrapes `https://host.docker.internal:8443/actuator/prometheus` |
| Klabis backend (`FaroProxyController`) | browser telemetry | Alloy `:12347/collect` (Faro receiver) |
| Claude Code (developer's own settings) | metrics, logs | Prometheus `:9090/api/v1/otlp`, Loki `:3100` |

Constraints:

- **Storage services cannot be exposed directly.** Loki and Prometheus serve their read APIs on the same port as ingest, and neither has authentication.
- **The scrape forces extra setup.** The container has to reach the host, which takes a pinned compose subnet (`192.168.48.0/20`) and a ufw rule. In production the scraper would also have to reach the deployed Klabis.
- **Production Klabis runs on a different server than the monitoring VPS**, so telemetry crosses the internet.
- **The VPS already runs apache2** as a reverse proxy with TLS. The stack plugs into it and brings no proxy of its own.
- **Budget: at most 500 MB of disk** on the VPS for 20–30 daily users.
- **Memory measured locally** (`docker stats`): Grafana ~680 MiB, Loki ~90 MiB, Prometheus ~80 MiB, Tempo ~70 MiB, Alloy ~35 MiB.

## Goals / Non-Goals

**Goals:**
- Keep the VPS footprint small by running ingest and storage only, without Grafana.
- Give the stack exactly one public endpoint: HTTPS through the existing reverse proxy, with basic auth.
- Make every telemetry source push, so the VPS never needs to reach Klabis.
- Use the same ingest topology locally and on the VPS, so local development exercises the production path.
- Let a developer browse VPS data in a local Grafana with the existing dashboards.

**Non-Goals:**
- Alerting. Grafana alerts only run while the developer's Grafana runs. Prometheus rules and Alertmanager on the VPS are a possible follow-up.
- Shared or hosted Grafana for other club members.
- Provisioning the VPS itself (Docker install, reverse proxy installation, TLS certificates, DNS, firewall).
- High availability or backups of telemetry data.
- Changing what is traced or logged, or which paths are observed.

## Decisions

### D1: Alloy is the single ingest gateway

Alloy gets an `otelcol.receiver.otlp` HTTP receiver on `:4318` next to the existing Faro receiver on `:12347`. It forwards each signal to the storage's native OTLP endpoint with `otelcol.exporter.otlphttp`:

| Signal | Alloy forwards to |
|---|---|
| traces | `http://tempo:4318` |
| logs | `http://loki:3100/otlp` |
| metrics | `http://prometheus:9090/api/v1/otlp` (Prometheus runs with `--web.enable-otlp-receiver`) |

The same `config.alloy` serves both local and VPS deployments.

Alternatives considered:
- **Reverse proxy routes each OTLP path straight to its storage, Alloy handles Faro only.** One component fewer on the hot path. But authentication, routing and any future processing (sampling, attribute filtering) end up split between proxy config and Alloy, and local dev would differ from the VPS.
- **Converting metrics with `otelcol.exporter.prometheus` → `prometheus.remote_write`.** More components for the same result. Prometheus 3 ingests OTLP natively.

### D2: Klabis pushes metrics over OTLP

`micrometer-registry-otlp` replaces `micrometer-registry-prometheus`. Spring Boot auto-configures the OTLP registry. `application-metrics.yml` sets these properties:
- `management.otlp.metrics.export.url`: `${KLABIS_OTLP_METRICS_ENDPOINT:http://localhost:4318/v1/metrics}`.
- `base-time-unit: seconds`, so Prometheus derives `*_seconds_*` names that match the existing dashboards.
- Export enabled only in the `metrics` profile, matching traces and logs.

Labels and names that scrape used to supply come from the OTLP resource instead:
- `job` is the `service.name` (`klabis-backend`).
- `instance` is `service.instance.id`, set from `KLABIS_INSTANCE_ID` (default `local`). It also becomes a Loki label, so environments sharing the VPS stack stay apart.
- A common tag `application` keeps the Spring Boot community dashboards' filter working.
- OTLP units in braces (`{threads}`, `{classes}`) produce no name suffix, so those dashboards use the unsuffixed names.
- The Prometheus datasource declares `timeInterval: 60s`, so `$__rate_interval` covers several one-minute pushes.

`prometheus` is removed from the actuator exposure list. The Prometheus scrape job for the backend is removed. Without it, the pinned compose subnet and its ufw rule have no purpose and are removed too.

Alternatives considered:
- **Alloy on the VPS scrapes the deployed Klabis.** No backend change, but `/actuator/prometheus` would have to be reachable from the internet with its own auth, and local dev would keep the host-scrape setup.
- **Keep both registries.** Every meter would be recorded twice, and there would be two sources of truth for dashboards.

### D3: One `Authorization` value for all backend ingest calls

A single env var `KLABIS_OTLP_AUTHORIZATION` (for example `Basic <base64>`) feeds:
- `management.opentelemetry.tracing.export.otlp.headers.Authorization`;
- `management.opentelemetry.logging.export.otlp.headers.Authorization`;
- `management.otlp.metrics.export.headers.Authorization`;
- a new optional `FaroProxyProperties.authorization`, which `FaroProxyController` adds to forwarded requests when it is not blank.

Locally the value is empty and Alloy has no auth.

Where the Klabis host's own reverse proxy routes `/faro/collect` instead of Spring (see the Faro proxy design), that proxy adds the same header itself.

### D4: VPS compose under `tools/observability-vps/`

`tools/observability-vps/compose.yaml` defines the four services:
- **Configs:** each service mounts the shared configs from `tools/alloy`, `tools/prometheus`, `tools/tempo` and `tools/loki` via relative paths. There are no copies to drift apart.
- **Retention:** Tempo and Loki run with `-config.expand-env=true`, and retention is an env-var placeholder that defaults to today's local value (24h). The VPS `.env` sets longer values. Prometheus retention is a command-line flag taken from `.env`.
- **Volumes:** each storage service gets a named volume, so data survives container recreation.
- **Ports:** all published on `127.0.0.1`:
  - Alloy `4318` and `12347` for the reverse proxy;
  - Prometheus `9090`, Loki `3100` and Tempo `3200` for the SSH tunnel.
- **Prometheus config:** gets a VPS variant with no scrape jobs at all; every metric arrives over OTLP. The local stack keeps scraping Loki's self-metrics. On the VPS, those ~4,000 series at 15s would be the biggest item on disk (see D8).

Deploying means copying or checking out `tools/` on the VPS and running `docker compose -f tools/observability-vps/compose.yaml up -d`.

### D5: Reverse proxy contract (documented, not shipped)

The existing apache2 on the VPS must:
- serve one hostname over TLS;
- require basic auth (htpasswd);
- route:

| Public path | Upstream |
|---|---|
| `/v1/traces`, `/v1/logs`, `/v1/metrics` | `http://127.0.0.1:4318` (path kept) |
| `/faro/collect` | `http://127.0.0.1:12347/collect` |

- allow request bodies of at least 5 MiB (OTLP batches).

The README contains a complete apache2 `VirtualHost` as the reference: `mod_proxy_http`, `mod_auth_basic` with `AuthUserFile`, and `LimitRequestBody`.

Browsers never call this endpoint. Faro traffic comes from the Klabis backend or the Klabis host's proxy. Basic auth therefore exposes no credential to the SPA.

### D6: Local Grafana against the VPS through an SSH tunnel

`tools/observability-vps/grafana-remote.compose.yaml` runs one Grafana service:
- **Network:** `network_mode: host`, `GF_SERVER_HTTP_PORT=9031`. It does not collide with the local stack's Grafana on `9030`, and it reaches the tunnel on host `127.0.0.1` without the ufw issue that a container→host connection has.
- **Datasources:** both Grafanas provision the same `tools/grafana/ds.yaml`, whose URLs come from env vars `PROMETHEUS_URL`, `TEMPO_URL` and `LOKI_URL`. The local stack sets the compose service names; the remote Grafana sets `127.0.0.1:19090`, `13100` and `13200`. Datasource uids and dashboards stay shared, so nothing can drift apart.
- **Tunnel:** `tools/observability-vps/tunnel.sh <ssh-target>` runs `ssh -N -L 19090:127.0.0.1:9090 -L 13100:127.0.0.1:3100 -L 13200:127.0.0.1:3200`. The offset ports let the tunnel and the local stack run at the same time.
- **State:** a named volume keeps Grafana's own state (users, starred dashboards).

Alternative considered:
- **WireGuard or Tailscale between PC and VPS.** A permanent link without a tunnel process. More setup on both machines for one user. It can replace the tunnel later without changing Grafana, only the datasource URLs.

### D7: Local stack follows the same topology

The root `docker-compose.yml` changes like this:
- Alloy publishes `127.0.0.1:4318`. Tempo stops publishing `4317` and `4318`.
- Prometheus gets `--web.enable-otlp-receiver`.
- The backend scrape job is removed, and with it the subnet pin and `extra_hosts`.
- Grafana stays in the local stack for local development.

Backend defaults in `application-metrics.yml` point all three OTLP endpoints at `http://localhost:4318/v1/...`.

Claude Code settings live outside the repo. The README documents the new values:
- `OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:4318` locally, or the VPS hostname;
- `OTEL_EXPORTER_OTLP_HEADERS=Authorization=Basic ...` for the VPS.

### D8: Disk budget of 500 MB

Measured locally:
- Tempo stores ~70–100 B per span after compaction (7,664 spans → 0.5–0.8 MB of blocks).
- Loki receives ~660 B per log line over OTLP and compresses it several times.
- Prometheus stores ~1.3 B per sample (2.9 MB of chunks for 2.2 M samples).
- The backend's 2,859 series include 2,139 `http_server_requests_seconds_bucket` series from the full percentile histogram.
- Tempo span metrics add ~1,100 series, remote-written every 15s.

Assumed production traffic is 20–30 users × ~100 API requests a day, plus scheduled jobs and browser spans. That is ~50,000 spans and ~20,000 log lines a day (Klabis plus Claude Code).

Without changes, Prometheus alone would take ~15 MB a day, ~450 MB over 30 days. So:
- `management.metrics.distribution.slo.http.server.requests` replaces `percentiles-histogram`, with buckets `25ms, 50ms, 100ms, 250ms, 500ms, 1s, 2500ms, 5s`.
  - The RED dashboard's `histogram_quantile` keeps working, with coarser p50 and p95.
  - Bucket series drop roughly 8×.
- Tempo's `metrics_generator` gets `collection_interval: 60s` (shared config), which cuts span-metric samples 4×.
- The VPS Prometheus scrapes nothing (D4).
- Prometheus also runs with `--storage.tsdb.retention.size=200MB` as a hard cap. Loki and Tempo only support time-based retention.

| Store | Estimate per day | Retention | Estimate on disk |
|---|---|---|---|
| Prometheus (~2,000 Klabis series + ~1,100 span-metric series, 60s) | ~5 MB | 30d (cap 200 MB) | ~150 MB |
| Loki | ~2–3 MB | 14d | ~40 MB |
| Tempo | ~5–6 MB | 7d | ~40 MB |
| WAL and index overhead | | | ~50–100 MB |
| **Total** | | | **~300–350 MB** |

The estimate is rough, ±2×. Lowering the size cap or Loki and Tempo retention through `.env` is enough to stay within budget; nothing needs rebuilding.

## Risks / Trade-offs

- **[Risk] Metric names and labels change with OTLP.**
  - Prometheus derives `job` and `instance` from `service.name` and `service.instance.id` instead of the scrape job, and unit suffixes come from OTLP units.
  - The community Spring Boot dashboards may filter on `application` or `job`.
  - Mitigation: `base-time-unit: seconds`; check every dashboard panel after the switch and fix queries or add common tags as needed.
  - The data history across the switch is not continuous.
- **[Risk] An empty `Authorization` header locally.** `${KLABIS_OTLP_AUTHORIZATION:}` produces an empty header value.
  - Mitigation: verify the exporters and the local Alloy accept it.
  - If they don't, drop the header properties from `application-metrics.yml` and set them only through the deployment's environment.
- **[Risk] Basic auth credentials in deployment env.** They sit next to the other Klabis secrets and only allow writing telemetry, so a leak lets someone write junk data, nothing more.
  - Mitigation: a separate htpasswd user per source (Klabis env, Claude Code), so one can be revoked alone.
- **[Trade-off] Grafana alerts only while the developer's Grafana runs.** Accepted. Alerting is a non-goal (see Goals / Non-Goals).
- **[Trade-off] Query latency over SSH** for large log ranges in Explore. Accepted for one user.
- **[Risk] Disk or memory estimates (D8) are off.**
  - Mitigation: measure disk and RAM after a week of real traffic and adjust retention in `.env`.
  - The Prometheus size cap bounds the largest store regardless.
  - If memory grows, add `mem_limit` per service.
- **[Trade-off] Coarser latency percentiles** from SLO buckets. Accepted. Latency at the club's load is checked against thresholds, not tracked to the millisecond.

## Migration Plan

1. Merge. Locally, recreate the stack (`docker compose up -d --force-recreate`), point local Claude Code at `localhost:4318` and remove the obsolete ufw rule.
2. On the VPS:
   - check out `tools/`;
   - create `.env` (retention);
   - `docker compose -f tools/observability-vps/compose.yaml up -d`;
   - add the reverse proxy routes and htpasswd users.
3. Verify ingest with a test OTLP request through the public hostname. Expect 401 without auth and 2xx with auth.
4. Set the Klabis deployment env:
   - `KLABIS_OTLP_TRACING_ENDPOINT`, `KLABIS_OTLP_LOGGING_ENDPOINT` and `KLABIS_OTLP_METRICS_ENDPOINT` → `https://<host>/v1/...`;
   - `KLABIS_FARO_PROXY_TARGET_URL` → `https://<host>/faro/collect`;
   - `KLABIS_OTLP_AUTHORIZATION`.
5. Start `tunnel.sh` and the remote Grafana. Check the dashboards against VPS data.

Rollback:
- **Klabis:** unset the env vars. Export then targets `localhost`, where nothing listens, and fails silently.
- **VPS stack:** `docker compose down`. The volumes keep the data.

## Open Questions

None. Retention follows D8, and the reverse proxy is apache2.
