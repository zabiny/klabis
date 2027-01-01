package com.klabis.common.concurrency;

import com.klabis.common.domain.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Fingerprint")
class FingerprintTest {

    record Two(String first, String second) {
    }

    record Other(String first, String renamed) {
    }

    record Unsupported(Map<String, String> values) {
    }

    record Holder(Object value) {
    }

    record Amount(Money money, LocalDate day) {
    }

    record Bus(Object places) {
    }

    record Limited(int count) {
    }

    record Seats(int count) {
    }

    record Unlimited() {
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
        assertThatThrownBy(() -> Fingerprint.of(new Unsupported(Map.of("a", "b"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("refuses an unsupported value also inside a record, collection or optional")
    void refusesOtherTypesNested() {
        assertThat(List.of(
                new Holder(new Holder(Map.of())),
                new Holder(List.of(new Object())),
                new Holder(Set.of(new Object())),
                new Holder(Optional.of(new Object()))))
                .allSatisfy(values -> assertThatThrownBy(() -> Fingerprint.of(values))
                        .isInstanceOf(IllegalArgumentException.class));
    }

    @Test
    @DisplayName("takes amounts of money and dates")
    void moneyAndDates() {
        var day = LocalDate.of(2026, 1, 2);

        assertThat(Fingerprint.of(new Amount(Money.ofCzk(new BigDecimal("100.00")), day)))
                .isEqualTo(Fingerprint.of(new Amount(Money.ofCzk(new BigDecimal("100")), day)))
                .isNotEqualTo(Fingerprint.of(new Amount(Money.ofCzk(new BigDecimal("101")), day)))
                .isNotEqualTo(Fingerprint.of(new Amount(Money.ofCzk(new BigDecimal("100")), day.plusDays(1))));
    }

    @Test
    @DisplayName("includes the values and types of nested records")
    void nestedRecords() {
        assertThat(List.of(
                Fingerprint.of(new Bus(new Limited(1))),
                Fingerprint.of(new Bus(new Limited(2))),
                Fingerprint.of(new Bus(new Seats(1))),
                Fingerprint.of(new Bus(new Unlimited())),
                Fingerprint.of(new Bus(null))))
                .doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("ignores the order of a set and keeps the order of a list")
    void collections() {
        assertThat(Fingerprint.of(new Holder(new LinkedHashSet<>(List.of("a", "b")))))
                .isEqualTo(Fingerprint.of(new Holder(new LinkedHashSet<>(List.of("b", "a")))));
        assertThat(List.of(
                Fingerprint.of(new Holder(List.of("a", "b"))),
                Fingerprint.of(new Holder(List.of("b", "a"))),
                Fingerprint.of(new Holder(List.of("ab"))),
                Fingerprint.of(new Holder(List.of(""))),
                Fingerprint.of(new Holder(List.of())),
                Fingerprint.of(new Holder(null))))
                .doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("treats an empty optional as a missing value")
    void optionals() {
        assertThat(Fingerprint.of(new Holder(Optional.empty()))).isEqualTo(Fingerprint.of(new Holder(null)));
        assertThat(Fingerprint.of(new Holder(Optional.of("a")))).isEqualTo(Fingerprint.of(new Holder("a")));
    }
}
