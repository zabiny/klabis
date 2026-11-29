package com.klabis.notifications.infrastructure.rendering;

import com.klabis.common.templating.Template;
import com.klabis.common.templating.TemplateRenderer;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationType;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Component
public class NotificationRenderer {

    private static final String TEMPLATES_ROOT = "templates/notifications/";

    private final NotificationMessageFactory messageFactory;
    private final TemplateRenderer templateRenderer;

    NotificationRenderer(NotificationMessageFactory messageFactory, TemplateRenderer templateRenderer) {
        this.messageFactory = messageFactory;
        this.templateRenderer = templateRenderer;
    }

    public RenderedNotification render(Notification notification, NotificationChannel channel) {
        return render(notification, channel, "");
    }

    public RenderedNotification render(Notification notification, NotificationChannel channel, String linkPrefix) {
        Map<String, Object> context = messageFactory.templateContext(notification, linkPrefix);
        NotificationType type = notification.getType();
        String title = templateRenderer.render(new Template(resource(type, channel, Part.TITLE), context));
        String text = templateRenderer.render(new Template(resource(type, channel, Part.TEXT), context));
        return new RenderedNotification(title.strip(), text.strip());
    }

    public static List<String> missingTemplates(NotificationType type) {
        return Arrays.stream(NotificationChannel.values())
                .flatMap(channel -> Arrays.stream(Part.values()).map(part -> path(type, channel, part)))
                .filter(path -> !new ClassPathResource(path).exists())
                .toList();
    }

    private static Resource resource(NotificationType type, NotificationChannel channel, Part part) {
        return new ClassPathResource(path(type, channel, part));
    }

    private static String path(NotificationType type, NotificationChannel channel, Part part) {
        return TEMPLATES_ROOT + type.key() + "/" + channel.templatePrefix() + "-" + part.name().toLowerCase()
               + extension(channel, part);
    }

    private static String extension(NotificationChannel channel, Part part) {
        return channel == NotificationChannel.EMAIL && part == Part.TEXT ? ".html" : ".txt";
    }

    private enum Part {TITLE, TEXT}
}
