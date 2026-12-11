---
paths:
  - "frontend/src/**/*.{ts,tsx}"
---

# Frontend code

- Load the `hal-navigator-patterns` skill before changing pages or components that read or act on HAL+FORMS data (the `frontend-developer` agent has it preloaded).
- Follow `_links` and `_templates`; never build API URLs by hand.
- No `any` — use generated types from `@/api` (`*Resource` types, `components['schemas'][...]`). Generated files (`klabisApi.d.ts`, `halTypes.ts`) are never edited; regenerate with `npm run openapi`.
- User-facing texts come from `@/localization` (`labels`, `getFieldLabel`, `getTemplateLabel`, `getNavLabel`, `getEnumLabel`); `constants/messages.ts` is legacy.
- Icons come from `lucide-react` (not `@heroicons/react`).
- TanStack Query: pass `onSuccess` per call (`mutate(data, { onSuccess })`), not on the `useMutation` hook — the hook-level callback can fire several times in StrictMode. Query keys are domain-based arrays (`['members', id]`).
- Verify a change with `npm run lint` and `npm run build` — CI runs both; `tsc --noEmit` and tests miss some errors.
