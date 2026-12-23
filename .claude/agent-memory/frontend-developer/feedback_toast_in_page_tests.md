---
name: toast-in-page-tests
description: ToastProvider renders no toasts (Layout does) - page tests need a small reader of useToast().toasts to assert a toast
metadata:
  type: feedback
---

`ToastProvider` only holds state; `pages/Layout.tsx` renders the toasts. In a page test add a component mapping `useToast().toasts` to text (see `MembersPage.test.tsx`).
