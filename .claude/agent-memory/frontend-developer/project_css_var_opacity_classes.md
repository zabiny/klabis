---
name: css-var-opacity-classes
description: Tailwind opacity modifiers on the CSS-variable colors (bg-success/20 etc.) emit no CSS; use the *-bg / *-subtle tokens
metadata:
  type: project
---

Semantic colors are `var(--color-*)`, so `bg-success/20`, `bg-primary/10` generate nothing; `text-primary-light` does not exist either. Badge and most usages were switched to `bg-*-bg` / `bg-*-subtle` (2026-12-23). Hover variants with no matching token may remain (`Button` primary-ghost/warning-ghost, CalendarMonthGrid).

**How to apply:** tint with the existing tokens, never with `/NN` on a semantic color.
