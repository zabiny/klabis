package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.Notification.NotificationData;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.RegistrationByOthersNotification;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
class RegistrationsByOthersMapper implements
        NotificationTypeMapper<RegistrationByOthersNotification, RegistrationsByOthersMapper.RegistrationByOthersAttributes> {

    private static final String UNKNOWN_ACTOR = "Uživatel";

    public record RegistrationByOthersAttributes(RegistrationByOthersNotification.Change change, UUID event,
                                                 String eventName, UUID actor, @Nullable String reason) {
    }

    private final Members members;
    private final LegalGuardians legalGuardians;

    RegistrationsByOthersMapper(Members members, LegalGuardians legalGuardians) {
        this.members = members;
        this.legalGuardians = legalGuardians;
    }

    @Override
    public NotificationType type() {
        return RegistrationByOthersNotification.TYPE;
    }

    @Override
    public Class<RegistrationByOthersAttributes> attributesClass() {
        return RegistrationByOthersAttributes.class;
    }

    @Override
    public RegistrationByOthersAttributes attributesOf(RegistrationByOthersNotification notification) {
        return new RegistrationByOthersAttributes(notification.getChange(), notification.getEvent(),
                notification.getEventName(), notification.getActor().uuid(), notification.getReason());
    }

    @Override
    public RegistrationByOthersNotification restore(NotificationData common,
                                                    RegistrationByOthersAttributes attributes) {
        return new RegistrationByOthersNotification(common, attributes.change(), attributes.event(),
                attributes.eventName(), new UserId(attributes.actor()), attributes.reason());
    }

    @Override
    public Map<String, Object> templateVariables(RegistrationByOthersNotification notification) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("change", notification.getChange().name());
        variables.put("eventName", notification.getEventName());
        variables.put("actorName", actorName(notification.getActor()));
        variables.put("reason", notification.getReason());
        return variables;
    }

    private String actorName(UserId actor) {
        return members.findById(MemberId.fromUserId(actor))
                .map(m -> m.firstName() + " " + m.lastName())
                .or(() -> legalGuardians.findById(actor).map(g -> g.firstName() + " " + g.lastName()))
                .orElse(UNKNOWN_ACTOR);
    }
}
