package com.klabis.notifications.infrastructure.rendering;

import org.jspecify.annotations.Nullable;

public record RenderedNotification(String title, String text, @Nullable String targetPath) {
}
