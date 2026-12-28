---
name: ui-barrel-mocks-in-page-tests
description: Some page tests replace components/UI with a partial mock; importing a new kit component from the barrel breaks them
metadata:
  type: project
---

Tests such as `GenericHalPage.test.tsx` mock the whole `components/UI` barrel and list only a few exports.

**Why:** a page that starts importing `PageHeader`, `Card` or `RowActionButton` from the barrel fails with "No export is defined on the mock".

**How to apply:** in such pages import from the component file (`components/UI/PageHeader`), which leaves the test unchanged.
