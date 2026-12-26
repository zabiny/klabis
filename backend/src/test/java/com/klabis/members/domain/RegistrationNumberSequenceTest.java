package com.klabis.members.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("RegistrationNumberSequence")
class RegistrationNumberSequenceTest {

    @ParameterizedTest(name = "{0}")
    @CsvSource(textBlock = """
            empty men's sequence starts at 00,                MALE,   1995-06-15, '',                      ZBM9500
            empty women's sequence starts at 50,              FEMALE, 1995-06-15, '',                      ZBM9550
            man gets the number after the highest one,        MALE,   1995-06-15, ZBM9500 ZBM9501 ZBM9507, ZBM9508
            woman gets the number after the highest one,      FEMALE, 1995-06-15, ZBM9550 ZBM9551 ZBM9557, ZBM9558
            last number of the men's sequence is 49,          MALE,   1995-06-15, ZBM9548,                 ZBM9549
            last number of the women's sequence is 99,        FEMALE, 1995-06-15, ZBM9598,                 ZBM9599
            gap is used when 49 is taken,                     MALE,   1995-06-15, ZBM9500 ZBM9549,         ZBM9501
            gap is used when 99 is taken,                     FEMALE, 1995-06-15, ZBM9550 ZBM9599,         ZBM9551
            lowest number is used when only 49 is taken,      MALE,   1995-06-15, ZBM9549,                 ZBM9500
            women's numbers do not move the men's sequence,   MALE,   1995-06-15, ZBM9550 ZBM9599,         ZBM9500
            men's numbers do not move the women's sequence,   FEMALE, 1995-06-15, ZBM9500 ZBM9549,         ZBM9550
            other year and other club are not counted,        MALE,   1995-06-15, ZBM9407 ABC9509,         ZBM9500
            birth years a hundred years apart share numbers,  MALE,   2020-01-01, ZBM2000,                 ZBM2001
            """)
    @DisplayName("chooses the next number from the numbers in use")
    void choosesNextNumber(String rule, Gender gender, LocalDate dateOfBirth, String inUse, String expected) {
        List<RegistrationNumber> numbersInUse = Arrays.stream(inUse.split(" "))
                .filter(value -> !value.isEmpty())
                .map(RegistrationNumber::of)
                .toList();

        RegistrationNumber next = RegistrationNumberSequence.of("ZBM", dateOfBirth, gender).next(numbersInUse);

        assertThat(next).isEqualTo(RegistrationNumber.of(expected));
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            MALE,   0
            FEMALE, 50
            """)
    @DisplayName("refuses to choose a number when all 50 are in use")
    void refusesFullSequence(Gender gender, int firstNumber) {
        List<RegistrationNumber> numbersInUse = IntStream.range(firstNumber, firstNumber + 50)
                .mapToObj(number -> RegistrationNumber.of("ZBM95%02d".formatted(number)))
                .toList();
        RegistrationNumberSequence sequence =
                RegistrationNumberSequence.of("ZBM", LocalDate.of(1995, 6, 15), gender);

        assertThatThrownBy(() -> sequence.next(numbersInUse))
                .isInstanceOfSatisfying(NoFreeRegistrationNumberException.class, ex -> {
                    assertThat(ex.errorType()).isEqualTo("no-free-registration-number");
                    assertThat(ex.messageParameters())
                            .containsExactlyInAnyOrderEntriesOf(Map.of("birthYear", 1995, "gender", gender.name()));
                });
    }
}
