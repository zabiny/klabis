# Proposal

## Why

The application review (2026-12-20) found the notification settings too fine-grained: every notification type is its own row, and each new type adds another row the member has to understand. Members think in parts of the application ("finance", "my groups", "registrations"), not in individual notification types. The feed also opens with read notifications mixed in, although members come there for the unread ones.

## What Changes

- **Notification settings by category.** The "Nastavení notifikací" tab shows one row per category, still with the push and e-mail channels:

| Category | Notification types | Push default | E-mail default |
|---|---|---|---|
| Finance | Záporný zůstatek | on | on |
| Tréninkové skupiny | Zařazení do tréninkové skupiny | on | off |
| Skupiny | Pozvánky do skupin, Změny ve skupinách | on | on |
| Přihlášky | Přihlášky někým jiným | on | on |
| Vedoucí akce | Naplněná kapacita akce | on | on |

  Every notification type follows the setting of its category. A new type joins the existing category that fits its topic and recipient; a new category is introduced only when none fits.
  **Behaviour change:** "Změny ve skupinách" had e-mail off by default and now follows "Skupiny" (e-mail on), so group leaders get an e-mail about every membership change in their free groups. Confirmed with the category defaults above.
- **Feed filter by category.** The feed filter "Typ notifikace" becomes "Kategorie" and offers the five categories.
- **Feed opens with unread only.** The filter "Jen nepřečtené" is switched on by default; the member switches it off to see read notifications too. Requirements that assumed read notifications in the list (highlighting, opening, marking all read, "Zobrazeno X z Y", empty states) are adjusted accordingly.
- **BREAKING (settings data):** existing per-type settings are replaced by per-category settings. The application is not in production; stored overrides are dropped and every user starts from the category defaults.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `notifications`: settings per category instead of per type (list of categories, defaults, settings table, delivery and guardian routing now read "category"), feed filter by category, unread filter on by default and the feed requirements affected by it.

## Impact

- Backend (`notifications` module): new `NotificationCategory` value object, each `NotificationTypeHandler` declares its category, `NotificationPreferences` keyed by category, defaults per category, feed filter by several types, settings and feed-filter API and its typed errors/labels (`docs/openapi/spec/notifications.yaml`), the JSON keys of the preferences column in `V001`, ADR-014 amendment and the `backend-patterns` reference.
- Frontend: settings table rows per category (own and minors' sections), feed filter "Kategorie", "Jen nepřečtené" default on, labels.
- E2E: scenarios on the settings tab and on the feed filters.
