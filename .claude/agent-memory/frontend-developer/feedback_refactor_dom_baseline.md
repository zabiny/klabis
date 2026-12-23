---
name: refactor-dom-baseline
description: verify a pure page refactor by diffing main innerHTML/ariaSnapshot per role before and after; stopping the local env leaves the vite child running
metadata:
  type: feedback
---

For behaviour-preserving page splits, capture `main` innerHTML, ariaSnapshot and a full-page screenshot per role before editing, then `cmp` after.

**Why:** HTML/aria are deterministic (two baselines were byte-identical), so any diff is real. PNGs alone occasionally differ by a few pixels after HMR; re-capture before investigating.

**How to apply:** do not edit `src` while a capture runs (HMR). After `runLocalEnvironment.sh`, killing the printed frontendPid leaves the `vite` child on port 3000; stop the listener too.
