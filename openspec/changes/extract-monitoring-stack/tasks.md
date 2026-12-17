## 1. Nový repozitář stack_monitoring

- [ ] 1.1 Založit `~/Documents/Devel/stack_monitoring` (`git init`) a zkopírovat `tools/{alloy,loki,prometheus,tempo,observability-vps}` a `tools/grafana/{ds.yaml,dashboards.yaml}` se zachováním struktury
- [ ] 1.2 Přenést `spring-boot-dashboard.json` a `spring-boot-observability.json` do `grafana/dashboards/`
- [ ] 1.3 Vytvořit `docker-compose.yml` z prometheus/tempo/loki/alloy/grafana služeb dnešního compose (bez Mailpitu, vlastní síť a volume)
- [ ] 1.4 Upravit cesty (`tools/...` → nový layout) v lokálním compose a v `observability-vps/` (`compose.yaml`, `grafana-remote.compose.yaml`, `tunnel.sh`, `README.md`)
- [ ] 1.5 Napsat `README.md` stacku: spuštění, porty, OTLP kontrakt (`localhost:4318`), VPS nasazení, retence, připojení Grafana MCP
- [ ] 1.6 Ověřit: `docker compose up` ve stack_monitoring, datasource Prometheus/Tempo/Loki zdravé, dashboardy provisionované
- [ ] 1.7 První commit ve stack_monitoring (podepsaný)

## 2. Úklid repozitáře klabis

- [ ] 2.1 Odstranit `tools/{alloy,loki,prometheus,tempo,observability-vps}`
- [ ] 2.2 V `tools/grafana/` ponechat jen `dashboards/klabis-red.json`; smazat `ds.yaml`, `dashboards.yaml` a Spring Boot dashboardy
- [ ] 2.3 `docker-compose.yml`: ponechat jen Mailpit, odstranit síť `klabis-network` a `volumes`
- [ ] 2.4 `.mcp.json`: odstranit záznam `grafana`
- [ ] 2.5 Ověřit, že Mailpit startuje z upraveného `docker-compose.yml`

## 3. Dokumentace

- [ ] 3.1 `README.md`: odstranit řádky Prometheus/Grafana/Tempo, opravit text a odkaz na compose (`docker-compose.mailpit.yml` → `docker-compose.yml`), zachovat CRLF
- [ ] 3.2 `backend/CLAUDE.md`: zobecnit zmínku o observability stacku v bodě metrics
- [ ] 3.3 `docs/developerManual/08-modules.html`: zobecnit větu o exportu metrik do stacku
- [ ] 3.4 Ověřit `grep -riE "grafana|prometheus|tempo|loki|alloy|observability-vps"` mimo `openspec/changes/archive` a kód backendu: žádné zbytky

## 4. Ověření a dokončení

- [ ] 4.1 Backend s profilem `metrics` proti stacku ze stack_monitoring: traces, logy a metriky doputují (Faro přes backend proxy také)
- [ ] 4.2 Backend testy beze změn kódu (`FaroProxy*`, `observability` balíček) projdou
- [ ] 4.3 Aktualizovat popis PR #492 (stack už není součástí repozitáře)
- [ ] 4.4 Aktualizovat memory poznámku o observability stacku a upozornit na ruční smazání ufw pravidla
