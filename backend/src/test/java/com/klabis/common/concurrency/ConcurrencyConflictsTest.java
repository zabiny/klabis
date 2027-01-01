package com.klabis.common.concurrency;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.MDC;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

@DisplayName("Concurrency conflicts")
@ExtendWith(OutputCaptureExtension.class)
class ConcurrencyConflictsTest {

    private final ConcurrencyConflicts conflicts = new ConcurrencyConflicts();
    private final MeterRegistry registry = new SimpleMeterRegistry();

    static class EventTypeMemento {
    }

    static class GroupMemento {
    }

    private double count(String area, String kind) {
        return registry.get(ConcurrencyConflicts.METRIC_NAME).tags("area", area, "kind", kind).counter().count();
    }

    @Test
    @DisplayName("starts with zero for every expected area, whether announced before or after the registry is known")
    void shouldStartWithZero() {
        conflicts.expectSameMoment(EventTypeMemento.class);
        conflicts.bindTo(registry);
        conflicts.expectSameMoment(GroupMemento.class);

        assertThat(count("event-type", "same-moment")).isZero();
        assertThat(count("group", "same-moment")).isZero();
        assertThat(count("event", "outdated-form")).isZero();
        assertThat(count("registration", "outdated-form")).isZero();
        assertThat(count("member", "outdated-form")).isZero();
        assertThat(registry.find(ConcurrencyConflicts.METRIC_NAME).counters()).hasSize(5);
    }

    @Test
    @DisplayName("counts and logs an outdated form")
    void shouldRecordOutdatedForm(CapturedOutput output) {
        conflicts.bindTo(registry);
        UUID id = UUID.randomUUID();
        MDC.put("requestContext", "PATCH /members/" + id);
        try {
            conflicts.outdatedForm(OutdatedFormArea.MEMBER, id, 2L, 3L);
        } finally {
            MDC.remove("requestContext");
        }

        assertThat(count("member", "outdated-form")).isEqualTo(1);
        assertThat(output).contains("WARN").contains(
                "area=member, kind=outdated-form, operation=PATCH /members/" + id
                        + ", id=" + id + ", formVersion=2, currentVersion=3");
    }

    @Test
    @DisplayName("logs a conflict even without a registry, naming the thread outside of a request")
    void shouldLogWithoutRegistry(CapturedOutput output) {
        UUID id = UUID.randomUUID();

        assertThatCode(() -> conflicts.sameMoment(EventTypeMemento.class, id, 4L)).doesNotThrowAnyException();

        assertThat(output).contains("area=event-type, kind=same-moment, operation=" + Thread.currentThread().getName()
                + ", id=" + id + ", version=4");
    }
}
