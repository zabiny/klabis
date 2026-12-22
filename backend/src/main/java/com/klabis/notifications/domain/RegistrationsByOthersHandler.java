package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.klabis.notifications.domain.RegistrationByOthersNotification.Change;

public class RegistrationsByOthersHandler implements NotificationTypeHandler<RegistrationByOthersNotification> {

    /**
     * @param actor      null when the system acted (synchronisation); nobody is told then
     * @param actorWards members the actor guards as a legal guardian
     */
    public Optional<RegistrationByOthersNotification> onRegistered(MemberId member, @Nullable UserId actor,
                                                                   Set<MemberId> actorWards, UUID event,
                                                                   String eventName, Instant occurredAt) {
        return notification(Change.REGISTERED, member, actor, actorWards, event, eventName, null, occurredAt);
    }

    public Optional<RegistrationByOthersNotification> onUnregistered(MemberId member, @Nullable UserId actor,
                                                                     Set<MemberId> actorWards, UUID event,
                                                                     String eventName, @Nullable String reason,
                                                                     Instant occurredAt) {
        return notification(Change.UNREGISTERED, member, actor, actorWards, event, eventName, reason, occurredAt);
    }

    private static Optional<RegistrationByOthersNotification> notification(Change change, MemberId member,
                                                                           @Nullable UserId actor,
                                                                           Set<MemberId> actorWards, UUID event,
                                                                           String eventName, @Nullable String reason,
                                                                           Instant occurredAt) {
        if (actor == null || MemberId.fromUserId(actor).equals(member) || actorWards.contains(member)) {
            return Optional.empty();
        }
        String shownReason = reason == null || reason.isBlank() ? null : reason;
        return Optional.of(new RegistrationByOthersNotification(member.toUserId(), occurredAt, change, event,
                eventName, actor, shownReason));
    }

    @Override
    public NotificationType type() {
        return RegistrationByOthersNotification.TYPE;
    }

    @Override
    public String label() {
        return "Přihlášky někým jiným";
    }

    @Override
    public int displayOrder() {
        return 50;
    }

    @Override
    public NotificationCategory category() {
        return NotificationCategory.REGISTRATIONS;
    }
}
