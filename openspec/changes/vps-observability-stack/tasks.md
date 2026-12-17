## 1. Alloy as ingest gateway

- [ ] 1.1 Add an `otelcol.receiver.otlp` HTTP receiver on `0.0.0.0:4318` to `tools/alloy/config.alloy`. Forward traces to Tempo, logs to Loki (`/otlp`) and metrics to Prometheus (`/api/v1/otlp`) via `otelcol.exporter.otlphttp`.
- [ ] 1.2 Root `docker-compose.yml`:
  - Alloy publishes `127.0.0.1:4318`; Tempo stops publishing `4317`/`4318`;
  - Prometheus gets `--web.enable-otlp-receiver`;
  - Tempo and Loki run with `-config.expand-env=true`.
- [ ] 1.3 Replace retention in `tools/tempo/tempo.yaml` and `tools/loki/loki.yaml` with env placeholders defaulting to `24h`. Set Tempo `metrics_generator` `collection_interval: 60s` (design D8).
- [ ] 1.4 Recreate the local stack and verify ingest: an OTLP request for each signal reaches Tempo, Loki and Prometheus through Alloy `:4318`.

## 2. Backend: OTLP metrics and ingest auth

- [ ] 2.1 Replace `micrometer-registry-prometheus` with `micrometer-registry-otlp` in `backend/build.gradle.kts`. Remove `prometheus` from the actuator exposure in `application.yml`.
- [ ] 2.2 In `application-metrics.yml`:
  - enable OTLP metrics export, with URL `${KLABIS_OTLP_METRICS_ENDPOINT:http://localhost:4318/v1/metrics}` and `base-time-unit: seconds`;
  - point the trace and log endpoint defaults at Alloy `http://localhost:4318/v1/...`;
  - keep metrics export disabled outside the `metrics` profile;
  - replace `percentiles-histogram` for `http.server.requests` with SLO buckets `25ms, 50ms, 100ms, 250ms, 500ms, 1s, 2.5s, 5s` (design D8).
- [ ] 2.3 Add an `Authorization: ${KLABIS_OTLP_AUTHORIZATION:}` header to the OTLP trace, log and metric exporters in `application-metrics.yml`. Verify an empty value does not break local export; otherwise apply the fallback from design D3/Risks.
- [ ] 2.4 Add an optional `authorization` to `FaroProxyProperties`, bound from `KLABIS_OTLP_AUTHORIZATION`. `FaroProxyController` adds it as an `Authorization` header to forwarded requests when it is not blank.
- [ ] 2.5 Extend `FaroProxyControllerTest`:
  - the header is forwarded when configured;
  - it is absent when the value is blank.
- [ ] 2.6 Code review of the backend changes.
- [ ] 2.7 Run the backend tests touching metrics, tracing, Faro proxy and actuator security. Confirm they pass without assertion changes.

## 3. Remove backend scrape

- [ ] 3.1 Remove the `klabis-backend` scrape job from `tools/prometheus/prometheus.yml`.
- [ ] 3.2 Remove the pinned subnet and Prometheus `extra_hosts` from the root `docker-compose.yml`, along with their comments.
- [x] 3.3 Reduce the `metrics` profile bullet in `backend/CLAUDE.md` to one line without deployment details; those go to the VPS README (7.1).

## 4. Dashboards

- [ ] 4.1 Run the backend locally with the `metrics` profile, generate traffic and list the metric names and labels that arrive over OTLP.
- [ ] 4.2 Fix the queries in `klabis-red.json`, `spring-boot-dashboard.json` and `spring-boot-observability.json` that no longer match (`job`/`application`/`instance` labels, unit suffixes). Check every panel shows data.

## 5. VPS stack

- [ ] 5.1 Create `tools/observability-vps/compose.yaml`:
  - Alloy, Prometheus, Loki and Tempo only;
  - shared configs mounted via relative paths;
  - named volumes for Prometheus, Loki and Tempo data;
  - all ports on `127.0.0.1`;
  - retention from `.env`, plus Prometheus `--storage.tsdb.retention.size` (design D8).
- [ ] 5.2 Create `tools/observability-vps/prometheus.yml` with no scrape jobs, plus `tools/observability-vps/.env.example` with Prometheus `30d` / `200MB`, Loki `14d` and Tempo `7d`.
- [ ] 5.3 Verify on the developer machine (with the local stack down): the VPS compose starts, accepts OTLP on `127.0.0.1:4318` and keeps data across `docker compose up -d --force-recreate`.

## 6. Local Grafana against the VPS

- [ ] 6.1 Create `tools/observability-vps/grafana-remote.compose.yaml`:
  - Grafana with `network_mode: host`, port `9031`;
  - named volume;
  - shared dashboards provisioning.
- [ ] 6.2 Create `tools/observability-vps/ds-vps.yaml`:
  - same datasource uids as `tools/grafana/ds.yaml`;
  - URLs `127.0.0.1:19090`, `13100`, `13200`.
- [ ] 6.3 Create `tools/observability-vps/tunnel.sh <ssh-target>`, forwarding `19090→9090`, `13100→3100` and `13200→3200`.
- [ ] 6.4 Verify against the VPS compose from 5.3, reached through a local SSH tunnel to `localhost`: the dashboards and Explore (traces, logs, metrics) show data.

## 7. Documentation

- [ ] 7.1 Write `tools/observability-vps/README.md` covering:
  - deployment steps;
  - `.env`;
  - the reverse proxy contract with a complete apache2 `VirtualHost` example (TLS, basic auth, routes, body size);
  - htpasswd users per source;
  - Klabis deployment env vars, including the Faro options: Spring proxy, or routing `/faro/collect` in the Klabis host's proxy, or a static `204` where there is no telemetry;
  - the disk budget from design D8, and how to check disk and RAM after the first week;
  - Claude Code `OTEL_EXPORTER_OTLP_ENDPOINT` / `OTEL_EXPORTER_OTLP_HEADERS`;
  - tunnel and remote Grafana usage;
  - rollback.
- [ ] 7.2 Point the local Claude Code telemetry settings at Alloy `http://localhost:4318`; this is the developer's own settings, not the repo. Check that the Claude Code dashboard still shows data.

## 8. Final verification

- [ ] 8.1 Full backend test suite (`SKIP_OPTIMIZATIONS=true --rerun-tasks`) passes.
- [ ] 8.2 Local end-to-end check with `runLocalEnvironment.sh`:
  - backend traces, logs and metrics plus Faro telemetry appear in Grafana `9030`;
  - no scrape traffic to `:8443/actuator/prometheus`.
