package com.klabis.notifications.infrastructure.rendering;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.infrastructure.types.NotificationTypeHandler;
import com.klabis.notifications.infrastructure.types.NotificationTypeRegistry;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class NotificationMessageFactory {

    public static final String TARGET_PATH = "targetPath";
    private static final String API_PREFIX = "/api";

    private final NotificationTypeRegistry registry;
    private final Members members;

    NotificationMessageFactory(NotificationTypeRegistry registry, Members members) {
        this.registry = registry;
        this.members = members;
    }

    public Map<String, Object> templateContext(Notification notification, String linkPrefix) {
        NotificationTypeHandler<Notification, Object> handler = registry.handlerFor(notification);
        UserId recipient = notification.getRecipient();
        UserId addressee = notification.addressee();
        Map<MemberId, MemberDto> names = members.findByIds(
                List.of(MemberId.fromUserId(recipient), MemberId.fromUserId(addressee)));

        Map<String, Object> context = new HashMap<>(handler.templateVariables(notification));
        context.put("notificationId", notification.getId().value());
        context.put("type", notification.getType().key());
        context.put("createdAt", notification.getOccurredAt());
        context.put("recipient", person(recipient, names));
        context.put("addressee", person(addressee, names));
        context.put("forGuardian", notification.isForGuardian());
        String targetPath = targetPath(notification).orElse(null);
        context.put(TARGET_PATH, targetPath);
        context.put("link", targetPath != null ? linkPrefix + targetPath : null);
        return context;
    }

    /**
     * The page the notification refers to: the handler's API link without the {@code /api} prefix, the same
     * rule the frontend applies when it turns an API link into a route.
     */
    public Optional<String> targetPath(Notification notification) {
        return registry.handlerFor(notification).link(notification)
                .map(Link::getHref)
                .map(href -> URI.create(href).getPath())
                .map(path -> path.startsWith(API_PREFIX) ? path.substring(API_PREFIX.length()) : path);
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
