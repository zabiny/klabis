---
paths:
  - "backend/src/main/java/com/klabis/sync/**"
  - "backend/src/main/java/com/klabis/**/application/sync/**"
  - "backend/src/main/java/com/klabis/**/infrastructure/orissync/**"
  - "backend/src/main/resources/application*.yml"
---

# Synchronisation configuration

Architecture of the `sync` module and its adapters: `backend/CLAUDE.md` → Modules.

What a failed adapter call means (retry, category, circuit breaker) is decided only by `SyncFailurePolicy`. Before throwing or catching exceptions in an adapter, read the `backend-patterns` skill, `references/synchronization-adapter.md` → Failures.

## Synchronisation engine (`sync` module)

`SyncProperties` (`com.klabis.sync.application`, `@ConfigurationProperties(prefix = "klabis.sync")`) — operational limits, all with coded defaults per `docs/design-decisions.md` ADR-005 / D19:

- `max-attempts` (default `5`), `claim-lease` (`5m`), `history-retention` (`30d`), `retry-delay.initial`/`multiplier`/`max` (`15m` / `2` / `24h`) — configurable but not wired to env vars in `application.yml`; override via `klabis.sync.*` properties directly if needed.
- `in-attempt-retry.max-attempts` (default `3`) and `in-attempt-retry.delay` (`1s`) — retry of a single external system call within one attempt, unlike `max-attempts` / `retry-delay`, which apply between runs. Not wired to env vars either.
- `scan-cron` (nightly full pass, default `0 0 2 * * *`) and `due-scan-interval` (frequent due scan, default `15m`) — externalized via `KLABIS_SYNC_SCAN_CRON` / `KLABIS_SYNC_DUE_SCAN_INTERVAL` env vars in `application.yml`.
- `history-retention-cron` (when attempts older than `history-retention` are deleted, default `0 0 3 * * *`) — env `KLABIS_SYNC_HISTORY_RETENTION_CRON`.

## ORIS event registration sync (`events` module)

Both under `klabis.events.*` in `application.yml`:

- `oris-entries-discovery-cron` (env `KLABIS_EVENTS_ORIS_ENTRIES_DISCOVERY_CRON`, default `0 30 * * * *` = hourly at :30) — schedule of the ORIS entries discovery, which pulls in ORIS entries of paired club members for every ACTIVE ORIS-synced event (also runs once 30 s after startup). Already-paired registrations are kept in step by the engine's own scans, not by this job.
- `oris-entries-cache-ttl` (env `KLABIS_EVENTS_ORIS_ENTRIES_CACHE_TTL`, default `5m`) — TTL of the per-event ORIS entries cache (`OrisEventEntries`) shared by the discovery job and the adapter, so one ORIS read serves a whole pass and on-demand registration loads.
