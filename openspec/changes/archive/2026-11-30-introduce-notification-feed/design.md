# Design

## Context

See proposal.md for motivation and specs/ for the required behaviour.

Current state:

- The `notifications` module (`com.klabis.notifications`) owns push devices (`NotificationDevice`), web push delivery and the public API `PushNotifications.send(UserId, PushMessage)`, which nothing calls yet. Its REST API is spec-first in `docs/openapi/spec/notifications.yaml`; `GET /api/notifications` returns the VAPID key and the user's devices. The root link `notifications` (section `main`) is added only when VAPID is configured and drives the home-page "Notifikace" panel.
- E-mail is shared infrastructure: `common.email.EmailService` with Thymeleaf templates in `resources/templates/email/` (welcome, password setup). Failures are logged, never thrown.
- `finance.domain.MemberAccount` (identity `MemberId`) changes its balance in `deposit`, `charge`, `chargeForRegistration` and `reverse`. It publishes no domain events today, but its memento already forwards aggregate events via `@DomainEvents`.
- `members` exposes `Members` and `LegalGuardians` as public ports. The guardians of a minor are known only inside the module (`LegalGuardianGroupPort.guardiansOf(MemberId)`, `GuardianContact`). `MemberId` and `UserId` share the same UUID.
- Authorization is relationship-based (ADR-010, ADR-011): `RelationshipSource` beans grant `SPECIFIC` authorities over targets per request; operations declare `x-klabis-authority` and `x-klabis-target-id` in the spec. Owner access is a self-grant (ADR-013): `SelfRelationshipSource` grants each user `SPECIFIC` authorities over their own `MemberId` (for example `MEMBERS_EDIT_PROFILE` to everyone except a minor member). `LegalGuardianGroupRelationshipSource` grants each guardian the fixed set `LegalGuardianGroup.delegatedAuthorities()` over the group's minors (among them `MEMBERS_EDIT_PROFILE` and `FINANCE_VIEW`, so guardians can open a minor's financial account, [#451](https://github.com/zabiny/klabis/issues/451)) and `GROUPS_OWNER` over the group. `AuthorizationEvaluator.targetIdsOf(authority, targetType)` lists the targets the user holds an authority over.
- The `sync` engine identifies entities of any module by `SyncTarget(SyncEntityType, String entityId)`, so it depends on no module's identifier type.
- Modules talk through Spring Modulith; listeners use `@ApplicationModuleListener` (asynchronous, after commit, own transaction, publication registry). Events carry ids plus what listeners need, no PII. Retention jobs use `@Scheduled` (for example `SyncHistoryRetentionJob`). Domain DDL goes into `V001__initial_schema.sql`; no new migration scripts.

## Goals / Non-Goals

**Goals:**

- A notification module that later steps extend by adding one handler class for the new type (with its domain subtype and six templates), without touching delivery, feed, settings, persistence or the REST API (D12).
- Finance stays unaware of notifications; the dependency points from `notifications` to the producing modules.

**Non-Goals:**

- Daily e-mail digest (likely later; the stored notifications make it possible).
- Notification types other than `negative-balance`.
- Merging the `push-notifications` spec into `notifications`. The project rule asks for one spec per module; merging the device requirements is a documentation follow-up after this change is archived.
- Real-time feed updates (websocket/SSE). The unread count refreshes on navigation and window focus.

## Decisions

### D1: Integration through domain events, the notification module depends on producers

The producing module publishes a plain domain event about its own domain (here: "balance changed", with previous and new balance). The listener of the notification type in `notifications` (D12) receives it; the type's domain handler decides whether a notification is due and creates the notification subtype for it (for example `NegativeBalanceNotification` with the account and the new balance) addressed to the user it is for (the addressee), then hands it to the notification service. The service stores the feed records and publishes `NotificationCreated` for each; delivery listeners send push and e-mail (D7).

```mermaid
sequenceDiagram
    participant FM as Finance: MemberAccount
    participant L as NegativeBalanceHandler
    participant S as NotificationService
    participant M as Members (public API)
    participant DB as Notification store
    participant D as Push / E-mail delivery listeners
    FM->>FM: charge / deposit / reverse
    FM-->>L: MemberAccountBalanceChanged(memberId, previous, new) after commit
    L->>L: previous >= 0 and new < 0 ?
    L->>S: notify(NegativeBalanceNotification(recipient = account owner, accountId, newBalance))
    S->>M: is addressee a minor? guardians
    S->>DB: save it + copyFor(guardian) per guardian
    DB-->>D: NotificationCreated(notificationId) per record, after commit
    D->>D: load notification + addressee's settings, decide channel per recipient
    D->>D: render {channel}-title / {channel}-text templates (D11), send
```

- **Why:** David's decision (step 2 discussion, point 8). The module has to know each type anyway (texts, links, defaults); the producer should not shape notifications.
- One notification type may listen to several producer events; several types may listen to the same event.
- **Alternative rejected:** a public `Notifications.send(...)` API called by producers. It makes every producer depend on notifications and spreads routing knowledge.

### D2: Event carries previous and new balance; the crossing is detected by the handler

`MemberAccount` registers `MemberAccountBalanceChanged(eventId, memberId, previousBalance, newBalance, occurredAt)` on every balance change. The handler notifies only when `previousBalance >= 0` and `newBalance < 0`. No "already notified" flag is stored: the crossing itself is the dedup rule, and optimistic locking on the aggregate serialises concurrent changes, so each crossing is seen once.

- **Alternative rejected:** a dedicated "balance turned negative" event decided in finance. It would move a notification concern into the finance domain.

### D3: One stored notification per recipient (fan-out on write)

The service resolves recipients when the event happens and stores a `Notification` per recipient. Read state lives on the record.

- **Why:** push and e-mail need recipients at that moment anyway; read state is per user; users whose role changes later (a new trainer or finance manager) do not see older notifications; with 200 to 300 users the volume is negligible. A digest can later be built from the same records.
- **Alternative rejected:** a global event log filtered at read time. Needs separate per-user read state and leaks old notifications to users who gain a role later.

### D4: Routing rules in code, minors redirected by the service

The addressee is set when the notification is created and stored with it: a subtype derives it from its own source attributes (for `negative-balance` the owner of `accountId`), otherwise it is the recipient. `copyFor(guardian)` keeps it. When the addressee is a minor, the service adds a record for each legal guardian. All channel decisions use the **addressee's** settings:

| Recipient | Feed | Push | E-mail |
|-----------|------|------|--------|
| Adult addressee | always | per own settings | own e-mail, per own settings |
| Minor addressee | always | **never** | own e-mail if set, per minor's settings |
| Each legal guardian of a minor addressee | always | per **minor's** settings | guardian's e-mail, per **minor's** settings |

By default the addressee is the recipient, which fits future management types (event managers, trainers of a group): their recipients' own settings apply. The guardian redirection applies whenever an addressee is a minor. Because the addressee is stored rather than recomputed, a guardian's copy keeps the minor as addressee for every type, including default-addressee ones (decided during implementation, 2026-11-30).

### D5: Settings stored as overrides on top of per-type defaults

`NotificationPreferences` (one per user) stores only the channel values the user (or a guardian) changed. Unset values fall back to the default declared by the type's handler (D12), evaluated at delivery and display time, so a newly added type starts with its defaults for everyone. Overrides are keyed by the type key; overrides of a type that no longer has a handler are ignored. Defaults are one set per type, the same for adults and minors (David, 2026-11-20); a separate minor default can be added to a type when one needs it. Consequence: when a minor turns 18, the values stay as they were, and push starts reaching the member's own devices instead of the guardians' (D4). No reaction to `MinorAgedOutEvent` is needed.

### D6: Managing settings is a self-granted and guardian-delegated authority

A new authority `Authority.NOTIFICATIONS_MANAGE_SETTINGS` (`NOTIFICATIONS:MANAGE_SETTINGS`, target type `MEMBER`, `GrantForm.SPECIFIC` only, label "Nastavení notifikací člena") means "may change this member's notification settings". It follows ADR-013:

- `SelfRelationshipSource` grants it over the user themself to every user except a minor member, the same rule as `MEMBERS_EDIT_PROFILE`. Non-member guardians therefore manage their own settings; the target is their `UserId` read as `MemberId` (same UUID). Age is evaluated per request, so the grant starts on the 18th birthday.
- `LegalGuardianGroup.delegatedAuthorities()` gains it, so every guardian holds it over every minor of their groups. The grant ends when the minor leaves the group (daily run after turning 18).
- It is not added to `FreeGroup.delegatableAuthorities()` (explicit list, so free groups cannot hand it out), never assignable, not held by administrators.

The settings update operation declares `memberId` as `x-klabis-target-id: MEMBER` and `x-klabis-authority: [NOTIFICATIONS_MANAGE_SETTINGS]`. The spec's rules then fall out of the grants without any check in the service: a minor holds no grant over themself (read-only), a guardian holds it over each child, an unrelated user or an administrator holds none. The settings page shows the update template wherever the user holds the authority, `managedByGuardians` is `!has(NOTIFICATIONS_MANAGE_SETTINGS, self)`, and the children's sections are `targetIdsOf(NOTIFICATIONS_MANAGE_SETTINGS, MEMBER)` minus the user themself.

- **Why:** ADR-013 removed the owner extension; owner rights are self-grants and a guardian's rights are the group's delegated authorities. A dedicated authority keeps "may edit the profile" and "may change notification settings" independent.
- **Alternatives rejected:** reusing `MEMBERS_EDIT_PROFILE` (couples two unrelated rights; a future change to who may edit profiles would silently change notification settings); a relation authority `LEGAL_GUARDIAN_OF` checked by the operation (states a relationship instead of a right, and the owner case would need a second authority anyway).

### D7: Delivery in event listeners

`Notification` registers `NotificationCreated(eventId, notificationId, occurredAt)` when created. Two listeners in the notifications module (`PushDeliveryListener`, `EmailDeliveryListener`, both `@ApplicationModuleListener`) load the notification, its handler (D12), the addressee's settings and the recipient's contact, apply D4, render the channel's templates (D11) and send. The listeners know no notification type. `PushNotifications` and `EmailService` already log and swallow delivery failures, so the publication completes and is never retried into duplicate deliveries. The event carries only the id, so no notification text or e-mail lands in the Modulith outbox.

- **Why:** storing the feed record and delivering are separate concerns; a slow or failing SMTP server never holds the transaction that writes the feed; new channels are new listeners.
- **Alternative rejected:** inline delivery in the service after saving.

### D8: A notification subtype per notification type, stored in one table

`Notification` is an abstract aggregate root with the attributes every notification has (id, recipient, type, created and read time). `NotificationType` is a value object holding the type key (for example `negative-balance`); each subtype returns its constant. The addressee (D4) is set at creation, derived by the subtype from its source attributes or defaulting to the recipient, and stored. Each notification type has its own subtype carrying what that type needs for its texts and its link, for example `NegativeBalanceNotification` with `accountId` (finance identifies an account by its owner's `MemberId`) and `newBalance` at the time of the change. No title, text or link is stored: they are rendered when the notification is sent or shown (D11).

The aggregate knows nothing about links, templates or storage formats; those are adapter-layer knowledge of the type's handler (D12). The guardian copies are made by `copyFor(guardian)`, which keeps every attribute and changes only the recipient.

Persistence: one table `notifications` with the common columns (including `addressee_id`), `type` (the type key) as discriminator and `attributes` (JSON in a TEXT column). The type's mapper converts the subtype's own attributes to an attributes DTO (a record, for example `NegativeBalanceAttributes(UUID accountId, BigDecimal newBalance)`) and back; `NotificationMemento` alone turns that DTO into JSON and back, using the DTO class the mapper declares for the stored `type`.

- **Why:** each type keeps its own typed attributes without a generic source reference; a new type adds a subtype, its handler, mapper, listener and templates, and nothing in the schema or the memento. The domain stays free of JSON.
- **Alternatives rejected:** a generic `NotificationSource(type, id)` reference (loses typed attributes the templates need); a table per subtype (a table and a join for every new type); a closed `NotificationType` enum (every new type would edit the enum and the memento's switch).

### D9: Retention by a daily `@Scheduled` job

`NotificationRetentionJob` deletes notifications older than 90 days every night (pattern of `SyncHistoryRetentionJob`). It moves to Quartz together with the other jobs once `introduce-quartz-scheduler` is implemented; this change does not wait for it.

### D10: Members changes

- `LegalGuardians.guardiansOf(MemberId minor): List<LegalGuardianContactDto>` with user id, name and e-mail of every guardian (members and non-members); empty for adults. Delegates to `LegalGuardianGroupPort.guardiansOf` and `GuardianContactResolver`.
- `Members.isMinor(MemberId): boolean`, from the member's birth date.
- `SelfRelationshipSource` grants `NOTIFICATIONS_MANAGE_SETTINGS` over the user themself (not to a minor member) and `LegalGuardianGroup.delegatedAuthorities()` includes it (D6). `Authority.NOTIFICATIONS_MANAGE_SETTINGS` itself lives in `common.users`, with its Czech label in the frontend authority labels.

### D11: Title and text rendered from templates when sent or shown

Titles and texts depend on the channel, so they are rendered at the moment of sending (push, e-mail) or showing (feed), with the existing `common.templating.TemplateRenderer` (Thymeleaf). Each type has a directory `templates/notifications/{type key}/` (for example `negative-balance`) with six files:

| File | Used for |
|------|----------|
| `feed-title.txt`, `feed-text.txt` | the feed item |
| `push-title.txt`, `push-text.txt` | the push notification |
| `email-title.txt`, `email-text.html` | the e-mail subject and HTML body |

There is no shared e-mail layout and no fallback between channels; identical texts in two channels are duplicated on purpose.

The template context holds the common attributes (`notificationId`, `type`, `createdAt`, `recipient` and the derived `addressee` with their names, `forGuardian`, `link`) plus the subtype's own attributes (`newBalance`, `accountId`, …). Names are read from members at rendering time, so the current name is always shown. The common part is assembled by one generic `NotificationMessageFactory`; the type's handler adds its own variables and the link (D12).

- **Why:** a new channel (for example Discord) adds a template pair per type and a delivery listener, nothing in the stored data; texts can be fixed without migrating data.
- A test iterates over all registered handlers and fails when any of the six templates is missing, so a new type cannot ship without its texts.
- **Trade-off:** changing a template also changes how older notifications read in the feed. Accepted.

### D12: A type is a domain handler, a mapper and a listener, registered automatically

A notification type is split by who knows what:

- **Domain handler** (`notifications.domain`, e.g. `NegativeBalanceHandler`): implements `NotificationTypeHandler<N>` with the type metadata and owns the business rule deciding when a notification of the type is due (`negative-balance`: previous balance >= 0 and new balance < 0). It is a plain class with no Spring, no HATEOAS and no dependency on the producer's event class; it is registered as a bean by `NotificationsConfiguration` in `notifications.application`.
- **Listener** (`notifications.infrastructure.types`, e.g. `NegativeBalanceListener`, `@PrimaryAdapter`): the only place that knows the producer event. It receives it with `@ApplicationModuleListener`, passes the values to the domain handler and, when the handler returns a notification, calls `NotificationPort.notify`.
- **Mapper** (`notifications.infrastructure.types`, e.g. `NegativeBalanceMapper`, `@Component`): implements `NotificationTypeMapper<N, A>` with everything the adapter layer needs: stored attributes DTO, template variables and link.

`NotificationTypeRegistry` collects all handler and mapper beans at startup, fails the start on a duplicate type key and on a handler without a mapper (or the reverse). It is the single lookup point: `handlerFor(type)` / `all()` (ordered by `displayOrder`) and `mapperFor(type)`. Adding a notification type means: a domain subtype, a handler, a mapper, a listener and six templates. Feed, settings, delivery, persistence and the REST API pick it up through the registry.

```java
// notifications.domain
public interface NotificationTypeHandler<N extends Notification> {
    NotificationType type();                 // key: template directory, stored discriminator, settings row
    String label();                          // "Záporný zůstatek", shown on the settings page
    int displayOrder();                      // row order on the settings page
    ChannelDefaults defaults();              // push and e-mail default
}

// notifications.infrastructure.types
public interface NotificationTypeMapper<N extends Notification, A> {
    NotificationType type();
    Class<A> attributesClass();              // attributes DTO, turned into JSON by the memento (D8)
    A attributesOf(N notification);
    N restore(NotificationData common, A attributes);
    Map<String, Object> templateVariables(N notification);  // the subtype's own template variables
    Optional<Link> link(N notification);     // plain linkTo on the generated *Api
}
```

The per-type business rule is not part of the interface: its shape depends on the producer's data (`NegativeBalanceHandler.onBalanceChanged(member, previous, current, occurredAt)` returns `Optional<NegativeBalanceNotification>`), so each handler declares its own method and its listener calls it.

**Link.** The type's mapper builds the link itself with plain Spring HATEOAS `linkTo(methodOn(<generated *Api>)…)`. `klabisLinkTo` is not used: it adds an authorization check, and delivery runs in a listener with no logged-in user, so it would return nothing. The page the user lands on checks access itself. Outside an HTTP request `linkTo` yields a relative path (`/api/members/{id}/account`; to be confirmed by a test in the implementation). The page path comes from it by the same rule the frontend applies in `toRoutePath`: drop the `/api` prefix. Push opens `/members/{id}/account`, e-mail prefixes the configured base URL, the feed returns the path as `targetPath`.

For `negative-balance` the link is `linkTo(methodOn(FinanceApi.class).getAccount(accountId, null))` for the owner and for the guardians alike: `accountId` is the child's, and guardians may open it through `FINANCE_VIEW` ([#451](https://github.com/zabiny/klabis/issues/451)).

- **Why:** no new URL engine and no change in the modules that own the resources; the generated `*Api` interfaces stay the single source of the paths. A registry of beans instead of an enum means a new type touches no shared code.
- **Consequence:** the notifications adapter layer (the mapper) depends on the owning module's generated `*Api`. `finance.infrastructure.restapi` needs a one-line `@NamedInterface("finance.rest")` (as `members.rest` has) so the Modulith structure test accepts the dependency. This is the only touch in finance's web layer.
- **Alternatives rejected:** a separate listener and message builder per type (two classes always changed together); a link port in each owning module (like `FinanceAccountLinkSupport`), since a new notification would change that module; a link computed by the aggregate or the domain handler (domain layer must not know URLs); a link template part (logic in templates).

## Domain Model

```mermaid
classDiagram
    class Notification {
        <<AggregateRoot, abstract>>
        NotificationId id
        UserId recipient
        NotificationType type
        Instant createdAt
        Instant readAt
        markRead(now)
        isRead()
        addressee() UserId
        isForGuardian()
        copyFor(recipient) Notification
    }
    class NegativeBalanceNotification {
        MemberId accountId
        BigDecimal newBalance
        addressee() UserId
    }
    class NotificationPreferences {
        <<AggregateRoot>>
        UserId id
        Map~NotificationType, ChannelSetting~ overrides
        isEnabled(type, channel, defaults) boolean
        change(type, channel, enabled)
    }
    class ChannelSetting {
        <<ValueObject>>
        Boolean push
        Boolean email
    }
    class NotificationType {
        <<ValueObject>>
        String key
    }
    class ChannelDefaults {
        <<ValueObject>>
        boolean push
        boolean email
    }
    class NotificationTypeHandler {
        <<interface, domain>>
        type() NotificationType
        label() String
        displayOrder() int
        defaults() ChannelDefaults
    }
    class NegativeBalanceHandler {
        <<domain>>
        onBalanceChanged(member, previous, current, occurredAt) Optional
    }
    class NegativeBalanceListener {
        <<adapter>>
        on(MemberAccountBalanceChanged)
    }
    class NotificationTypeMapper {
        <<interface, adapter>>
        type() NotificationType
        attributesClass()
        attributesOf(notification)
        restore(common, attributes)
        templateVariables(notification) Map
        link(notification) Optional~Link~
    }
    class NegativeBalanceMapper {
        <<adapter>>
    }
    class NotificationTypeRegistry {
        <<adapter>>
        handlerFor(type) NotificationTypeHandler
        mapperFor(type) NotificationTypeMapper
        all() List
    }
    class NotificationChannel {
        <<Enumeration>>
        FEED
        PUSH
        EMAIL
    }
    class NotificationCreated {
        <<DomainEvent>>
        UUID eventId
        NotificationId notificationId
        Instant occurredAt
    }
    class MemberAccountBalanceChanged {
        <<DomainEvent, finance>>
        UUID eventId
        MemberId memberId
        BigDecimal previousBalance
        BigDecimal newBalance
        Instant occurredAt
    }
    Notification <|-- NegativeBalanceNotification
    Notification --> NotificationType
    Notification ..> NotificationCreated : registers
    NotificationPreferences --> ChannelSetting
    NotificationPreferences --> NotificationType
    NotificationPreferences ..> ChannelDefaults
    ChannelSetting ..> NotificationChannel
    NotificationTypeHandler <|.. NegativeBalanceHandler
    NotificationTypeMapper <|.. NegativeBalanceMapper
    NotificationTypeRegistry o-- NotificationTypeHandler
    NotificationTypeRegistry o-- NotificationTypeMapper
    NegativeBalanceHandler ..> NegativeBalanceNotification : creates
    NegativeBalanceListener ..> NegativeBalanceHandler : calls
    NegativeBalanceListener ..> MemberAccountBalanceChanged : listens
```

| Element | Module | Status | Description |
|---------|--------|--------|-------------|
| `Notification` | notifications | added | Abstract aggregate root: one notification for one recipient with type and read state; the addressee is set at creation by the subtype (default: the recipient) and stored. A guardian's copy has `recipient` ≠ `addressee()`. No stored title, text or link (D8, D11). |
| `NegativeBalanceNotification` | notifications | added | Subtype for `negative-balance`: `accountId`, `newBalance`; addressee = owner of `accountId`. |
| `NotificationId` | notifications | added | Identity of a notification. |
| `NotificationCreated` | notifications (domain) | added | Registered on creation; consumed by the delivery listeners inside the module. |
| `NotificationPreferences` | notifications | added | A user's changed channel settings; identity is the user's `UserId`. |
| `ChannelSetting` | notifications | added | Push and e-mail values set for one type; an unset value means "use the default". |
| `NotificationType` | notifications | added | Value object with the type key (`negative-balance`): template directory, stored discriminator, settings row. |
| `ChannelDefaults` | notifications | added | A type's default for push and e-mail, declared by its handler. |
| `NotificationTypeHandler` | notifications (domain) | added | Domain knowledge of one type: metadata (type key, label, order, channel defaults) and, in implementations, the rule deciding when a notification is due (D12). |
| `NegativeBalanceHandler` | notifications (domain) | added | Handler of `negative-balance`: label "Záporný zůstatek", push on, e-mail on; creates `NegativeBalanceNotification` when the balance crosses from zero or above to below zero. |
| `NegativeBalanceListener` | notifications (adapter) | added | Listens to `MemberAccountBalanceChanged`, calls the handler and `NotificationPort.notify`. |
| `NotificationTypeMapper` | notifications (adapter) | added | Adapter-side knowledge of one type: attributes DTO, template variables, link (D12). |
| `NegativeBalanceMapper` | notifications (adapter) | added | Mapper of `negative-balance`: `NegativeBalanceAttributes`, template variables, link to the account in `FinanceApi`. |
| `NotificationTypeRegistry` | notifications (adapter) | added | Collects all handler and mapper beans; unique keys, every handler has a mapper; lookup by type and ordered list for the settings page. |
| `NotificationChannel` | notifications | added | `FEED`, `PUSH`, `EMAIL`: selects the templates. Settings apply only to `PUSH` and `EMAIL`; the feed always receives everything. |
| `MemberAccountBalanceChanged` | finance (public) | added | Published by `MemberAccount` on every balance change. |
| `MemberAccount` | finance | changed | Registers `MemberAccountBalanceChanged` in deposit, charge, registration charge and reversal. |
| `Authority.NOTIFICATIONS_MANAGE_SETTINGS` | common.users | added | "May change this member's notification settings": self-granted (not to a minor member) and delegated by legal guardian groups (D6). |
| `LegalGuardianContactDto` | members (public) | added | Guardian contact for other modules. |
| `NotificationDevice`, `PushNotifications`, `PushMessage` | notifications | unchanged | Push delivery reused by the push listener. |

## REST API

Existing device endpoints are unchanged. All endpoints resolve the feed through the acting user; the settings update authorises by target (D6). Types and labels come from the handler registry (D12), so a new type needs no API change.

| Method & path | operationId | Authorization | Purpose |
|---------------|-------------|---------------|---------|
| `GET /api/notifications` | `getNotificationSettings` (changed) | authenticated | Settings tab: VAPID key, devices, own preferences, children's preferences |
| `PUT /api/notifications/preferences/{memberId}` | `updateNotificationPreferences` (new) | `x-klabis-authority: [NOTIFICATIONS_MANAGE_SETTINGS]`, `memberId` is `x-klabis-target-id: MEMBER` | Change the preferences of the given member (own, or a child's). `memberId` is the user's id, so it also works for a non-member guardian's own settings. A minor, an unrelated user and an administrator get 403. |
| `GET /api/notifications/feed?page&size` | `getNotificationFeed` (new) | authenticated | Paged feed, newest first, default size 20 |
| `GET /api/notifications/feed/unread-count` | `getUnreadNotificationCount` (new) | authenticated | Number for the bell |
| `POST /api/notifications/feed/{notificationId}/read` | `markNotificationRead` (new) | authenticated, own notification | Mark one read; idempotent; 404 for another user's notification |
| `POST /api/notifications/feed/read-all` | `markAllNotificationsRead` (new) | authenticated | Mark all of the user's notifications read |

**`NotificationSettings`** (changed):

```json
{
  "vapidPublicKey": "BP...",            // null when push is not configured
  "pushAvailable": true,
  "managedByGuardians": false,          // true for a minor: preferences are read-only
  "preferences": [
    { "type": "negative-balance", "label": "Záporný zůstatek", "push": true, "email": true }
  ],
  "devices": [ { "id": "…", "description": "Chrome, Android", "enabledAt": "…", "endpoint": "…" } ],
  "minors": [                           // entity items, empty when the user manages no child
    { "memberId": "…", "firstName": "Jan", "lastName": "Novák",
      "preferences": [ { "type": "negative-balance", "label": "Záporný zůstatek", "push": false, "email": true } ],
      "_templates": { "updateNotificationPreferences": "PUT …/preferences/{child id}" } }
  ],
  "_links": { "self": "…", "notificationFeed": "…" },
  "_templates": {
    "updateNotificationPreferences": "PUT …/preferences/{own id} (absent for a minor)",
    "registerNotificationDevice": "… (absent when push is not configured)",
    "sendTestNotification": "… (only with at least one device)"
  }
}
```

**Preferences request body:** `{ "preferences": [ { "type": "negative-balance", "push": false, "email": true } ] }`. Types without a registered handler are rejected with 400. `type` is a plain string in the spec, not an enum, so a new type changes no spec.

**`NotificationFeed`** (paged collection): `_embedded.notifications[]` of `{ id, type, title, text, createdAt, read, targetPath }`, with `title` and `text` rendered from the `feed-*` templates and `targetPath` from the type's handler (D12) when the page is read; each item has template `markNotificationRead` while unread. Collection links `self`, paging links, `notificationSettings`; template `markAllNotificationsRead` while any notification is unread.

**`UnreadNotificationCount`**: `{ "unreadCount": 3 }` with `self`.

**Root links:** `notificationFeed` (no menu section, used by the bell) for every authenticated user; `settings` (section `main`, label "Nastavení") pointing at `getNotificationSettings`, now always present. The current `notifications` root link (and the home-page panel it drives) is removed.

## Frontend

- `Layout`: bell button in the header with the unread count (TanStack Query, refetch on window focus and route change, "99+" above 99). Shown when the root carries `notificationFeed`.
- `/notifications`: new feed page (replaces `NotificationSettingsPage` on that route). Click → `markNotificationRead` then navigate to `targetPath`; "Označit vše jako přečtené" from the template; link to settings.
- `/settings/notifications`: "Nastavení" page with tabs (same tab pattern as the synchronisation overview); "Nastavení notifikací" tab hosts the moved device UI (hidden without `pushAvailable`), the own preferences table (read-only with a note when `managedByGuardians`) and a section per minor.
- Menu: "Nastavení" in the desktop main section; excluded from the mobile bottom navigation.
- `HomePage`: the "Notifikace" panel is removed.
- Test notification `targetPath` changes to `/settings/notifications`.

## Texts

`negative-balance` templates (`templates/notifications/negative-balance/`), the same for the addressee and for guardians; they always name the addressee:

| File | Content |
|------|---------|
| `feed-title.txt`, `push-title.txt`, `email-title.txt` | Záporný zůstatek: {addressee name} |
| `feed-text.txt` | Zůstatek na účtu {addressee name} je {newBalance} Kč. |
| `push-text.txt` | Zůstatek na účtu {addressee name} je záporný. (no amount) |
| `email-text.html` | Zůstatek na účtu {addressee name} je {newBalance} Kč, with a link to {link} |

## Glossary

| Term | Meaning |
|------|---------|
| Notification | One message for one recipient, shown in their feed and possibly sent by push or e-mail. |
| Feed ("Notifikace") | The list of a user's notifications in the app, opened from the bell. |
| Recipient | The user whose feed holds the notification. |
| Addressee | The user the notification is for and whose settings decide the channels. Set at creation by the subtype from its source (default: the recipient) and stored; equals the recipient, except for a guardian's copy of a minor's notification. |
| Notification subtype | The aggregate class for one notification type, carrying the attributes its templates and link need (first: `NegativeBalanceNotification`). |
| Notification type | A kind of notification with its own subtype, handler, templates, addressee rule and default channels, identified by a key (first: `negative-balance`). |
| Notification type handler | The domain bean that makes a type known to the module: label, defaults and the rule deciding when a notification is due. Its mapper holds stored attributes, template variables and link; its listener receives the producer event. |
| Channel | Where a notification is shown or sent: feed, push or e-mail. Users choose push and e-mail; the feed always receives everything. |
| Template context | The values a template can use: common notification attributes plus the subtype's own. |
| Notification preferences | A user's per-type channel choices; unset choices use the type's defaults. |
| `NOTIFICATIONS:MANAGE_SETTINGS` | Authority to change a member's notification settings; held over oneself (not by a minor member) and by guardians over their minor children. |

## Risks / Trade-offs

- [Yearly fee run creates many notifications and e-mails at once] → Expected and approved (step 2 discussion, point 5). Delivery runs in asynchronous listeners; at 300 members the SMTP load is small.
- [Push or e-mail fails and is never retried] → Accepted; the feed always has the notification. Revisit with the digest.
- [The producer event publication is redelivered after a crash between handling and completion] → The type listener runs again and the notification is stored and delivered twice. Accepted as a rare at-least-once duplicate; a dedup on the producer `eventId` can be added if it is ever observed.
- [Unread count is stale until navigation or focus] → Acceptable for the club's usage; push covers urgency.
- [A new type ships without templates or with a duplicate key] → The registry refuses a duplicate key at startup and a test checks all six templates of every registered handler.
- [Stored notifications of a type whose handler was removed] → Feed and delivery skip them; retention deletes them within 90 days.
- [Two specs for one module (`push-notifications`, `notifications`)] → Merge as a docs follow-up after archive.

## Migration Plan

- DDL for `notifications` (common columns, `type`, `attributes` TEXT) and `notification_preferences` tables goes into `V001__initial_schema.sql` (project rule, no production data to migrate).
- Deploy as one release; no feature flag. Rollback = previous image (tables are additive).
