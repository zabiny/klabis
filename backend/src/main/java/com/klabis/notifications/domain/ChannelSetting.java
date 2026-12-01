package com.klabis.notifications.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

@ValueObject
public record ChannelSetting(@Nullable Boolean push, @Nullable Boolean email) {

    static final ChannelSetting UNSET = new ChannelSetting(null, null);

    @Nullable Boolean valueFor(NotificationChannel channel) {
        return switch (channel) {
            case PUSH -> push;
            case EMAIL -> email;
            case FEED -> throw new IllegalArgumentException("The feed is not configurable");
        };
    }
}
