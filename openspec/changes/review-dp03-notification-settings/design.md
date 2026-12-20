# Design

## Context

- Each notification type is a `NotificationTypeHandler` with a `NotificationType` key and `ChannelDefaults` (push, e-mail). `NotificationTypeRegistry` lists the handlers in display order.
- `NotificationPreferences` (aggregate, identity `UserId`) stores `Map<NotificationType, ChannelSetting>` overrides; a value equal to the default is stored as "no override". Table `notifications.notification_preferences` in `V001`.
- API: `GET /api/notifications` (settings of the user and their minors), `PUT /api/notifications/preferences/{memberId}` (rows per type), `GET /api/notifications/types` (feed filter options), `GET /api/notifications/feed?type=…&unread=…`.
- Frontend: settings table per type, feed filters "Typ notifikace" and "Jen nepřečtené" (default off), both kept in the URL.

## Goals / Non-Goals

**Goals:**
- Category as a first-class domain concept: settings, defaults and the feed filter work on categories.
- A new type is added by declaring its category only.

**Non-Goals:**
- No change of channels (push, e-mail), routing to guardians, retention or notification texts.
- No migration of stored per-type overrides (no production data).

## Decisions

### D1 — Domain variant B: category in the domain (chosen by the user)

| Element | Change |
|---|---|
| `NotificationCategory` (value object, new) | Key (`FINANCE`, `TRAINING_GROUPS`, `GROUPS`, `REGISTRATIONS`, `EVENT_COORDINATION`), display order, label and `ChannelDefaults`. A closed set in code: a new category always comes with new code. |
| `NotificationTypeHandler` | Declares `category()`; `defaults()` is removed (moved to the category). `label()` and `displayOrder()` become unused and are removed (`TestNotificationHandler` is adjusted). |
| `NotificationTypes` | Gets `typesOf(category)` and rejects a handler without a category in its constructor (`Assert.notNull`). `NotificationTypeRegistry` (mappers) is unchanged. |
| `NotificationPreferences` | Overrides keyed by `NotificationCategory`; `isEnabled(category, channel)` and `apply(category, push, email)`, defaults taken from the category. The caller (`NotificationDeliveryService`, `NotificationSettingsService`) finds the category of a type through `NotificationTypes`; the aggregate knows no handlers. |
| `NotificationType`, `Notification` | Unchanged. |

*Alternative A (minimal):* keep per-type storage and write the category value to all its types – rejected by the user; types could drift apart.

### D2 — Storage

`overrides` is a JSON text in `notifications.notification_preferences`; only its keys change from type to category, in the memento and in the column comment in `V001` (no new migration script; H2 resets on restart). Reading skips unknown keys, as `NotificationRepositoryAdapter` does for unknown types.

### D3 — API

| Change | Detail |
|---|---|
| `GET /api/notifications` | Settings rows per category: `category` (key), `label`, `push`, `email`, for the user and each minor section. |
| `PUT /api/notifications/preferences/{memberId}` | Rows carry `category` instead of `type`; schema `NotificationPreference.type` → `category`. An unknown category is rejected with the typed error `/errors/unknown-notification-category`, a duplicate with `/errors/duplicate-notification-category` (replacing the `-type` errors, `UnknownNotificationTypeException`, `DuplicateNotificationTypeException`, `labels.ts`). Nothing is changed. |
| `GET /api/notifications/categories` (replaces `/types`, `getNotificationCategories`) | Categories in display order with labels (`NotificationCategoryOption`); HAL link `notificationCategories` replaces `notificationTypes` on the feed. |
| `GET /api/notifications/feed` | Query parameter `category` replaces `type`. `NotificationFilter` filters by a set of types (`in(...)`) built from `typesOf(category)`. An unknown category returns an empty page, as an unknown type does today. |

Spec file `docs/openapi/spec/notifications.yaml` (descriptions of the changed endpoints included); regenerate the bundle and frontend types. Labels `typeColumn`, `typeFilter`, `feedEmptyForType` become "Kategorie"/category wording; a label for "no unread notifications of this category" is added.

### D4 — "Jen nepřečtené" default on is a frontend default

The server keeps `unread` optional. `useUrlFilters` supports a `default` only for string filters; add `default?: boolean` to `BooleanFilter` (the parameter is removed from the URL when equal to the default, otherwise written as `true`/`false`). Reload and back keep the choice. The empty state text follows the active filters (unread, category, both).

### D5 — Documentation

Amend ADR-014 in `docs/design-decisions.md` (categories are a closed enum, a new category is a change of shared code, types stay open) and update `.claude/skills/backend-patterns/references/notification-types.md` (handlers declare a category instead of `defaults()`); run its `scripts/check-refs.sh`.

```mermaid
flowchart LR
    T[NotificationType handler] -->|declares| C[NotificationCategory]
    C -->|owns| D[ChannelDefaults]
    P[NotificationPreferences] -->|override per| C
    F[Feed filter category] -->|typesOf| NT[NotificationTypes]
```

## Glossary

| Term | Meaning |
|---|---|
| Kategorie notifikací (notification category) | Part of the application that notifications come from; the unit of the push/e-mail setting and of the feed filter. |

## Risks / Trade-offs

- [Users lose their current per-type choices] → accepted, no production data; everybody starts from the category defaults.
- [Old bookmarked feed URLs with `?type=`] → ignored, filter falls back to "Vše".
- [A hand-typed unknown `?category=` shows "Vše" but an empty page] → inherited behaviour of the type filter, acceptable.

## Migration Plan

Backend and frontend ship together; `V001` updated in place. Rollback = revert the release.
