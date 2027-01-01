package com.klabis.common.concurrency;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Fingerprint")
class FingerprintTest {

    record Two(String first, String second) {
    }

    record Other(String first, String renamed) {
    }

    record Unordered(List<String> values) {
    }

    @Test
    @DisplayName("is a SHA-256 in hex, equal for equal values")
    void equalValuesGiveTheSameValue() {
        assertThat(Fingerprint.of(new Two("a", "b")))
                .matches("[0-9a-f]{64}")
                .isEqualTo(Fingerprint.of(new Two("a", "b")));
    }

    @Test
    @DisplayName("cannot be confused by values shifted between fields, missing or empty")
    void differentValuesGiveDifferentValues() {
        assertThat(List.of(
                Fingerprint.of(new Two("ab", "c")),
                Fingerprint.of(new Two("a", "bc")),
                Fingerprint.of(new Two("a;second=1:x", "b")),
                Fingerprint.of(new Two("a", "x;b")),
                Fingerprint.of(new Two(null, "")),
                Fingerprint.of(new Two("", null)),
                Fingerprint.of(new Two("null", "")),
                Fingerprint.of(new Two("-", ""))))
                .doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("includes the names of the fields")
    void namesArePartOfTheValue() {
        assertThat(Fingerprint.of(new Two("a", "b"))).isNotEqualTo(Fingerprint.of(new Other("a", "b")));
    }

    @Test
    @DisplayName("refuses a value whose text is not known to be stable and complete")
    void refusesOtherTypes() {
        assertThatThrownBy(() -> Fingerprint.of(new Unordered(List.of("a"))))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
