# Tasks

Vertical slices; each slice is TDD (failing test first) and lands its own backend tests, frontend tests and API spec changes. Backend work follows the `backend-patterns` skill, API work the `klabis-api-spec` skill, frontend work the `hal-navigator-patterns` skill, E2E work the `gherkin-bdd` skill.

Slices 1 to 4 set the module up (feed, settings, delivery, minors) and are exercised through a test-only notification created by the service in tests. Slice 5 adds the first real producer.

## 1. Notification feed (module setup)

- [x] 1.1 Add abstract `Notification` aggregate (`NotificationId`, recipient, `NotificationType` value object, derived `addressee()`, created/read time, `copyFor`), the `NotificationTypeHandler` interface and `NotificationTypeRegistry` (fails on duplicate key), a test subtype with a test handler, memento with `type` discriminator storing the handler's attributes DTO as JSON `attributes`, repository and the `notifications` table in `V001__initial_schema.sql`; verify with domain tests (`markRead`, `isRead`, `isForGuardian`, `copyFor`), a registry test (duplicate key) and a repository `@DataJdbcTest` round-tripping the test subtype through its DTO
- [x] 1.2 `NotificationService.notify(notification)` stores the notification for the addressee and registers `NotificationCreated`; `NotificationMessageFactory` assembles the template context (common attributes, current names from members, the handler's template variables, the handler's link with the `/api` prefix dropped) and `NotificationRenderer` renders `templates/notifications/{type}/{channel}-title|text` through `TemplateRenderer`; verify with application-service tests (record stored, event with the id only) and renderer tests against test templates; include a test proving `linkTo` outside an HTTP request yields a relative path, and a test that fails when any registered handler lacks one of the six templates
- [x] 1.3 Feed API in `notifications.yaml` (title and text rendered from the `feed-*` templates when read): `getNotificationFeed`, `getUnreadNotificationCount`, `markNotificationRead`, `markAllNotificationsRead`, root link `notificationFeed`; regenerate bundle and frontend types; implement the controller; verify with `@WebMvcTest` (own notifications only, newest first, another user's notification answers 404, templates present only while unread)
- [x] 1.4 Frontend: bell with unread count (incl. "99+") in `Layout` and the feed page on `/notifications` (list, unread highlight, click marks read and navigates, "Označit vše jako přečtené", empty state); verify with component tests
- [x] 1.5 `NotificationRetentionJob` (`@Scheduled`, nightly) deletes notifications older than 90 days; verify with a test using a fixed `Clock` (ADR-006)

## 2. Notification settings (module setup)

- [ ] 2.1 Add `NotificationPreferences` aggregate with overrides keyed by type over the handler's `ChannelDefaults`, memento, repository and the `notification_preferences` table in `V001`; verify with domain tests covering defaults, overrides and a type added later (100 %)
- [ ] 2.2 `Authority.NOTIFICATIONS_MANAGE_SETTINGS` (`MEMBER`, `SPECIFIC`) self-granted in `SelfRelationshipSource` except to a minor member, with its label in the frontend authority labels; settings API: extend `getNotificationSettings` with `pushAvailable`, `managedByGuardians` and `preferences` (one row per registered handler, ordered); add `updateNotificationPreferences` on `/api/notifications/preferences/{memberId}` with `x-klabis-authority: [NOTIFICATIONS_MANAGE_SETTINGS]` and `memberId` as `x-klabis-target-id: MEMBER`, `type` a plain string; root link `settings` (section `main`, "Nastavení") always present; drop the old `notifications` root link; device templates only when push is configured; verify with relationship-source tests (adult, non-member, minor) and `@WebMvcTest` (own update ok, someone else's 403, `MEMBERS:MANAGE` holder 403, unregistered type 400, minor gets no update template)
- [ ] 2.3 Frontend: "Nastavení" page on `/settings/notifications` with the "Nastavení notifikací" tab hosting the moved device UI (hidden without push) and the type × channel table; "Nastavení" menu entry in the desktop main section, not in the mobile bottom nav; feed links to settings; home-page "Notifikace" panel removed; test notification target `/settings/notifications`; verify with component tests and updated `Layout`/`HomePage` tests
- [ ] 2.4 E2E: member switches off e-mail for a notification type and the setting persists after reload; desktop menu shows "Nastavení"; verify the scenarios pass

## 3. Delivery by push and e-mail

- [ ] 3.1 `PushDeliveryListener` (`@ApplicationModuleListener` on `NotificationCreated`) sends push rendered from the `push-*` templates to an adult addressee per their settings; verify with unit tests (push on, push off, no devices)
- [ ] 3.2 `EmailDeliveryListener` sends the e-mail rendered from `email-title.txt`/`email-text.html` (absolute link from the base URL) per the addressee's settings, skips recipients without an e-mail, swallows SMTP failures; verify with unit tests incl. a failing `EmailService` leaving the stored notification intact
- [ ] 3.3 Modulith scenario test: `NotificationService.notify` → stored record → push and e-mail sent after commit; verify the test passes

## 4. Notifications about a minor reach the guardians

- [ ] 4.1 Members public API: `LegalGuardians.guardiansOf(MemberId)` returning `LegalGuardianContactDto` (members and non-members) and `Members.isMinor(MemberId)`; verify with application-service tests and the Modulith module structure test
- [ ] 4.2 Add `NOTIFICATIONS_MANAGE_SETTINGS` to `LegalGuardianGroup.delegatedAuthorities()` (not to `FreeGroup.delegatableAuthorities()`); verify with relationship-source tests and `@WebMvcTest` (guardian ok, other member 403, former guardian after the minor left the group 403)
- [ ] 4.3 Service routing: for a minor addressee store `copyFor(guardian)` per guardian; listeners apply design D4 (minor: no push, own e-mail if set; guardians: push and e-mail per the minor's settings; guardians' own settings ignored); verify with unit tests for each row of the D4 table
- [ ] 4.4 Settings API: embedded `minors` (`targetIdsOf(NOTIFICATIONS_MANAGE_SETTINGS, MEMBER)` minus the user) with their preferences and the update template per child, `managedByGuardians` = no grant over oneself; verify with `@WebMvcTest`
- [ ] 4.5 Frontend: per-child section on the settings tab, read-only own settings with the note for a minor; verify with component tests

## 5. Negative balance notification (first producer)

- [ ] 5.1 `MemberAccount` registers `MemberAccountBalanceChanged(eventId, memberId, previousBalance, newBalance, occurredAt)` in deposit, charge, registration charge and reversal; verify with domain unit tests for each operation (100 % of the new branches)
- [ ] 5.2 `NegativeBalanceNotification` (`accountId`, `newBalance`) and `NegativeBalanceHandler` (key `negative-balance`, label "Záporný zůstatek", push on, e-mail on; attributes DTO; template variables; link to `FinanceApi.getAccount` for owner and guardians; `@NamedInterface("finance.rest")` on `finance.infrastructure.restapi`) whose listener creates the notification for the account owner only when `previous >= 0 && new < 0`; the six templates in `templates/notifications/negative-balance/` (push text without amount); verify with handler unit tests (crossing, already negative, back to zero, exactly zero, link, DTO round trip), rendering tests for all six templates and a Modulith scenario test from a finance charge to stored notifications for a minor and both guardians
- [ ] 5.3 E2E in `member-accounts.feature`: finance manager charges a member below zero, member sees the bell count and the "Záporný zůstatek" notification linking to Finance; E2E in `legal-guardians.feature`: a minor's charge below zero shows the notification in the guardian's feed naming the child and opening the child's account; verify the scenarios pass

## 6. Finishing

- [ ] 6.1 Add an ADR to `docs/design-decisions.md` for event-based notification integration, fan-out on write and auto-registered type handlers; update the authorization reference in the `backend-patterns` skill and `backend/CLAUDE.md` for `NOTIFICATIONS_MANAGE_SETTINGS`; add a short "how to add a notification type" reference to the `backend-patterns` skill; verify they read correctly
- [ ] 6.2 Run the full backend test suite, frontend tests and the E2E suite against a local environment; verify all pass and `openspec validate introduce-notification-feed --strict` is clean
- [ ] 6.3 Add label `BackendCompleted` to [#28](https://github.com/zabiny/klabis/issues/28), [#354](https://github.com/zabiny/klabis/issues/354) and [#27](https://github.com/zabiny/klabis/issues/27) once the backend part is merged

## Workflow follow-up

- Merge the device requirements of `push-notifications` into the `notifications` spec after archive (one spec per module).
- Move `NotificationRetentionJob` to Quartz once `introduce-quartz-scheduler` is implemented.
- Archive the change after review.
