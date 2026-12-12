package com.klabis.notifications.infrastructure.rendering;

import com.klabis.common.templating.Template;
import com.klabis.common.templating.TemplateRenderer;
import com.klabis.notifications.application.NotificationRendering;
import com.klabis.notifications.application.RenderedNotification;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationType;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class NotificationRenderer implements NotificationRendering {

    private static final String TEMPLATES_ROOT = "templates/notifications/";

    private final NotificationMessageFactory messageFactory;
    private final TemplateRenderer templateRenderer;
    private final Map<String, Resource> templates = new ConcurrentHashMap<>();

    NotificationRenderer(NotificationMessageFactory messageFactory, TemplateRenderer templateRenderer) {
        this.messageFactory = messageFactory;
        this.templateRenderer = templateRenderer;
    }

    @Override
    public RenderedNotification render(Notification notification, NotificationChannel channel, String linkPrefix) {
        Map<String, Object> context = messageFactory.templateContext(notification, linkPrefix);
        NotificationType type = notification.getType();
        String title = templateRenderer.render(new Template(template(type, channel, Part.TITLE), context));
        String text = templateRenderer.render(new Template(template(type, channel, Part.TEXT), context));
        return new RenderedNotification(title.strip(), text.strip(),
                (String) context.get(NotificationMessageFactory.TARGET_PATH));
    }

    public static List<String> missingTemplates(NotificationType type) {
        return Arrays.stream(NotificationChannel.values())
                .flatMap(channel -> Arrays.stream(Part.values()).map(part -> path(type, channel, part)))
                .filter(path -> !new ClassPathResource(path).exists())
                .toList();
    }

    private Resource template(NotificationType type, NotificationChannel channel, Part part) {
        return templates.computeIfAbsent(path(type, channel, part), NotificationRenderer::load);
    }

    private static Resource load(String path) {
        ClassPathResource classpath = new ClassPathResource(path);
        try {
            return new ByteArrayResource(classpath.getContentAsByteArray()) {
                @Override
                public String getFilename() {
                    return classpath.getFilename();
                }
            };
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read notification template " + path, e);
        }
    }

    private static String path(NotificationType type, NotificationChannel channel, Part part) {
        return TEMPLATES_ROOT + type.key() + "/" + channel.name().toLowerCase() + "-" + part.name().toLowerCase()
               + extension(channel, part);
    }

    private static String extension(NotificationChannel channel, Part part) {
        return channel == NotificationChannel.EMAIL && part == Part.TEXT ? ".html" : ".txt";
    }

    private enum Part {TITLE, TEXT}
}
