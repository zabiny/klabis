---
name: block-generated-files
enabled: true
event: file
tool_matcher: Edit|Write
action: block
conditions:
  - field: file_path
    operator: regex_match
    pattern: (docs/openapi/klabis-full\.json|frontend/src/api/(klabisApi\.d\.ts|halTypes\.ts)|/build/generated/)
---

Generated file — do not edit. Change the OpenAPI spec in `docs/openapi/spec/` and run `npm run openapi` (frontend/); it regenerates `klabis-full.json` and the frontend types.
