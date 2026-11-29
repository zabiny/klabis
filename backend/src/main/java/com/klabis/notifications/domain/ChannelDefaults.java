package com.klabis.notifications.domain;

import org.jmolecules.ddd.annotation.ValueObject;

@ValueObject
public record ChannelDefaults(boolean push, boolean email) {
}
