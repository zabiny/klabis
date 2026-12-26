---
name: app-level-navigation-tests
description: how to test cross-page navigation through the real App (see src/pages/backLink.test.tsx)
metadata:
  type: reference
---

Cross-page behaviour is testable by rendering the real `App` in `MemoryRouter`: mock only `api/authorizedFetch` (answer by `toApiHref(url)` pathname) and pass `AuthContext.Provider` a fake value. Browser back/forward = `act(() => navigate(-1))` from a probe next to `App`. Harness: `frontend/src/pages/backLink.test.tsx`.

**Why:** page tests mocking `useHalPageData` cannot show navigation between pages.
