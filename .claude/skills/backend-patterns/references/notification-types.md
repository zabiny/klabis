# Adding a Notification Type

A notification type is a domain subtype, a domain handler, an application mapper, a link builder, a listener of the producer's event and six templates. Feed, settings page, delivery, persistence and REST pick it up through `NotificationTypes` (handlers) and `NotificationTypeRegistry` (mappers): no shared code to touch, no schema change. Design: ADR-014.

Settings and the feed filter work per `NotificationCategory` (enum in `notifications.domain`: label, order, `ChannelDefaults`). A new type picks an existing category; a new category is a change of that shared enum.

The examples use a made-up type `training-cancelled` (a member's training was cancelled).

## What to create

| Class | Package | Role |
|---|---|---|
| `TrainingCancelledNotification extends Notification` | `notifications.domain` | data for texts and link |
| `TrainingCancelledHandler implements NotificationTypeHandler<…>` | `notifications.domain` | type, category + rule "when is it due" |
| `TrainingCancelledMapper implements NotificationTypeMapper<…, A>` | `notifications.application` | persistence, template variables (resolved names) |
| `TrainingCancelledLinkBuilder implements NotificationLinkBuilder<…>` | `notifications.infrastructure.rendering` | page the notification links to |
| `TrainingCancelledListener` | `notifications.infrastructure.types` | producer event → handler → `NotificationPort` |
| six templates | `resources/templates/notifications/training-cancelled/` | channel texts |

## What to update

- `NotificationsConfiguration` (`notifications.application`): a `@Bean` method for the handler.
- The producing module: publishes its event from its root package (see `domain-events.md`) and knows nothing about notifications.
- `NotificationLinkPathsTest` (test, `infrastructure.rendering`): pin the link builder's path against the owning module's generated `*Api.PATH_*` constant.

## Domain subtype

Carries what the texts and the link need, nothing rendered; no Spring, JSON or URLs.

- `public static final NotificationType TYPE = new NotificationType("training-cancelled")`.
- A creating constructor taking recipient, time and own attributes; it calls `super(recipient, addressee, occurredAt)`, where the addressee (whom it is about) is derived from the attributes or equals the recipient.
- A restoring constructor taking `NotificationData` plus own attributes.
- `copyWith(NewNotificationData)`: copies own attributes onto new common data — the hook behind guardian copies.

## Domain handler

Plain public class, no Spring or producer event types. Implements `type()` and `category()` (required: `NotificationTypes` fails the start without it), and holds the rule as a method over plain values returning `Optional<TrainingCancelledNotification>`.

Pass the addressee as recipient; `NotificationService` adds guardian copies for a minor. Other recipients (trainers, managers) get one notification each.

## Listener

`@PrimaryAdapter @Component`, package-protected; the only class that knows the producer event.

```java
@ApplicationModuleListener
void on(TrainingCancelled event) {
    handler.onTrainingCancelled(event.memberId(), event.trainingId(), event.occurredAt())
            .ifPresent(notificationPort::notify);
}
```

## Mapper

`@Component`, package-protected, in `notifications.application`. The registry fails the start when a handler lacks a mapper (or the reverse) or a `type()` repeats.

- `type()` and `attributesClass()` / `attributesOf(n)` / `restore(common, attributes)`: an attributes record of plain types (no domain ids) stored as JSON.
- `templateVariables(n)`: the subtype's own template variables, with names resolved through `Members` / `LegalGuardians`.
- No `link()`: the mapper does not know URLs.

## Link builder

`public @Component` implementing `NotificationLinkBuilder<N>` in `notifications.infrastructure.rendering` (`type()` and `Optional<Link> link(n)`). It returns `Link.of("/api/...")` as a plain string: no `*Api`, no `methodOn`, no `linkTo` — a secondary adapter must not reference primary adapters, and delivery runs without a logged-in user. The target page checks access itself.

`NotificationLinkPathsTest` pins each path against the generated `*Api.PATH_*` constants, so a changed API path fails the test instead of silently breaking links. `NotificationMessageFactory` fails the start when a type has no link builder.

## Lookup and rendering

Other code never calls handlers or mappers directly: handlers are looked up through `NotificationTypes`, mappers through `NotificationTypeRegistry`. Rendering goes through the application `NotificationRendering`, which builds the variables and passes them to the `@SecondaryPort` `NotificationTemplateRendering` (adapter `NotificationRenderer`). The e-mail link prefix (`klabis.notifications.base-url`) is applied by `NotificationRenderer`, not by callers or link builders.

## Templates

Six files rendered by Thymeleaf; no fallback between channels, so duplicate identical texts on purpose:
`feed-title.txt`, `feed-text.txt`, `push-title.txt`, `push-text.txt`, `email-title.txt`, `email-text.html`.

Text files use `[(${...})]`, the HTML body `th:text` / `th:href`. Variables: `notificationId`, `type`, `createdAt`, `recipient`, `addressee` (both with `.name`), `forGuardian`, `link`, plus the mapper's `templateVariables`; `link` is the path (absolute with the base URL in e-mail).

**Push text carries no sensitive data** (amounts, health, details): it shows on a locked screen and may reach a guardian's device. Say only that something happened; details belong in the feed and e-mail.
