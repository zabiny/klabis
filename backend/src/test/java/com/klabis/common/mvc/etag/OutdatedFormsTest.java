package com.klabis.common.mvc.etag;

import com.klabis.common.concurrency.ConcurrencyConflicts;
import com.klabis.common.concurrency.OutdatedFormArea;
import com.klabis.common.concurrency.RecordedConflicts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Comparison of the edit form with the current data")
@ExtendWith(OutputCaptureExtension.class)
class OutdatedFormsTest {

    private final ConcurrencyConflicts conflicts = new ConcurrencyConflicts();
    private RecordedConflicts recordedConflicts;

    @BeforeEach
    void recordConflicts() {
        recordedConflicts = new RecordedConflicts(conflicts);
    }

    @Test
    @DisplayName("lets through a form opened with the current state and records nothing")
    void acceptsCurrentForm(CapturedOutput output) {
        assertThatCode(() -> OutdatedForms.requireCurrent(conflicts, OutdatedFormArea.MEMBER, "id",
                EntityTag.of(3L), EntityTag.of(3L))).doesNotThrowAnyException();

        recordedConflicts.assertNone(output);
    }

    @Test
    @DisplayName("refuses another state and records the conflict")
    void refusesOutdatedForm(CapturedOutput output) {
        assertThatThrownBy(() -> OutdatedForms.requireCurrent(conflicts, OutdatedFormArea.MEMBER, "id",
                EntityTag.of(2L), EntityTag.of(3L))).isInstanceOf(OutdatedFormException.class);

        recordedConflicts.assertSingleOutdatedForm(output, "member", "id")
                .endsWith("id=id, formVersion=\"2\", currentVersion=\"3\"");
    }
}
