---
paths:
  - "docs/openapi/spec/**"
---

# OpenAPI spec

- Load the `klabis-api-spec` skill before editing — `docs/openapi/spec/` is the source of truth for DTOs, `*Api` interfaces, endpoint authorization and frontend HAL types.
- After a change regenerate both outputs: `./gradlew openapiBundle` (from `backend/`) and `npm run openapi` (from `frontend/`).
- Never edit generated output: `docs/openapi/klabis-full.json`, `build/generated/**`, `frontend/src/api/klabisApi.d.ts`, `frontend/src/api/halTypes.ts`.
