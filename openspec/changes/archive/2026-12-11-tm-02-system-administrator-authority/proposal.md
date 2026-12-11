# Proposal

## Why

The club needs a role above the ordinary administrative permissions for settings that affect the whole system. The first two are the ORIS club key and, with `tm-03-time-travel-clock`, shifting the application's time in test environments. Today the club key can be set by anyone with the synchronisation permission (`SYNC:MANAGE`), and it is forgotten on every restart, so synchronisation silently stops until someone re-enters it. The internal `DEVELOPER` authority already describes "the people who run the system", but it is named for developer tooling only.

## What Changes

- **New authority `SYSTEM:ADMINISTRATOR`** replaces `DEVELOPER`. It stays internal: it is not offered in the member permissions dialog and is held only by the bootstrap administrator and users configured for it. Everything `DEVELOPER` gated today (the `admin` root link that unlocks the raw API view and the admin route mode in the frontend) is gated by `SYSTEM:ADMINISTRATOR`. No data migration is needed: the database is in-memory and bootstrap recreates users on every start.
- **BREAKING (permissions):** the ORIS club key can be supplied and discarded only by a user with `SYSTEM:ADMINISTRATOR`. A user with only the synchronisation permission no longer manages the key and is not told whether one is held.
- **The club key survives a restart.** It is stored encrypted in a new key/value table of system settings, replacing the in-memory store. The key is still never disclosed.
- **New system settings store:** a generic store of installation-wide settings (`SystemSettings`) over a key/value table (`system_setting`) owned by `common.settings`. Each setting declares whether its value is stored encrypted. `tm-03-time-travel-clock` (time offset) and upcoming settings (club bank account number, ...) reuse it.
- The "Nastavení synchronizace" tab, where the club key section lives, is also reachable for `SYSTEM:ADMINISTRATOR`, so that a system administrator without the synchronisation permission can manage the key.

```mermaid
flowchart LR
    SA["user with<br/>SYSTEM:ADMINISTRATOR"]
    SM["user with<br/>SYNC:MANAGE only"]
    TAB["Synchronizace /<br/>Nastavení synchronizace"]
    KEY["section<br/>Klíč klubu ORIS"]
    DB[("system_setting<br/>oris.club-key (encrypted)")]
    SA --> TAB
    SM --> TAB
    TAB --> KEY
    SA -- "supply / discard" --> KEY
    KEY --> DB
```

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `oris-club-key`: the club key is managed by the system administrator instead of the sync manager. The requirement "The Club Key Does Not Survive A Restart" becomes "the club key survives a restart".
- `data-synchronization`: the synchronisation overview requirement ("Requires The Synchronisation Permission") also admits the system administrator, but only to the "Nastavení synchronizace" tab.
- `application-navigation`: the "Synchronizace" main menu entry is also offered to the system administrator.

## Impact

- Backend: `Authority` enum (`DEVELOPER` → `SYSTEM_ADMINISTRATOR`), `RootAdminLinkProcessor`, `AuthorityToDtoConverter`, `UserPermissions`, bootstrap users, `common.settings` (`SystemSettings` port and JDBC adapter, club key adapter replacing `InMemoryOrisClubKeyAdapter`, new `system_setting` table in the Flyway migration), ORIS club key endpoint authorization in `docs/openapi/spec/oris.yaml`, sync overview authorization.
- Frontend: sync overview and settings tab visibility, main menu entry. `useIsAdmin` and the admin tooling keep working through the unchanged `admin` link.
- Tests and E2E scenarios that assume `SYNC:MANAGE` manages the club key.
- Independent of `tm-01-refactor-clock-injection`. Prerequisite for `tm-03-time-travel-clock` (authority and settings table).
