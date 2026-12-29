# Screen inventory

Every screen of the application with its route, the design-system pattern it is built from and its wireframe in [Klabis Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx). The wireframes are the layout reference for this change; they show today's content (or what the spec requires, where the two differ) arranged in design-system patterns. Where the design system and a spec disagree, the spec wins. HAL+FORMS dialogs are not listed separately; they all use the Dialog pattern (bottom sheet on mobile).

Patterns: **List** = PageHeader + FilterBar + DataTable (mobile: ListItem rows). **Detail** = PageHeader (breadcrumbs, badges, meta, actions) + Cards with DescriptionList, Tabs where the page has sections. **Form** = Card sections with `kl-form-grid`. **Print** = plain table for printing, screen view in a Card.

| # | Screen | Route | Pattern | Design-system sample | Wireframe |
| --- | --- | --- | --- | --- | --- |
| 1 | Přihlášení | `/login` | Login | ScreenLogin | [Login Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Login-Page-Wireframes) |
| 2 | Nastavení hesla | `/password-setup` | Login (form card) | ScreenLogin | [Login Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Login-Page-Wireframes) |
| 3 | Žádost o nové heslo | `/password-setup/request` | Login (form card) | ScreenLogin | [Login Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Login-Page-Wireframes) |
| 4 | Chybové stránky (chyba, 403, 404) | — | EmptyState | EmptyState | [Error Pages Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Error-Pages-Wireframes) |
| 5 | Přehled | `/` | Dashboard cards | ScreenDashboard, MobileDashboard | [Dashboard Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Dashboard-Page-Wireframes) |
| 6 | Kalendář | `/calendar-items` | MonthCalendar | MonthCalendar | [Calendar Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Calendar-Page-Wireframes) |
| 7 | Detail položky kalendáře | `/calendar-items/:id` | Detail | — | [Calendar Item Detail Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Calendar-Item-Detail-Page-Wireframes) |
| 8 | Akce | `/events` | List | ScreenEvents | [Events List Page Wireframe](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Events-List-Page-Wireframe) |
| 9 | Detail akce (karty s informacemi, záložky Přihlášky, Doprava, Ubytování; úprava na místě) | `/events/:id` | Detail + Form | ScreenEventDetail, ScreenEventEdit, MobileRegistration | [Event Detail Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Event-Detail-Page-Wireframes) |
| 10 | Správa přihlášek | `/events/:id/registration-management` | List (editable rows) | DataTable | [Registration Management Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Registration-Management-Page-Wireframes) |
| 11 | Prezenčka | `/events/:id/roll-call` | List (mobile first) | MobileRollCall, only „Přítomen“ per spec | [Roll Call Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Roll-Call-Page-Wireframes) |
| 12 | Seznam přihlášených | `/events/:id/registered-list` | Print | — | [Event Print Lists Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Event-Print-Lists-Page-Wireframes) |
| 13 | Seznam pro ubytování | `/events/:id/accommodation-list` | Print | — | [Event Print Lists Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Event-Print-Lists-Page-Wireframes) |
| 14 | Seznam na dopravu | `/events/:id/transport-list` | Print | — | [Event Print Lists Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Event-Print-Lists-Page-Wireframes) |
| 15 | Nastavení akcí (záložky Typy akcí, Disciplíny, Šablony) | `/event-settings/*` | Tabs + List | DataTable, Tabs | [Event Settings Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Event-Settings-Page-Wireframes) |
| 16 | Členové | `/members` | List | MobileMembers | [User list page Wireframe](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-User-list-page-Wireframe) |
| 17 | Detail člena | `/members/:id` | Detail + Form | ScreenMemberDetail | [User Detail Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-User-Detail-Page-Wireframes) |
| 18 | Účet člena | `/members/:memberId/account` | Detail + List | ScreenFinance, MobileFinance, Dialog (transakce) | [Member Account Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Member-Account-Page-Wireframes) |
| 19 | Historie příspěvků člena | `/members/:memberId/fee-history` | List | DataTable | [Member Fee History Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Member-Fee-History-Page-Wireframes) |
| 20 | Skupiny | `/groups` | List | DataTable | [Groups Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Groups-Page-Wireframes) |
| 21 | Detail skupiny | `/groups/:id` | Detail | — | [Group Detail Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Group-Detail-Page-Wireframes) |
| 22 | Tréninkové skupiny | `/training-groups` | List | DataTable | [Training Groups Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Training-Groups-Page-Wireframes) |
| 23 | Detail tréninkové skupiny | `/training-groups/:id` | Detail | — | [Training Group Detail Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Training-Group-Detail-Page-Wireframes) |
| 24 | Skupiny zákonných zástupců | `/legal-guardian-groups` | List | DataTable | [Legal Guardian Groups Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Legal-Guardian-Groups-Page-Wireframes) |
| 25 | Detail skupiny zákonných zástupců | `/legal-guardian-groups/:id` | Detail | — | [Legal Guardian Group Detail Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Legal-Guardian-Group-Detail-Page-Wireframes) |
| 26 | Detail zákonného zástupce | `/legal-guardians/:id` | Detail | ScreenMemberDetail | [Legal Guardian Detail Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Legal-Guardian-Detail-Page-Wireframes) |
| 27 | Členské příspěvky (aktivní kampaň, katalog typů, minulé kampaně) | `/membership-fee-types` | Detail sections + List | DataTable | [Membership Fees Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Membership-Fees-Page-Wireframes) |
| 28 | Detail typu příspěvku | `/membership-fee-types/:id` | Detail + Form | MoneyInput | [Membership Fee Type Detail Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Membership-Fee-Type-Detail-Page-Wireframes) |
| 29 | Detail kampaně výběru příspěvků | `/fee-selection-campaigns/:id` | Detail + List | — | [Fee Selection Campaign Detail Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Fee-Selection-Campaign-Detail-Page-Wireframes) |
| 30 | Detail skupiny příspěvků | `/membership-fee-groups/:id` | Detail | — | [Membership Fee Group Detail Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Membership-Fee-Group-Detail-Page-Wireframes) |
| 31 | Přehled účasti | `/attendance-overview` | List | DataTable, FilterBar | [Attendance Overview Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Attendance-Overview-Page-Wireframes) |
| 32 | Štítky | `/tags` | List | DataTable | [Tags Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Tags-Page-Wireframes) |
| 33 | Notifikace | `/notifications` | Feed | NotificationFeed | [Notifications Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Notifications-Page-Wireframes) |
| 34 | Nastavení notifikací | `/settings/notifications` | Form (preferences table, devices) | Checkbox, Switch | [Notification Settings Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Notification-Settings-Page-Wireframes) |
| 35 | Synchronizace s ORIS | `/sync/attempts` | Tabs + List | ScreenSync | [Sync Overview Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Sync-Overview-Page-Wireframes) |
| 36 | Správa aplikace | `/application-management` | List | DataTable | [Application Management Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Application-Management-Page-Wireframes) |
| 37 | Obecná HAL stránka (fallback) | `*` | Detail | — | [Generic HAL Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Generic-HAL-Page-Wireframes) |

Shared frame for all screens: [App Frame Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-App-Frame-Page-Wireframes) — Sidebar, top bar, bottom navigation with five entries (Domů, Kalendář, Akce, Finance, Členové; see `align-spec-contradictions`), page header, toast, dialog and bottom sheet. Amount fields: [Money Input Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Money-Input-Wireframes).

## Design-system content not in the specs

Shown in the design-system samples but not described by any spec, so not part of this change. Candidates for a later spec-driven proposal:

- Prezenčka: name search, filter „Neoznačení / Všichni“, progress summary, „Hotovo“ action, states „Omluven“ / „Nepřítomen“ (the last two conflict with the spec).
- Mobile bottom navigation „Domů, Kalendář, Akce, Finance, Více“ with members, groups and admin pages under „Více“ (spec: every everyday destination incl. Finance in the bar, admin pages not on mobile).
- Přehled: deadline alert with „Přihlásit se“, „Můj účet“ balance card, „Moje skupiny“ card.
- Účet člena: „Pohyby za rok“ summary card, search in transaction descriptions.
- Detail člena: account balance card.
- Členové on mobile: call button in each row.
- Top bar: global search „Hledat akci nebo člena“.
