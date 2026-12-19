---
paths:
  - "docs/openapi/spec/**"
---

# OpenAPI spec

- Load the `klabis-api-spec` skill before editing — `docs/openapi/spec/` is the source of truth for DTOs, `*Api` interfaces, endpoint authorization and frontend HAL types.
- After a change run `npm run openapi` (from `frontend/`): it regenerates `docs/openapi/klabis-full.json` and the frontend types; backend codegen reads the spec YAML directly. `./gradlew openapiBundle` is an alternative bundler call (`-PopenapiCheck` validates only, used by CI). `npm run openapi` also runs as a `pre*` hook before `dev`, `build`, `test` and `lint`, so a fresh checkout needs no manual step.
- Generated output (`docs/openapi/klabis-full.json`, `build/generated/**`, `frontend/src/api/klabisApi.d.ts`, `frontend/src/api/halTypes.ts`) is protected by a hookify block — change the spec instead.
