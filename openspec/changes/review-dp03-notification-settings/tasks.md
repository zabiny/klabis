# Tasks

## 1. Feed opens with unread only (frontend only)

- [x] 1.1 Write failing frontend tests: "Notifikace" without URL parameter has "Jen nepřečtené" on and lists only unread; switching off lists all and survives reload/back; empty-state texts for unread, category and both; "Zobrazeno X z Y" counts matching notifications. Verify: tests fail.
- [x] 1.2 Add `default?: boolean` to `BooleanFilter` in `useUrlFilters` and use it for the unread filter; follow the active filters in the empty state text. Verify: tests from 1.1 pass.

## 2. Categories in the domain, delivery and settings API (one vertical slice)

- [x] 2.1 Change `GET /api/notifications`, `PUT /api/notifications/preferences/{memberId}` (category rows, typed errors `unknown-/duplicate-notification-category`) in `docs/openapi/spec/notifications.yaml` and `_shared/problem.yaml`; regenerate bundle and frontend types. Verify: generation succeeds.
- [x] 2.2 Write failing backend tests: handlers declare categories and defaults come from the category; `NotificationPreferences` keyed by category; delivery of "Pozvánky do skupin" and "Změny ve skupinách" follows the "Skupiny" setting, other categories unaffected; minors/guardians routing unchanged; settings rows per category with defaults; update by category; unknown category → typed error and nothing changed; duplicate category → typed error; guardian section for a minor, minor read-only. Verify: tests fail.
- [x] 2.3 Implement `NotificationCategory`, `category()` on the six handlers (remove `defaults()`; `label()` and `displayOrder()` stay until 3.3 because `/api/notifications/types` still serves them), `NotificationTypes.typesOf`, re-keyed `NotificationPreferences` and memento (skip unknown keys), `V001` comment, services and controller, exceptions and labels. Verify: tests from 2.2 pass, application starts.
- [x] 2.4 Write failing frontend tests: settings table shows the five categories (own and minor sections), saving sends category rows, error labels. Verify: tests fail.
- [x] 2.5 Implement the table and labels. Verify: tests from 2.4 pass.

## 3. Feed filter by category (vertical slice API → UI)

- [x] 3.1 Replace `/api/notifications/types` with `/api/notifications/categories`, the link `notificationTypes` with `notificationCategories` and the feed parameter `type` with `category` in the spec; regenerate. Verify: generation succeeds.
- [x] 3.2 Write failing backend tests: categories in display order; feed filtered by category returns notifications of all its types; combines with `unread`; unknown category → empty page. Verify: tests fail.
- [x] 3.3 Implement (`NotificationFilter` with a set of types, repository `in(...)`); remove `label()` and `displayOrder()` from the handlers together with `/api/notifications/types`. Verify: tests from 3.2 pass.
- [x] 3.4 Write failing frontend tests: filter "Kategorie" with "Vše" + five categories, kept in the URL, combines with "Jen nepřečtené", old `?type=` ignored. Verify: tests fail.
- [x] 3.5 Implement. Verify: tests from 3.4 pass.

## 4. Documentation

- [x] 4.1 Amend ADR-014 in `docs/design-decisions.md` and update `.claude/skills/backend-patterns/references/notification-types.md`; run `scripts/check-refs.sh` of `backend-patterns`. Verify: script passes.

## 5. Verification

- [x] 5.1 Update E2E: `notification-feed.feature` (older notifications need unread ones, type rule → category, default unread step, header links), `notification-settings.feature` ("Záporný zůstatek" → "Finance"), `steps/notifications.steps.ts` (`type=`, "Typ notifikace", `unread=true`); run the E2E suite. Verify: `npm run test:e2e` green.
- [ ] 5.2 Manually check on http://localhost:3000 as `ZBM9500` and as guardian `EXT0001`. Verify: categories, defaults and filters match the specs.
- [x] 5.3 Run `openspec validate review-dp03-notification-settings --strict`. Verify: valid.
