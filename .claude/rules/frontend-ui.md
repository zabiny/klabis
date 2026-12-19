---
paths:
  - "frontend/src/**/*.{ts,tsx}"
---

# Frontend code

- Load the `hal-navigator-patterns` skill before changing pages or components that read or act on HAL+FORMS data (the `frontend-developer` agent has it preloaded).
- Follow `_links` and `_templates`; never build API URLs by hand.
- No `any` — use generated types from `@/api` (`*Resource` types, `components['schemas'][...]`). Generated files (`klabisApi.d.ts`, `halTypes.ts`) are never edited; regenerate with `npm run openapi`.
- User-facing texts come from the in-house `@/localization` (`src/localization/labels.ts`, Czech only, no i18n framework): `labels`, `getFieldLabel` (per-form override via second arg), `getTemplateLabel`, `getNavLabel`, `getEnumLabel`. `constants/messages.ts` is legacy.
- Icons come from `lucide-react` (not `@heroicons/react`).
- TanStack Query: pass `onSuccess` per call (`mutate(data, { onSuccess })`), not on the `useMutation` hook — the hook-level callback can fire several times in StrictMode. Query keys are domain-based arrays (`['members', id]`). Global defaults (`src/main.tsx`): `refetchOnWindowFocus: false`, `retry: 1`.
- Forms: Formik + Yup, bindings via `formik-mui` and `formik-mui-x-date-pickers`.
- Before committing, run `npm run lint`, the tests and `npm run build`, as CI does. `npm run build` (`tsc -b`) reports errors that `tsc --noEmit` misses (duplicate declarations), and only lint catches `react-refresh/only-export-components`.
