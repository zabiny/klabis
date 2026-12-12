package com.klabis.notifications.application;

import org.jspecify.annotations.Nullable;

public record RenderedNotification(String title, String text, @Nullable String targetPath) {
}
