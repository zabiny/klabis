# Screen inventory

Every screen of the application with its route, the design-system pattern it is built from and whether a wireframe exists. Where the design system and a spec disagree, the spec wins. HAL+FORMS dialogs are not listed separately; they all use the Dialog pattern (bottom sheet on mobile).

Patterns: **List** = PageHeader + FilterBar + DataTable (mobile: ListItem rows). **Detail** = PageHeader (breadcrumbs, badges, meta, actions) + Cards with DescriptionList, Tabs where the page has sections. **Form** = Card sections with `kl-form-grid`. **Print** = plain table for printing, screen view in a Card.

| # | Screen | Route | Pattern | Design-system sample | Wireframe |
| --- | --- | --- | --- | --- | --- |
| 1 | Přihlášení | `/login` | Login | ScreenLogin | new |
| 2 | Nastavení hesla | `/password-setup` | Login (form card) | ScreenLogin | new |
| 3 | Žádost o nové heslo | `/password-setup/request` | Login (form card) | ScreenLogin | new |
| 4 | Chybové stránky (chyba, 403, 404) | — | EmptyState | EmptyState | new (one page) |
| 5 | Přehled | `/` | Dashboard cards | ScreenDashboard, MobileDashboard | new |
| 6 | Kalendář | `/calendar-items` | MonthCalendar | MonthCalendar | new |
| 7 | Detail položky kalendáře | `/calendar-items/:id` | Detail | — | new |
| 8 | Akce | `/events` | List | ScreenEvents | update existing |
| 9 | Detail akce (záložky Informace, Přihlášky, Ubytování, Doprava; úprava na místě) | `/events/:id` | Detail + Form | ScreenEventDetail, ScreenEventEdit, MobileRegistration | update existing |
| 10 | Správa přihlášek | `/events/:id/registration-management` | List (editable rows) | DataTable | new |
| 11 | Prezenčka | `/events/:id/roll-call` | List (mobile first) | MobileRollCall, only „Přítomen“ per spec | new |
| 12 | Seznam přihlášených | `/events/:id/registered-list` | Print | — | new |
| 13 | Seznam na ubytování | `/events/:id/accommodation-list` | Print | — | new |
| 14 | Seznam na dopravu | `/events/:id/transport-list` | Print | — | new |
| 15 | Nastavení akcí (záložky Typy akcí, Disciplíny, Šablony) | `/event-settings/*` | Tabs + List | DataTable, Tabs | new |
| 16 | Členové | `/members` | List | MobileMembers | update existing |
| 17 | Detail člena | `/members/:id` | Detail + Form | ScreenMemberDetail | update existing |
| 18 | Účet člena | `/members/:memberId/account` | Detail + List | ScreenFinance, MobileFinance, Dialog (transakce) | new |
| 19 | Historie příspěvků člena | `/members/:memberId/fee-history` | List | DataTable | new |
| 20 | Skupiny | `/groups` | List | DataTable | new |
| 21 | Detail skupiny | `/groups/:id` | Detail | — | new |
| 22 | Tréninkové skupiny | `/training-groups` | List | DataTable | new |
| 23 | Detail tréninkové skupiny | `/training-groups/:id` | Detail | — | new |
| 24 | Skupiny zákonných zástupců | `/legal-guardian-groups` | List | DataTable | new |
| 25 | Detail skupiny zákonných zástupců | `/legal-guardian-groups/:id` | Detail | — | new |
| 26 | Detail zákonného zástupce | `/legal-guardians/:id` | Detail | ScreenMemberDetail | new |
| 27 | Členské příspěvky (aktivní kampaň, katalog typů, minulé kampaně) | `/membership-fee-types` | Detail sections + List | DataTable | new |
| 28 | Detail typu příspěvku | `/membership-fee-types/:id` | Detail + Form | MoneyInput | new |
| 29 | Detail kampaně výběru příspěvků | `/fee-selection-campaigns/:id` | Detail + List | — | new |
| 30 | Detail skupiny příspěvků | `/membership-fee-groups/:id` | Detail | — | new |
| 31 | Přehled účasti | `/attendance-overview` | List | DataTable, FilterBar | new |
| 32 | Štítky | `/tags` | List | DataTable | new |
| 33 | Notifikace | `/notifications` | Feed | NotificationFeed | new |
| 34 | Nastavení notifikací | `/settings/notifications` | Form (preferences table, devices) | Checkbox, Switch | new |
| 35 | Synchronizace s ORIS | `/sync/attempts` | Tabs + List | ScreenSync | new |
| 36 | Správa aplikace | `/application-management` | List | DataTable | new |
| 37 | Obecná HAL stránka (fallback) | `*` | Detail | — | new |

Shared frame for all screens (one wireframe page): Sidebar, top bar, bottom navigation with the entries the spec defines, page header, toast, dialog and bottom sheet.

## Design-system content not in the specs

Shown in the design-system samples but not described by any spec, so not part of this change. Candidates for a later spec-driven proposal:

- Prezenčka: name search, filter „Neoznačení / Všichni“, progress summary, „Hotovo“ action, states „Omluven“ / „Nepřítomen“ (the last two conflict with the spec).
- Mobile bottom navigation „Domů, Kalendář, Akce, Finance, Více“ with members, groups and admin pages under „Více“ (spec: home, calendar, events, members, groups).
- Přehled: deadline alert with „Přihlásit se“, „Můj účet“ balance card, „Moje skupiny“ card.
- Účet člena: „Pohyby za rok“ summary card, search in transaction descriptions.
- Detail člena: account balance card.
- Členové on mobile: call button in each row.
- Top bar: global search „Hledat akci nebo člena“.
