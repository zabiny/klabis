package com.klabis.common.concurrency;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.assertj.core.api.AbstractStringAssert;
import org.springframework.boot.test.system.CapturedOutput;

import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What {@link ConcurrencyConflicts} counted and logged, for tests in a context without a meter registry.
 */
public final class RecordedConflicts {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

    public RecordedConflicts(ConcurrencyConflicts conflicts) {
        conflicts.bindTo(registry);
    }

    public double sameMoment(String area) {
        Counter counter = registry.find(ConcurrencyConflicts.METRIC_NAME)
                .tags("area", area, "kind", "same-moment")
                .counter();
        return counter == null ? 0 : counter.count();
    }

    /**
     * @return the assertion of the logged line, for a check of what follows the id
     */
    public AbstractStringAssert<?> assertSingleOutdatedForm(CapturedOutput output, String area, Object id) {
        assertThat(registry.get(ConcurrencyConflicts.METRIC_NAME)
                .tags("area", area, "kind", "outdated-form")
                .counter()
                .count()).isEqualTo(1);
        assertThat(total()).isEqualTo(1);
        return assertThat(logLines(output)).singleElement().asString()
                .contains("area=" + area + ", kind=outdated-form")
                .containsPattern(Pattern.quote(", id=" + id) + "(, |$)");
    }

    public void assertNone(CapturedOutput output) {
        assertThat(total()).isZero();
        assertThat(logLines(output)).isEmpty();
    }

    private double total() {
        return registry.find(ConcurrencyConflicts.METRIC_NAME).counters().stream()
                .mapToDouble(Counter::count)
                .sum();
    }

    private static List<String> logLines(CapturedOutput output) {
        return output.getOut().lines().filter(line -> line.contains("Update conflict")).toList();
    }
}
