# Design

## Context

See proposal.md for motivation. Requirements are in `specs/oris-club-key`, `specs/data-synchronization` and `specs/application-navigation`.

Current state:

- `Authority.DEVELOPER` (`TargetType.NONE`, `GrantForm.ALL`) is internal: `assignableAuthorities()` and `UserPermissions` drop it, and `AuthorityToDtoConverter` refuses to map it, so it never reaches the permissions dialog. The bootstrap `admin` user and ZBM9000 hold it because they receive `grantableOverAll()`. It gates exactly one thing: `RootAdminLinkProcessor` adds the `admin` root link, which the frontend (`useIsAdmin`) uses to unlock the raw HAL view and the admin route mode.
- The club key lives in `common.settings`: `OrisClubKeyPort` (`store`, `isSet`, `clear`, no getter), `OrisClubKeyAccessor` (read side for `DefaultOrisClubMembers` only), `InMemoryOrisClubKeyAdapter` (reads `klabis.oris.club.key` with an empty default), `OrisClubKeyManagementService`. The REST resource `/api/oris/club-key` (`oris.yaml`) is gated by `x-klabis-authority: SYNC_MANAGE` and is linked from the root as `orisClubKey` (only with the `oris` profile).
- The frontend `SyncOverviewPage` shows the tab "Nastavení synchronizace" when the root carries `orisClubKey`. The "Synchronizace" menu entry follows the `syncOverview` root link (`SYNC_MANAGE`).
- The database is in-memory only, so the schema is changed in `V001__initial_schema.sql` directly and stored `DEVELOPER` values need no migration (bootstrap recreates users on every start).
- OAuth2 scopes only matter for `client_credentials` tokens (`SCOPE_TO_AUTHORITIES`). User tokens carry no authorities, which are resolved per request.

## Goals / Non-Goals

**Goals:**

- One internal authority `SYSTEM:ADMINISTRATOR` for everyone who runs the system, replacing `DEVELOPER`.
- Club key managed only by `SYSTEM:ADMINISTRATOR`, kept encrypted across restarts.
- A small key/value settings table that `tm-03` can reuse for the time offset.

**Non-Goals:**

- No UI for granting `SYSTEM:ADMINISTRATOR`. It stays bootstrap-only, like `DEVELOPER` today.
- No general settings page, no admin UI listing settings.
- No `client_credentials` access to system administration (no scope maps to it).
- No change to how the club key is used by ORIS member synchronisation.

## Decisions

### D1: `SYSTEM_ADMINISTRATOR` replaces `DEVELOPER` in place

`Authority.DEVELOPER("DEVELOPER", NONE, ALL)` becomes `Authority.SYSTEM_ADMINISTRATOR("SYSTEM:ADMINISTRATOR", NONE, ALL)`, together with a scope constant `SYSTEM_SCOPE = "SYSTEM"` for consistency with the other scopes. Every existing reference is renamed: `assignableAuthorities()`, `UserPermissions` (manageable set), `AuthorityToDtoConverter` (still refuses to map it), `RootAdminLinkProcessor`. The `admin` root link keeps its name, so the frontend admin tooling needs no change.

Alternative considered: keep `DEVELOPER` and add a second internal authority. Rejected because both would be held by the same people and gate neighbouring things.

### D2: Settings table and club key storage (DOMAIN DECISION – decided: option b)

Both options add the table `common.system_setting` (`setting_key` primary key, `setting_value`, `updated_at`) to `V001__initial_schema.sql`, and both store the club key encrypted with the existing `common.encryption` service (`EncryptedString`, as for birth numbers).

**Option a) A dedicated adapter per setting (rejected)**

`InMemoryOrisClubKeyAdapter` is replaced by `JdbcOrisClubKeyAdapter`, which implements the unchanged `OrisClubKeyPort` and `OrisClubKeyAccessor` and reads and writes its own row. Every further setting would add its own adapter over the same table. Rejected because further settings follow soon (club bank account number, ...), and each would repeat the same row handling.

**Option b) A generic system settings store (CHOSEN)**

A `SystemSettings` port in `common.settings` with typed `SettingKey`s. Each key declares its value type and whether the value is stored encrypted, so encryption is decided once per setting, at the key's definition, and never by the caller. A single JDBC adapter implements the port. `OrisClubKeyPort` / `OrisClubKeyAccessor` keep their contract (no getter on the port) and are implemented on top of `SystemSettings`. The time offset of `tm-03` and future settings (club bank account number, ...) become new `SettingKey`s, each defined by the code that owns the setting.

```mermaid
classDiagram
    direction LR
    class SystemSettings {
        <<port>>
        find(SettingKey~T~) Optional~T~
        put(SettingKey~T~, T)
        remove(SettingKey~T~)
    }
    class SettingKey~T~ {
        <<value object>>
        name
        valueType
        encrypted
    }
    class SettingKeys {
        ORIS_CLUB_KEY
    }
    class JdbcSystemSettingsAdapter {
        <<secondary adapter>>
    }
    class SystemSettingMemento {
        settingKey
        settingValue
        updatedAt
    }
    class EncryptionService
    class OrisClubKeyPort {
        <<port>>
        store(clubKey)
        isSet()
        clear()
    }
    class OrisClubKeyAccessor {
        <<port>>
        currentKey()
    }
    class OrisClubKeySettings {
        <<adapter>>
    }
    SystemSettings <|.. JdbcSystemSettingsAdapter
    JdbcSystemSettingsAdapter ..> SystemSettingMemento
    JdbcSystemSettingsAdapter ..> EncryptionService : encrypted keys only
    SystemSettings ..> SettingKey
    SettingKeys ..> SettingKey
    OrisClubKeyPort <|.. OrisClubKeySettings
    OrisClubKeyAccessor <|.. OrisClubKeySettings
    OrisClubKeySettings ..> SystemSettings
```

| Element | Change | Description |
|---|---|---|
| `SystemSettings` | added | Port for installation-wide settings: find, put, remove by typed key. |
| `SettingKey<T>` | added | Name, value type and an "encrypted" flag of one setting. Defined once per setting. |
| `SettingKeys.ORIS_CLUB_KEY` | added | `oris.club-key`, string, encrypted, package-private. Other settings define their key in the package that owns them (for example the time offset of `tm-03`). |
| `JdbcSystemSettingsAdapter` + `SystemSettingMemento` | added | Persists settings in `common.system_setting`. Encrypts and decrypts values of encrypted keys through `EncryptionService`. |
| `OrisClubKeySettings` | added | Implements `OrisClubKeyPort` and `OrisClubKeyAccessor` on top of `SystemSettings`. |
| `OrisClubKeyPort`, `OrisClubKeyAccessor`, `OrisClubKeyManagementService` | unchanged | Callers keep the "no getter" guarantee. |
| `InMemoryOrisClubKeyAdapter` | removed | Replaced by `OrisClubKeySettings`. |

Guarding the secret: `SystemSettings.find(ORIS_CLUB_KEY)` would return the decrypted key. To keep the original D9 guarantee, only `OrisClubKeySettings` and other `common.settings` internals use `SystemSettings` for the club key. `SettingKeys.ORIS_CLUB_KEY` is package-private in `common.settings`, so no other module can even name it.

### D3: No configuration seed

The in-memory adapter reads `klabis.oris.club.key` through `@Value` with an empty default, but the property is not set anywhere in the repository (no yml, script or test). It is dropped together with the in-memory adapter. After a fresh start the application holds no club key until a system administrator supplies one.

### D4: Access to the club key and the synchronisation overview

- `/api/oris/club-key` (GET, PUT, DELETE): `x-klabis-authority: SYSTEM_ADMINISTRATOR`. The `orisClubKey` root link appears only for system administrators (still only with the `oris` profile).
- The `syncOverview` link and every other sync endpoint stay on `SYNC_MANAGE`.
- Frontend: the "Synchronizace" menu entry is shown when the root carries `syncOverview` **or** `orisClubKey`. Today `SyncOverviewPage` is gated on the sync overview resource, which a system administrator without `SYNC:MANAGE` cannot load. The page therefore loads that resource only when the root carries `syncOverview`. The tabs "Vyžaduje pozornost" and "Všechny pokusy" come from that resource as today, and "Nastavení synchronizace" appears when the root carries `orisClubKey`. The default tab is the first one available, so a system administrator without `SYNC:MANAGE` lands directly on the settings tab.

## API

No new endpoints. Changed authorization only:

| Endpoint | Operation | Before | After |
|---|---|---|---|
| `GET /api/oris/club-key` | `getClubKeyState` | `SYNC_MANAGE`, scope `SYNC` | `SYSTEM_ADMINISTRATOR`, scope `openid` |
| `PUT /api/oris/club-key` | `setClubKey` | `SYNC_MANAGE`, scope `SYNC` | `SYSTEM_ADMINISTRATOR`, scope `openid` |
| `DELETE /api/oris/club-key` | `clearClubKey` | `SYNC_MANAGE`, scope `SYNC` | `SYSTEM_ADMINISTRATOR`, scope `openid` |

HAL root links:

| Rel | Condition before | Condition after |
|---|---|---|
| `admin` | `DEVELOPER` | `SYSTEM_ADMINISTRATOR` |
| `orisClubKey` | `oris` profile + `SYNC_MANAGE` | `oris` profile + `SYSTEM_ADMINISTRATOR` |
| `syncOverview` | `SYNC_MANAGE` | unchanged |

Request and response bodies and the HAL+FORMS affordances `setClubKey` / `clearClubKey` are unchanged.

## Risks / Trade-offs

- [A sync manager loses access to the key they used to manage] → Intended (spec). In practice the club's administrators hold both.
- [The encryption password/salt changes between restarts, so the stored key cannot be decrypted] → The adapter treats an undecryptable value as "no key held" and logs a warning, so the administrator re-enters it. Same failure mode as before the change (key missing after restart), never a crash.
- [A new secret setting is defined without the encrypted flag] → Encryption is part of the `SettingKey` definition, reviewed when the key is added.
- [Another module reads the club key through the generic store] → `SettingKeys.ORIS_CLUB_KEY` is package-private to `common.settings`.

## Migration Plan

In-memory database only: schema change in `V001`, no data migration. After deployment the key is supplied once and then kept.

## Glossary

- **System administrator**: a user holding the internal authority `SYSTEM:ADMINISTRATOR`. Runs the installation: sets system-wide secrets, uses developer tooling and, in test environments, moves the application time.
- **System setting**: a single installation-wide value stored under a well-known key (for example the ORIS club key or the time offset).
- **Setting key**: the definition of one system setting: its name, the type of its value and whether the value is stored encrypted.
