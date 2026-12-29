# Proposal

## Why

Drawing a wireframe for every screen of the frontend restyle (`restyle-frontend-design-system`) uncovered nine places where two specifications, or a specification and the application, say different things. The product owner decided each of them on 2026-12-28; this change writes those decisions into the specifications and makes the backend follow them, so the restyle and later work build on one consistent description.

## What Changes

| # | Topic | Decision | Where it changes |
|---|-------|----------|------------------|
| 1 | Mobile bottom navigation | Exactly "Domů", "Kalendář", "Akce", "Finance", "Členové". Groups leave the bar. | spec; frontend in the restyle |
| 2 | Activation link validity | 4 hours, as `users` and the application say. The 72-hour requirement goes. | spec only |
| 3 | Requesting an activation link | Always the same neutral confirmation, also for an unknown login name and an already active account. The application already answers this way; only one scenario of the spec said otherwise. | spec; backend service simplified |
| 4 | ORIS club key | A held key can be replaced directly ("Nahradit klíč"), without discarding it first. | spec + backend (HAL template) + frontend action |
| 5 | Member permissions button | "Správa oprávnění" | spec only (app already uses it) |
| 6 | Member account operations | "Vklad" and "Platba" everywhere, dialog "Vklad / Platba" | spec; frontend texts in the restyle |
| 7 | Events list filters and columns | The spec describes what the app offers: search, time window, year, "Vedoucí", "Doporučeno pro", event type, "Moje přihlášky"; type column. No status, organizer or date-range filter. | spec only |
| 8 | Owners of a free group | "Správce skupiny"; training groups keep "Trenér". | spec; frontend texts in the restyle |
| 9 | Fee selection deadline | "Uzávěrka výběru", action "Změnit uzávěrku" | spec; frontend texts in the restyle |

- **BREAKING (UI)**: groups are no longer reachable from the mobile bottom navigation. A separate change (`add-mobile-more-navigation`) adds a "Více" entry that makes the remaining parts of the application reachable on mobile.
- The specification no longer promises a message telling the user that their account is already active; the application never showed one.
- The unused welcome e-mail template, which still states a 72-hour link validity, is deleted.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `application-navigation`: the mobile bottom navigation lists exactly five everyday destinations, Finance included, groups excluded.
- `users-authentication`: the duplicate "Secure Activation Tokens" requirement (72 hours) is removed.
- `users`: the activation link request answers the same way for unknown and already active accounts.
- `oris-club-key`: the synchronisation settings offer "Nahradit klíč" while a key is held.
- `members`: the member detail button is named "Správa oprávnění".
- `member-accounts`: the operations are named "Vklad" and "Platba".
- `events`: the filter bar and the list requirement list the filters the application offers; the table shows the event type.
- `user-groups`: owners of a free group are named "správce skupiny".
- `membership-fees`: the selection deadline is named "Uzávěrka výběru".

## Impact

- Backend: `PasswordSetupServiceImpl.requestNewToken` (returns the neutral outcome for unknown and active accounts itself instead of an exception the controller swallows), the club key resource (offer `setClubKey` also while a key is held), `docs/openapi/spec/oris.yaml` template descriptions, the unused `WELCOME` e-mail template.
- Frontend: "Nahradit klíč" action in the sync settings. The texts of items 5, 6, 8, 9 and the five-item bottom navigation are implemented by `restyle-frontend-design-system`, which rewrites those screens anyway.
- E2E: scenarios that assert the old texts.
- Depends on nothing; `restyle-frontend-design-system` implements its frontend part after these specs are agreed.
