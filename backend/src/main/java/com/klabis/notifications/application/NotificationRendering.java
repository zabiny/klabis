package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationType;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Prepares the template variables of a notification (type variables, recipient and addressee names) and has the
 * template adapter render it.
 */
@Component
class NotificationRendering {

    private final NotificationTypeRegistry registry;
    private final Members members;
    private final NotificationTemplateRendering templates;

    NotificationRendering(NotificationTypeRegistry registry, Members members, NotificationTemplateRendering templates) {
        this.registry = registry;
        this.members = members;
        this.templates = templates;
    }

    RenderedNotification render(Notification notification, NotificationChannel channel) {
        return templates.render(notification, channel, variablesOf(notification));
    }

    String renderTitle(Notification notification, NotificationChannel channel) {
        return templates.renderTitle(notification, channel, variablesOf(notification));
    }

    String renderText(Notification notification, NotificationChannel channel) {
        return templates.renderText(notification, channel, variablesOf(notification));
    }

    String emailTextTemplate(NotificationType type) {
        return templates.emailTextTemplate(type);
    }

    Map<String, Object> variablesOf(Notification notification) {
        NotificationTypeMapper<Notification, Object> mapper = registry.mapperFor(notification);
        UserId recipient = notification.getRecipient();
        UserId addressee = notification.addressee();
        Map<MemberId, MemberDto> names = members.findByIds(
                List.of(MemberId.fromUserId(recipient), MemberId.fromUserId(addressee)));

        Map<String, Object> variables = new HashMap<>(mapper.templateVariables(notification));
        variables.put("notificationId", notification.getId().value());
        variables.put("type", notification.getType().key());
        variables.put("createdAt", notification.getOccurredAt());
        variables.put("recipient", person(recipient, names));
        variables.put("addressee", person(addressee, names));
        variables.put("forGuardian", notification.isForGuardian());
        return variables;
    }

    private static Map<String, Object> person(UserId userId, Map<MemberId, MemberDto> names) {
        MemberDto member = names.get(MemberId.fromUserId(userId));
        Map<String, Object> person = new LinkedHashMap<>();
        person.put("id", userId.uuid());
        person.put("firstName", member != null ? member.firstName() : "");
        person.put("lastName", member != null ? member.lastName() : "");
        person.put("name", member != null ? member.firstName() + " " + member.lastName() : "");
        return person;
    }
}
