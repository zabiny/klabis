---
name: notblank-rejects-patch-null
description: x-klabis-not-blank on a nullable PATCH field makes explicit null a 400, so never use it on a clearable field
metadata:
  type: project
---

`x-klabis-not-blank: true` on a `type: [string, 'null']` PATCH property rejects `{"field": null}` with 400.

**Why:** seen with `UpdateEventRequest.ranking` (2026-12-22), where null must clear the value.

**How to apply:** use it only on fields with no cleared state (`name`, `organizer`); for a clearable string use `pattern` or let the application refuse the blank value.
