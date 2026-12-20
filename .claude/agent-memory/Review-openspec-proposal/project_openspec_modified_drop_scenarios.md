---
name: openspec-modified-drop-scenarios
description: Klabis openspec validator rejects a MODIFIED requirement that omits existing scenarios; REMOVED+ADDED is then the legitimate workaround, not a review finding
metadata:
  type: project
---

`openspec validate --strict` in Klabis fails when a MODIFIED block omits scenarios that the main spec still has ("archive refuses to drop them"). Verified 2026-12-20 by validating a copy of openspec/ in the scratchpad.

**Why:** a MODIFIED block replaces the whole requirement, and the project's validator guards against silently dropping scenarios.

**How to apply:** when a proposal uses REMOVED + ADDED (under a new name) to drop scenarios, do not flag it as a finding. Do check that the REMOVED entry has a Migration note and that other requirements in main specs do not still refer to the removed name or concept.
