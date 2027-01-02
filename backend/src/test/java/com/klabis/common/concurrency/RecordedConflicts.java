package com.klabis.common.concurrency;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.boot.test.system.CapturedOutput;

import java.util.List;

/**
 * What {@link ConcurrencyConflicts} counted and logged, for tests in a context without a meter registry.
 */
public final class RecordedConflicts {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

    public RecordedConflicts(ConcurrencyConflicts conflicts) {
        conflicts.bindTo(registry);
    }

    public double outdatedForms(String area) {
        return registry.get(ConcurrencyConflicts.METRIC_NAME)
                .tags("area", area, "kind", "outdated-form")
                .counter()
                .count();
    }

    public double total() {
        return registry.find(ConcurrencyConflicts.METRIC_NAME).counters().stream()
                .mapToDouble(Counter::count)
                .sum();
    }

    public static List<String> logLines(CapturedOutput output) {
        return output.getOut().lines().filter(line -> line.contains("Update conflict")).toList();
    }
}
