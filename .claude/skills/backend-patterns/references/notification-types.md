# Adding a Notification Type

A notification type is a domain subtype of `Notification`, a domain handler, an adapter mapper, a producer-event listener and six templates. Feed, settings page, delivery, persistence and REST pick it up through `NotificationTypeRegistry`; no shared code and no schema change. Design: ADR-014. Worked example: `NegativeBalanceNotification`, `NegativeBalanceHandler`, `NegativeBalanceMapper`, `NegativeBalanceListener`, `templates/notifications/negative-balance/`.

## 1. Domain subtype (`notifications.domain`)

Carries what the texts and the link need, nothing rendered. The type key is a constant; the addressee (whom the notification is about) is supplied at creation, so the subtype derives it from its attributes (the owner of `accountId`) or passes the recipient.

```java
public class NegativeBalanceNotification extends Notification {
    public static final NotificationType TYPE = new NotificationType("negative-balance");

    public NegativeBalanceNotification(UserId recipient, Instant occurredAt, MemberId accountId, BigDecimal newBalance) {
        super(recipient, accountId.toUserId(), occurredAt);   // recipient, addressee, occurredAt
        ...
    }
    public NegativeBalanceNotification(NotificationData data, MemberId accountId, BigDecimal newBalance) { super(data); ... } // restore
    @Override protected NegativeBalanceNotification copyWith(NewNotificationData common) { ... }  // guardian copy: new common data, same attributes
}
```

- `copyWith` is the hook behind `copyFor(guardian)`: copy every own attribute, take recipient/addressee/time from `common`. A guardian's copy keeps the minor as addressee.
- Use `super(recipient, occurredAt)` (addressee = recipient) when nothing else is the subject.
- No Spring, JSON or URLs in the subtype.

## 2. Domain handler (`notifications.domain`)

Plain class implementing `NotificationTypeHandler<N>`: no Spring, no HATEOAS, no producer event class. It holds the type metadata and the business rule deciding when a notification is due. Public, because it is registered by `NotificationsConfiguration` (`notifications.application`), which adds a `@Bean` method for it; `NotificationTypeRegistry` collects all `NotificationTypeHandler` beans.

| Method | Meaning |
|---|---|
| `type()` | key: template directory, stored discriminator, settings row |
| `label()` | Czech name on the settings page |
| `displayOrder()` | row order on the settings page |
| `defaults()` | `ChannelDefaults(push, email)`, same for adults and minors |

The per-type rule is a method of the handler itself, taking plain values, not the producer's event:

```java
public Optional<NegativeBalanceNotification> onBalanceChanged(MemberId member, BigDecimal previous,
                                                              BigDecimal current, Instant occurredAt) {
    if (previous.signum() >= 0 && current.signum() < 0) {
        return Optional.of(new NegativeBalanceNotification(member.toUserId(), occurredAt, member, current));
    }
    return Optional.empty();
}
```

Recipients: pass the addressee as recipient; `NotificationService` adds guardian copies when the addressee is a minor. For other recipients (managers, trainers) create one notification per recipient.

## 2a. Listener (`notifications.infrastructure.types`)

`@PrimaryAdapter @Component`, package-protected. The only class that knows the producer event: receives it, calls the domain handler, passes a present result to `NotificationPort.notify`. The producing module publishes the event (see `domain-events.md`); it knows nothing about notifications.

```java
@ApplicationModuleListener
void on(MemberAccountBalanceChanged event) {
    handler.onBalanceChanged(event.memberId(), event.previousBalance(), event.newBalance(), event.occurredAt())
            .ifPresent(notificationPort::notify);
}
```

## 2b. Mapper (`notifications.infrastructure.types`)

`@Component`, package-protected, implements `NotificationTypeMapper<N, A>`. Adapter knowledge of the type; the registry fails the start when a handler has no mapper or the reverse, and on a duplicate `type()`.

| Method | Meaning |
|---|---|
| `type()` | same key as the handler |
| `attributesClass()` / `attributesOf(n)` | attributes record the memento stores as JSON (`NegativeBalanceAttributes(UUID accountId, BigDecimal newBalance)`); use plain types, not domain ids |
| `restore(common, attributes)` | rebuilds the subtype from the stored common data and attributes |
| `templateVariables(n)` | the subtype's own template variables (`accountId`, `newBalance`) |
| `link(n)` | where the notification leads |

**Link:** plain Spring HATEOAS `linkTo`, not `klabisLinkTo` — delivery runs in a listener with no logged-in user, and `klabisLinkTo` checks authorization and would return nothing. The page the user lands on checks access itself.

```java
return Optional.of(linkTo(methodOn(FinanceApi.class).getAccount(notification.getAccountId().uuid(), null)).withSelfRel());
```

Callers (controller, message factory, delivery policy, repository adapter) never use handlers or mappers directly: they ask `NotificationTypeRegistry` (`handlerFor`, `all`, `mapperFor`).

## 3. Named interface of the owning module

The mapper depends on the owning module's generated `*Api`, so that module's `infrastructure.restapi` package needs a `package-info.java` with `@NamedInterface("<module>.rest")` (`finance.rest`, `members.rest`); otherwise `ModuleStructureVerificationTest` fails. The producer's event must be in its module root package.

## 4. Six templates

`src/main/resources/templates/notifications/{type key}/`, rendered by Thymeleaf when sent or shown. No fallback between channels; duplicate identical texts on purpose.

| File | Used for |
|---|---|
| `feed-title.txt`, `feed-text.txt` | feed item |
| `push-title.txt`, `push-text.txt` | push |
| `email-title.txt`, `email-text.html` | e-mail subject and HTML body |

Text files use `[(${...})]` inlining; the HTML body uses `th:text` / `th:href`.

Context variables: `notificationId`, `type`, `createdAt`, `recipient`, `addressee` (both with `.name`, read from members at render time), `forGuardian`, `link`, plus whatever the mapper's `templateVariables` returns.

**Push text must not contain sensitive data** (amounts, balances, details): it shows on a locked screen and may reach a guardian's device. Say that something happened (`Zůstatek na účtu Jan Novák je záporný.`); the amount belongs in the feed and e-mail.

## 5. Tests

- `NotificationTemplatesTest` (`KlabisModuleTest`) asserts every registered handler has all six templates — a type without them fails the build; nothing to add.
- Render test per type like `NegativeBalanceTemplatesTest`: import the mapper, the domain handler bean, `NotificationTypeRegistry`, `NotificationMessageFactory`, `NotificationRenderer`, a `ThymeleafTemplateRenderer`; mock `Members`; assert each channel's output for the owner and for a guardian copy.
- Domain handler test like `NegativeBalanceHandlerTest` (plain unit test): the rule's trigger conditions, metadata.
- Mapper test like `NegativeBalanceMapperTest`: attributes round trip (`attributesOf` then `restore`), template variables, link.
- Listener test like `NegativeBalanceListenerTest`: event handed to the handler, result handed to a mocked `NotificationPort`.
- Subtype unit test: addressee is set, `copyFor` keeps attributes and addressee.
