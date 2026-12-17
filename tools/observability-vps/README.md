# Klabis observability on a VPS

The VPS stores telemetry, and Grafana runs on the developer's PC. Background is in the OpenSpec change `vps-observability-stack`.

```mermaid
flowchart LR
  K[Klabis backend] -->|OTLP + Faro, HTTPS, basic auth| AP[apache2 on VPS]
  CC[Claude Code] -->|OTLP, HTTPS, basic auth| AP
  AP --> A[Alloy 127.0.0.1:4318 / :12347]
  A --> T[Tempo]
  A --> L[Loki]
  A --> P[Prometheus]
  G[Grafana on PC :9031] -->|tunnel.sh| P
  G -->|tunnel.sh| L
  G -->|tunnel.sh| T
```

| Service | VPS port (127.0.0.1 only) | Used by |
|---|---|---|
| Alloy OTLP HTTP | 4318 | apache2 `/v1/*` |
| Alloy Faro receiver | 12347 | apache2 `/faro/collect` |
| Prometheus | 9090 | SSH tunnel → PC 19090 |
| Loki | 3100 | SSH tunnel → PC 13100 |
| Tempo | 3200 | SSH tunnel → PC 13200 |

## Deploy on the VPS

The compose file mounts shared configs from `../alloy`, `../tempo` and `../loki`, so copy them along with this directory and keep the layout:

```bash
rsync -a tools/alloy tools/tempo tools/loki tools/observability-vps user@vps:klabis-observability/tools/
ssh user@vps
cd klabis-observability/tools/observability-vps
cp .env.example .env        # adjust retention if needed
docker compose up -d
```

Memory use is about 300 MB of RAM in total. Data lives in the named volumes `prometheus-data`, `tempo-data` and `loki-data`.

## apache2: public ingest

Enable the modules:

```bash
a2enmod ssl proxy proxy_http auth_basic authn_file
```

Create one htpasswd user per source, so you can revoke a single one:

```bash
htpasswd -c /etc/apache2/klabis-otel.htpasswd klabis-prod
htpasswd    /etc/apache2/klabis-otel.htpasswd claude-code
```

```apache
<VirtualHost *:443>
    ServerName otel.example.org

    SSLEngine on
    SSLCertificateFile    /etc/letsencrypt/live/otel.example.org/fullchain.pem
    SSLCertificateKeyFile /etc/letsencrypt/live/otel.example.org/privkey.pem

    # OTLP batches can reach a few MB.
    LimitRequestBody 5242880

    <Location />
        AuthType Basic
        AuthName "Klabis telemetry ingest"
        AuthBasicProvider file
        AuthUserFile /etc/apache2/klabis-otel.htpasswd
        Require valid-user
    </Location>

    ProxyPass        /v1/          http://127.0.0.1:4318/v1/
    ProxyPassReverse /v1/          http://127.0.0.1:4318/v1/
    ProxyPass        /faro/collect http://127.0.0.1:12347/collect
    ProxyPassReverse /faro/collect http://127.0.0.1:12347/collect
</VirtualHost>
```

Check: a request without credentials gets `401`, and with credentials `200`:

```bash
curl -s -o /dev/null -w '%{http_code}\n' -X POST https://otel.example.org/v1/logs -H 'Content-Type: application/json' -d '{}'
curl -s -o /dev/null -w '%{http_code}\n' -u klabis-prod:<password> -X POST https://otel.example.org/v1/logs -H 'Content-Type: application/json' -d '{}'
```

Browsers never call this host. Faro telemetry reaches it through the Klabis backend or the proxy on the Klabis host, so the credentials never reach the SPA.

## Klabis deployment

Activate the `metrics` profile and set these env vars:

| Env var | Value |
|---|---|
| `KLABIS_OTLP_TRACING_ENDPOINT` | `https://otel.example.org/v1/traces` |
| `KLABIS_OTLP_LOGGING_ENDPOINT` | `https://otel.example.org/v1/logs` |
| `KLABIS_OTLP_METRICS_ENDPOINT` | `https://otel.example.org/v1/metrics` |
| `KLABIS_OTLP_AUTHORIZATION` | `Basic <base64 of user:password>`, e.g. from `printf 'klabis-prod:<password>' \| base64` |
| `KLABIS_FARO_PROXY_TARGET_URL` | `https://otel.example.org/faro/collect` |
| `KLABIS_INSTANCE_ID` | environment name, e.g. `prod`; the `instance` label in Prometheus and Loki |

The SPA always sends browser telemetry (Faro) to same-origin `/faro/collect`. Each environment handles that path in one of three ways:

- **Spring proxy:** set `KLABIS_FARO_PROXY_TARGET_URL` as in the table. The backend forwards each request and adds the `KLABIS_OTLP_AUTHORIZATION` header.
- **Reverse proxy on the Klabis host:** set `KLABIS_FARO_PROXY_TARGET_URL` empty, which removes the Spring endpoint. Route `/faro/collect` in that proxy to `https://otel.example.org/faro/collect` and have it add the `Authorization` header.
- **No telemetry:** answer `/faro/collect` with a static `204`. An unrouted `404` makes Faro log a console error for every batch.

## Claude Code

These go in `~/.claude/settings.json` under `env`. They replace any per-signal `OTEL_EXPORTER_OTLP_*_ENDPOINT` values.

```json
"OTEL_EXPORTER_OTLP_PROTOCOL": "http/protobuf",
"OTEL_EXPORTER_OTLP_ENDPOINT": "https://otel.example.org",
"OTEL_EXPORTER_OTLP_HEADERS": "Authorization=Basic%20<base64 of claude-code:password>"
```

The space in the header value must be written as `%20`. For the local stack, use `http://localhost:4318` and leave out the header.

## Grafana on the PC

```bash
tools/observability-vps/tunnel.sh user@vps          # keep running
docker compose -f tools/observability-vps/grafana-remote.compose.yaml up -d
```

The remote Grafana uses `network_mode: host`, which works only on Linux Docker.

Grafana runs at http://localhost:9031, with the same dashboards and datasource uids as the local stack on 9030. The two can run side by side because the tunnel uses offset ports.

Grafana alerts are evaluated only while this Grafana runs.

## Disk budget

The stack targets 500 MB of disk for 20–30 daily users:

| Store | Retention (`.env`) | Estimate |
|---|---|---|
| Prometheus | `30d`, capped at `200MB` | ~150 MB |
| Loki | `14d` | ~40 MB |
| Tempo | `168h` | ~40 MB |
| WAL and index overhead | | ~50–100 MB |

The estimate is rough. Check it after the first week of real traffic:

```bash
docker system df -v | grep klabis-observability
docker stats --no-stream
```

To bring the size down, lower retention in `.env` and run `docker compose up -d`.

## Rollback

- **Klabis:** unset the `KLABIS_OTLP_*` and `KLABIS_FARO_PROXY_TARGET_URL` env vars, or drop the `metrics` profile.
- **VPS:** run `docker compose down`. The volumes keep the data. Add `-v` to delete it.
