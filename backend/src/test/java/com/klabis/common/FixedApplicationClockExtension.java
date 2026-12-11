package com.klabis.common;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.platform.commons.support.AnnotationSupport;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

public class FixedApplicationClockExtension implements BeforeEachCallback, AfterEachCallback {

    @Override
    public void beforeEach(ExtensionContext context) {
        AnnotationSupport.findAnnotation(context.getTestMethod(), FixedApplicationClock.class)
                .or(() -> AnnotationSupport.findAnnotation(context.getTestClass(), FixedApplicationClock.class))
                .ifPresent(pin -> ApplicationClock.useSource(
                        Clock.fixed(Instant.parse(pin.value()), ZoneId.of(pin.zone()))));
    }

    @Override
    public void afterEach(ExtensionContext context) {
        ApplicationClock.reset();
    }
}
