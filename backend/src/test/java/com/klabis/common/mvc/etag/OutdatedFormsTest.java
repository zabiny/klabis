package com.klabis.common.mvc.etag;

import com.klabis.common.concurrency.ConcurrencyConflicts;
import com.klabis.common.concurrency.OutdatedFormArea;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@DisplayName("Comparison of the edit form with the current data")
class OutdatedFormsTest {

    private final ConcurrencyConflicts conflicts = mock(ConcurrencyConflicts.class);

    @ParameterizedTest
    @ValueSource(strings = {"\"3\"", "W/\"3\""})
    @DisplayName("lets through a form opened with the current state and records nothing")
    void acceptsCurrentForm(String ifMatch) {
        assertThatCode(() -> OutdatedForms.requireCurrent(conflicts, OutdatedFormArea.MEMBER, "id",
                EntityTag.fromIfMatch(ifMatch), EntityTag.of(3L))).doesNotThrowAnyException();

        verifyNoInteractions(conflicts);
    }

    @Test
    @DisplayName("refuses another state and records the conflict")
    void refusesOutdatedForm() {
        assertThatThrownBy(() -> OutdatedForms.requireCurrent(conflicts, OutdatedFormArea.MEMBER, "id",
                EntityTag.of(2L), EntityTag.of(3L))).isInstanceOf(OutdatedFormException.class);

        verify(conflicts).outdatedForm(OutdatedFormArea.MEMBER, "id", "\"2\"", "\"3\"");
    }
}
