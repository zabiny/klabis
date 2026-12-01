# Adding a Notification Type

A notification type is a domain subtype, a domain handler, an adapter mapper, a listener of the producer's event and six templates. Feed, settings page, delivery, persistence and REST pick it up through `NotificationTypeRegistry`: no shared code to touch, no schema change. Design: ADR-014.

The examples use a made-up type `training-cancelled` (a member's training was cancelled).

## What to create

| Class | Package | Role |
|---|---|---|
| `TrainingCancelledNotification extends Notification` | `notifications.domain` | data for texts and link |
| `TrainingCancelledHandler implements NotificationTypeHandler<…>` | `notifications.domain` | metadata + rule "when is it due" |
| `TrainingCancelledMapper implements NotificationTypeMapper<…, A>` | `notifications.infrastructure.types` | persistence, template variables, link |
| `TrainingCancelledListener` | `notifications.infrastructure.types` | producer event → handler → `NotificationPort` |
| six templates | `resources/templates/notifications/training-cancelled/` | channel texts |

## What to update

- `NotificationsConfiguration` (`notifications.application`): a `@Bean` method for the handler.
- The producing module: publishes its event from its root package (see `domain-events.md`) and knows nothing about notifications.
- The module the link points to: its `infrastructure.restapi` needs `package-info.java` with `@NamedInterface("<module>.rest")`, otherwise `ModuleStructureVerificationTest` fails.

## Domain subtype

Carries what the texts and the link need, nothing rendered; no Spring, JSON or URLs.

- `public static final NotificationType TYPE = new NotificationType("training-cancelled")`.
- A creating constructor taking recipient, time and own attributes; it calls `super(recipient, addressee, occurredAt)`, where the addressee (whom it is about) is derived from the attributes or equals the recipient.
- A restoring constructor taking `NotificationData` plus own attributes.
- `copyWith(NewNotificationData)`: copies own attributes onto new common data — the hook behind guardian copies.

## Domain handler

Plain public class, no Spring or producer event types. Implements `type()`, `label()` (Czech name on the settings page), `displayOrder()` and `defaults()` (`ChannelDefaults(push, email)`), and holds the rule as a method over plain values returning `Optional<TrainingCancelledNotification>`.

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

`@Component`, package-protected. The registry fails the start when a handler lacks a mapper (or the reverse) or a `type()` repeats.

- `attributesClass()` / `attributesOf(n)` / `restore(common, attributes)`: an attributes record of plain types (no domain ids) stored as JSON.
- `templateVariables(n)`: the subtype's own template variables.
- `link(n)`: plain Spring HATEOAS `linkTo`, never `klabisLinkTo` — delivery runs without a logged-in user, so `klabisLinkTo` would drop the link. The target page checks access itself.

Other code never calls handlers or mappers directly; it asks `NotificationTypeRegistry`.

## Templates

Six files rendered by Thymeleaf; no fallback between channels, so duplicate identical texts on purpose:
`feed-title.txt`, `feed-text.txt`, `push-title.txt`, `push-text.txt`, `email-title.txt`, `email-text.html`.

Text files use `[(${...})]`, the HTML body `th:text` / `th:href`. Variables: `notificationId`, `type`, `createdAt`, `recipient`, `addressee` (both with `.name`), `forGuardian`, `link`, plus the mapper's `templateVariables`.

**Push text carries no sensitive data** (amounts, health, details): it shows on a locked screen and may reach a guardian's device. Say only that something happened; details belong in the feed and e-mail.
