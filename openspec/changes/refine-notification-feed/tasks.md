# Tasks

## 1. Feed layout and paging

- [x] 1.1 Restyle the feed page to the shared list-page layout (D4):
  - an `h1` followed by a toolbar of secondary buttons,
  - "Nastavení notifikací" as a `Button` with the `Settings` icon, shown only with the `notificationSettings` link,
  - "Označit vše jako přečtené" next to it.

  Verify with feed page unit tests that the settings button navigates to the settings route and is hidden without the link.
- [x] 1.2 Add paging to the feed page (D3, D4):
  - `page` and `size` live in URL search params and are passed to the feed request,
  - the shared `Pagination` control is driven by the feed's `page` metadata, with page sizes 10/20/50.

  Verify with unit tests for moving between pages, changing the page size, and restoring the page from the URL. Run `npm run build`.
- [x] 1.3 Update the E2E settings step to click the "Nastavení notifikací" button. Add an E2E scenario for browsing to an older page of the feed, and list the remaining paging scenarios as "Not automated" with the unit tests that cover them. Verify against the local environment.

## 2. Filter by notification type

- [ ] 2.1 Add the optional `type` query parameter to `getNotificationFeed`, and add `getNotificationTypes` (`GET /api/notifications/types`), linked from the feed as `notificationTypes` (D1, D2, API chapter of design.md). Regenerate the bundle and the frontend types. Verify with `openapiBundle` and the generated interfaces compiling.
- [ ] 2.2 Add the type filter on the backend:
  - extend `NotificationFilter` with a type, plus the JDBC adapter condition,
  - pass `type` through `NotificationFeedService` and the controller, so the paging links keep it and an unknown type gives an empty page,
  - implement `getNotificationTypes` from the registry, in display order, with the `notificationTypes` feed link.

  Verify with repository tests for the type filter, and controller tests for the filtered page, the paging links carrying `type`, the unknown type, the types catalogue and the new link.
- [ ] 2.3 Add the "Typ notifikace" select to the feed page:
  - the options come from the `notificationTypes` link, with "Vše" first,
  - the value lives in the URL, and changing it resets the page to 0,
  - there is a filtered empty-state text.

  Verify with unit tests for the options, the filtered request, the page reset and the empty state. Run `npm run build`.
- [ ] 2.4 Add an E2E scenario "User shows only one type" and list the remaining filter scenarios as "Not automated" with their covering tests. Verify against the local environment.

## 3. Filter unread notifications

- [ ] 3.1 Add the optional `unread` query parameter to `getNotificationFeed` in the spec, then regenerate the bundle and the frontend types. On the backend, pass it from the controller through `NotificationFeedService` to the existing `NotificationFilter.unread`, combined with `type`. Verify with controller tests for the unread-only page, the combination with `type`, `unread=false` meaning no restriction, and the paging links carrying `unread`.
- [ ] 3.2 Add the checkbox "Jen nepřečtené" to the feed filter bar:
  - the value lives in the URL, and changing it resets the page to 0,
  - it combines with the type filter,
  - there is an empty-state text for unread.

  Verify with unit tests for the request parameters, the page reset, the combination with the type and the empty state. Run `npm run build`.
- [ ] 3.3 Add an E2E scenario for showing only unread notifications and list the remaining unread scenarios as "Not automated" with their covering tests. Verify against the local environment.

## 4. Verification

- [ ] 4.1 Run the full backend suite, the frontend unit tests with `npm run build`, the full E2E suite against the local environment, and `openspec validate refine-notification-feed --strict`. All must pass.

## Workflow follow-up

- `introduce-notification-feed` is already archived, so this change can be archived once it is implemented.
