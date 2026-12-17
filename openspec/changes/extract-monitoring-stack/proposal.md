## Why

Monitorovací stack (Alloy, Prometheus, Tempo, Loki, Grafana a jeho VPS varianta) nemá s kódem Klabis nic společného kromě OTLP kontraktu na `localhost:4318`. Žije ale v tomto repozitáři, mísí se s `tools/` a `docker-compose.yml` a jeho verze a nasazení nemají s release Klabis co dělat. Má vlastní repozitář `~/Documents/Devel/stack_monitoring`, který může používat i jiné aplikace (např. Claude Code telemetrie).

## What Changes

- Nový repozitář `~/Documents/Devel/stack_monitoring` s obsahem dnešního `tools/{alloy,loki,prometheus,tempo,observability-vps}`, `tools/grafana/{ds.yaml,dashboards.yaml}`, lokálním compose a Spring Boot dashboardy (`spring-boot-dashboard.json`, `spring-boot-observability.json`).
- Z tohoto repozitáře se odstraní přesunuté adresáře a soubory.
- `tools/grafana/` zůstane jen s `dashboards/klabis-red.json`. Do Grafany se importuje ručně (případně později přes GitHub integraci, mimo rozsah).
- `docker-compose.yml` obsahuje jen Mailpit; síť `klabis-network` a `volumes` se odstraní.
- `.mcp.json`: záznam `grafana` se odstraní (MCP se připojí ke stacku z nového repozitáře).
- Dokumentace: `README.md` (sekce Lokální prostředí; oprava odkazu na neexistující `docker-compose.mailpit.yml` → `docker-compose.yml`), `backend/CLAUDE.md`, `docs/developerManual/08-modules.html` bez odkazů na stack.
- Backend (`application-metrics.yml`, `FaroProxy*`) se nemění; OTLP endpointy zůstávají konfigurovatelné env proměnnými.

```mermaid
flowchart LR
    subgraph klabis[repo klabis]
        BE[Backend + profil metrics]
        FE[Frontend Faro]
        D[tools/grafana/dashboards/klabis-red.json]
        M[Mailpit compose]
    end
    subgraph stack[repo stack_monitoring]
        A[Alloy] --> P[Prometheus]
        A --> T[Tempo]
        A --> L[Loki]
        G[Grafana + Spring Boot dashboardy]
    end
    BE -->|OTLP 4318| A
    FE -->|Faro přes backend proxy| A
    D -.->|ruční import| G
```

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/` – prohledáno na monitoring (grafana, prometheus, tempo, loki, alloy, observability, telemetry); žádná specifikace monitoring nepopisuje, nalezené shody jsou jen slovo "temporary" v `member-accounts` a `data-synchronization`.

**Why no spec update is needed:**
Mění se pouze umístění vývojářské infrastruktury a dokumentace. Aplikační kód, API, OTLP kontrakt ani chování pro uživatele se nemění.

## Impact

- Repozitář: odstranění `tools/{alloy,loki,prometheus,tempo,observability-vps}`, části `tools/grafana`, služeb ze `docker-compose.yml`, záznamu v `.mcp.json`.
- Vývojářský workflow: monitoring se spouští z `stack_monitoring`; Klabis ho potřebuje jen při zapnutém profilu `metrics`.
- PR #492 popisuje stack jako součást repozitáře; popis je třeba upravit.
- Mimo repozitář: pravidlo ufw `klabis: Prometheus scrape backend` (ruční smazání), memory poznámka o observability stacku.
