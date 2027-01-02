package com.klabis.common.mvc.etag;

import com.klabis.common.concurrency.ConcurrencyConflicts;
import com.klabis.common.concurrency.OutdatedFormArea;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Comparison of the edit form with the current data")
class OutdatedFormsTest {

    private final ConcurrencyConflicts conflicts = new ConcurrencyConflicts();
    private final MeterRegistry registry = new SimpleMeterRegistry();

    @BeforeEach
    void bindMeters() {
        conflicts.bindTo(registry);
    }

    private double outdatedMemberForms() {
        return registry.get(ConcurrencyConflicts.METRIC_NAME)
                .tags("area", "member", "kind", "outdated-form")
                .counter()
                .count();
    }

    @Test
    @DisplayName("lets through a form opened with the current state and records nothing")
    void acceptsCurrentForm() {
        assertThatCode(() -> OutdatedForms.requireCurrent(conflicts, OutdatedFormArea.MEMBER, "id",
                EntityTag.of(3L), EntityTag.of(3L))).doesNotThrowAnyException();

        assertThat(outdatedMemberForms()).isZero();
    }

    @Test
    @DisplayName("refuses another state and records the conflict")
    void refusesOutdatedForm() {
        assertThatThrownBy(() -> OutdatedForms.requireCurrent(conflicts, OutdatedFormArea.MEMBER, "id",
                EntityTag.of(2L), EntityTag.of(3L))).isInstanceOf(OutdatedFormException.class);

        assertThat(outdatedMemberForms()).isEqualTo(1);
    }
}
