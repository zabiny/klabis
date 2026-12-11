---
paths:
  - "backend/src/main/java/com/klabis/common/**"
---

# Shared kernel (`common`)

`common` is used by every module (security primitives, HATEOAS helpers, value-object converters, validation, GDPR encryption, rate limiting). After changing it:

- update the `backend-patterns` skill (and `backend/CLAUDE.md` if behaviour changes) so future sessions stay accurate;
- run `.claude/skills/backend-patterns/scripts/check-refs.sh` when a class or member the skill mentions was renamed or removed.
