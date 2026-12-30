package com.klabis.events.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("RegistrationDeadlines value object")
class RegistrationDeadlinesTest {

    private static final LocalDate D1 = LocalDate.of(2026, 3, 1);
    private static final LocalDate D2 = LocalDate.of(2026, 4, 1);
    private static final LocalDate D3 = LocalDate.of(2026, 5, 1);

    @Nested
    @DisplayName("Construction")
    class Construction {

        @Test
        @DisplayName("empty — no deadlines")
        void empty() {
            RegistrationDeadlines rd = RegistrationDeadlines.none();

            assertThat(rd.deadline1()).isEmpty();
            assertThat(rd.deadline2()).isEmpty();
            assertThat(rd.deadline3()).isEmpty();
            assertThat(rd.isEmpty()).isTrue();
        }

        @Test
        @DisplayName("single deadline1 only")
        void singleDeadline() {
            RegistrationDeadlines rd = RegistrationDeadlines.single(D1);

            assertThat(rd.deadline1()).contains(D1);
            assertThat(rd.deadline2()).isEmpty();
            assertThat(rd.deadline3()).isEmpty();
        }

        @Test
        @DisplayName("two deadlines — d1 and d2")
        void twoDeadlines() {
            RegistrationDeadlines rd = new RegistrationDeadlines(
                    Optional.of(D1), Optional.of(D2), Optional.empty());

            assertThat(rd.deadline1()).contains(D1);
            assertThat(rd.deadline2()).contains(D2);
            assertThat(rd.deadline3()).isEmpty();
        }

        @Test
        @DisplayName("three deadlines — d1, d2, d3")
        void threeDeadlines() {
            RegistrationDeadlines rd = new RegistrationDeadlines(
                    Optional.of(D1), Optional.of(D2), Optional.of(D3));

            assertThat(rd.deadline1()).contains(D1);
            assertThat(rd.deadline2()).contains(D2);
            assertThat(rd.deadline3()).contains(D3);
        }

        @Test
        @DisplayName("same-day deadlines are allowed (d1 == d2)")
        void sameDayDeadlinesAllowed() {
            RegistrationDeadlines rd = new RegistrationDeadlines(
                    Optional.of(D1), Optional.of(D1), Optional.empty());

            assertThat(rd.deadline1()).contains(D1);
            assertThat(rd.deadline2()).contains(D1);
        }

        @Test
        @DisplayName("factory of() with all nulls produces empty")
        void factoryOfWithNulls() {
            RegistrationDeadlines rd = RegistrationDeadlines.of(null, null, null);

            assertThat(rd.isEmpty()).isTrue();
        }

        @Test
        @DisplayName("factory of() maps non-null values")
        void factoryOfWithValues() {
            RegistrationDeadlines rd = RegistrationDeadlines.of(D1, D2, null);

            assertThat(rd.deadline1()).contains(D1);
            assertThat(rd.deadline2()).contains(D2);
            assertThat(rd.deadline3()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Invariant violations")
    class InvariantViolations {

        @Test
        @DisplayName("d2 without d1 → IllegalArgumentException")
        void deadline2RequiresDeadline1() {
            assertThatThrownBy(() -> new RegistrationDeadlines(
                    Optional.empty(), Optional.of(D2), Optional.empty()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("deadline2 requires deadline1");
        }

        @Test
        @DisplayName("d3 without d2 → IllegalArgumentException")
        void deadline3RequiresDeadline2() {
            assertThatThrownBy(() -> new RegistrationDeadlines(
                    Optional.of(D1), Optional.empty(), Optional.of(D3)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("deadline3 requires deadline2");
        }

        @Test
        @DisplayName("d2 before d1 → IllegalArgumentException")
        void deadline2BeforeDeadline1() {
            assertThatThrownBy(() -> new RegistrationDeadlines(
                    Optional.of(D2), Optional.of(D1), Optional.empty()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("deadline2 must not be before deadline1");
        }

        @Test
        @DisplayName("d3 before d2 → IllegalArgumentException")
        void deadline3BeforeDeadline2() {
            assertThatThrownBy(() -> new RegistrationDeadlines(
                    Optional.of(D1), Optional.of(D3), Optional.of(D2)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("deadline3 must not be before deadline2");
        }
    }

    @Nested
    @DisplayName("last()")
    class LastMethod {

        static Stream<Arguments> lastCases() {
            return Stream.of(
                    Arguments.of("empty -> empty", RegistrationDeadlines.none(), Optional.empty()),
                    Arguments.of("single -> d1", RegistrationDeadlines.single(D1), Optional.of(D1)),
                    Arguments.of("two -> d2", RegistrationDeadlines.of(D1, D2, null), Optional.of(D2)),
                    Arguments.of("three -> d3", RegistrationDeadlines.of(D1, D2, D3), Optional.of(D3)));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("lastCases")
        @DisplayName("returns the latest configured deadline")
        void returnsLastDeadline(String scenario, RegistrationDeadlines deadlines, Optional<LocalDate> expected) {
            assertThat(deadlines.last()).isEqualTo(expected);
        }
    }

    @Nested
    @DisplayName("nextRelevant(today)")
    class NextRelevantMethod {

        static Stream<Arguments> nextRelevantCases() {
            return Stream.of(
                    Arguments.of("empty -> empty", RegistrationDeadlines.none(), D1, Optional.empty()),
                    Arguments.of("single future -> d1", RegistrationDeadlines.single(D1), D1.minusDays(1), Optional.of(D1)),
                    Arguments.of("single past -> d1", RegistrationDeadlines.single(D1), D1.plusDays(1), Optional.of(D1)),
                    Arguments.of("d1 passed, d2 future -> d2", RegistrationDeadlines.of(D1, D2, null), D1.plusDays(1), Optional.of(D2)),
                    Arguments.of("d1 and d2 passed, d3 future -> d3", RegistrationDeadlines.of(D1, D2, D3), D2.plusDays(1), Optional.of(D3)),
                    Arguments.of("all passed -> d3", RegistrationDeadlines.of(D1, D2, D3), D3.plusDays(1), Optional.of(D3)));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("nextRelevantCases")
        @DisplayName("returns the next deadline, falling back to the last one")
        void returnsNextRelevantDeadline(String scenario, RegistrationDeadlines deadlines, LocalDate today,
                                         Optional<LocalDate> expected) {
            assertThat(deadlines.nextRelevant(today)).isEqualTo(expected);
        }
    }

    @Nested
    @DisplayName("registrationsOpen(today)")
    class RegistrationsOpenMethod {

        static Stream<Arguments> registrationsOpenCases() {
            return Stream.of(
                    Arguments.of("no deadlines -> always open", RegistrationDeadlines.none(), LocalDate.now(), true),
                    Arguments.of("single future -> open", RegistrationDeadlines.single(D1), D1.minusDays(1), true),
                    Arguments.of("single on today -> open", RegistrationDeadlines.single(D1), D1, true),
                    Arguments.of("single past -> closed", RegistrationDeadlines.single(D1), D1.plusDays(1), false),
                    Arguments.of("three, before last -> open", RegistrationDeadlines.of(D1, D2, D3), D3.minusDays(1), true),
                    Arguments.of("three, on last day -> open", RegistrationDeadlines.of(D1, D2, D3), D3, true),
                    Arguments.of("three, d1 passed -> open", RegistrationDeadlines.of(D1, D2, D3), D2.minusDays(1), true));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("registrationsOpenCases")
        @DisplayName("is open through the last deadline day inclusive")
        void reportsWhetherRegistrationsAreOpen(String scenario, RegistrationDeadlines deadlines, LocalDate today, boolean open) {
            assertThat(deadlines.registrationsOpen(today)).isEqualTo(open);
        }
    }
}
