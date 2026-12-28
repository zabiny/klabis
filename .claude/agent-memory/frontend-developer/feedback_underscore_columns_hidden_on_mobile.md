---
name: underscore-columns-hidden-on-mobile
description: KlabisTable mobile card view drops columns whose name starts with "_", so row actions in "_actions" are unavailable on narrow screens
metadata:
  type: feedback
---

`CardView` filters out every column named `_...`. When a row action has to work on mobile, give the column a name without the underscore.

**Why:** "Spustit nyní" in an `_actions` column passed all desktop tests and was missing at 390 px (found only in the browser check, 2026-12-23).

**How to apply:** whenever adding a row action column; check the requirement about mobile and test with a stubbed `matchMedia` (`(max-width: 639px)`), via `vi.stubGlobal` (not `vi.restoreAllMocks`, which wipes the global matchMedia mock).

Since 2026-12-28: `KlabisTable`/`HalEmbeddedTable` take `renderMobileItem`, which replaces the label/value card on small screens and can hold row actions (used by EventsPage).
