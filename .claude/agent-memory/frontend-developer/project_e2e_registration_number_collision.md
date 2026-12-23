---
name: e2e-registration-number-collision
description: E2E registerMember can fail with "ZBM9501 is already in use" when the random birth year is 1995 - backend issue, not a regression
metadata:
  type: project
---

E2E `registerMember` picks a random adult birth year. For 1995 the backend generates the sequence from the count of members born that year (1 = ZBM9500), giving ZBM9501, which example data already assigns to a member born 1920 (`MembersDataBootstrap`). Seen 2026-12-23.

**How to apply:** rerun the scenario; the fix belongs to the backend bootstrap/generator.
