# Tasks

## 1. Load more notifications

- [x] 1.1 Raise the `size` maximum of `getNotificationFeed` in `docs/openapi/spec/notifications.yaml` from 100 to 500 (D2), then regenerate the bundle and the frontend types. Enforce the maximum on the feed endpoint, since the spec `maximum` alone is not validated. Verify with a controller test that `size=500` is accepted and `size=501` gives 400. Also verify that the generated interfaces compile.
- [x] 1.2 Replace the paging on the feed page (D1, D3, D4):
  - `count` lives in the URL (default 20, a multiple of 20, at most 500) and the feed is requested with `page=0&size=<count>`.
  - "Načíst další" raises `count` by 20, and the text "Zobrazeno X z Y" is shown below the list.
  - The button is hidden once everything is shown, and the text and the button are hidden on an empty list.
  - A filter change removes `count` from the URL.
  - The table `Pagination`, the page-size select and their labels are removed.

  Verify with feed page unit tests for:
  - the initial request and the count text,
  - "Načíst další" raising `count` and the request size,
  - the button hidden when everything is shown and for few notifications,
  - restoring `count` from the URL, including invalid values,
  - a filter change resetting `count`,
  - the 500 cap.

  Run `npm run build`.
- [x] 1.3 Update the E2E feed scenarios:
  - replace "User browses to older notifications" with the spec scenario "User loads older notifications", using "Načíst další" and the count text,
  - remove the page-size step and the page-arrow steps,
  - update the "Not automated" header for the remaining scenarios of the three modified requirements, naming their covering unit tests.

  Run the notification E2E scenarios against the local environment, after restarting the backend.

## 2. Verification

- [ ] 2.1 Run the full backend suite, the frontend unit tests with `npm run build`, the full E2E suite against the local environment, and `openspec validate load-more-notification-feed --strict`. All must pass.
