---
name: css-var-opacity-classes
description: Tailwind opacity modifiers on the CSS-variable colors (bg-success/20 etc.) emit no CSS, so several Badge variants have no background
metadata:
  type: project
---

Semantic colors are `var(--color-*)`, so `bg-success/20`, `bg-primary/20` generate nothing; `text-primary-light` does not exist either. `Badge` variants primary/success/warning/error/info therefore render without background.

**Why:** found while restyling the fee group page (2026-12-23); fixing Badge globally was out of scope.

**How to apply:** to get a tinted badge pass `!bg-success-bg` / `!bg-primary-subtle !text-primary`; compare screenshots before trusting a Badge variant.
