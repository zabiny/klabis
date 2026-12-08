package com.klabis.members.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@DisplayName("PersonName Value Object Tests")
class PersonNameTest {

    @Test
    @DisplayName("Should create valid person name")
    void shouldCreateValidPersonName() {
        // Given
        String firstName = "Jan";
        String lastName = "Novák";

        // When
        PersonName name = PersonName.of(firstName, lastName);

        // Then
        assertThat(name.firstName()).isEqualTo(firstName);
        assertThat(name.lastName()).isEqualTo(lastName);
    }

    @Test
    @DisplayName("Should trim whitespace from names")
    void shouldTrimWhitespace() {
        // Given
        String firstName = "  Jan  ";
        String lastName = "  Novák  ";

        // When
        PersonName name = PersonName.of(firstName, lastName);

        // Then
        assertThat(name.firstName()).isEqualTo("Jan");
        assertThat(name.lastName()).isEqualTo("Novák");
    }

    static Stream<Arguments> invalidNames() {
        return Stream.of(
                arguments(named("first name null", (Runnable) () -> PersonName.of(null, "Novák")), "First name"),
                arguments(named("first name blank", (Runnable) () -> PersonName.of("   ", "Novák")), "First name cannot be blank"),
                arguments(named("last name null", (Runnable) () -> PersonName.of("Jan", null)), "Last name"),
                arguments(named("last name blank", (Runnable) () -> PersonName.of("Jan", "   ")), "Last name cannot be blank")
        );
    }

    @ParameterizedTest
    @MethodSource("invalidNames")
    @DisplayName("Should reject missing or blank name")
    void shouldRejectMissingOrBlankName(Runnable creation, String expectedMessage) {
        assertThatThrownBy(creation::run)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(expectedMessage);
    }

    @Test
    @DisplayName("Should return full name with single space")
    void shouldReturnFullName() {
        // Given
        PersonName name = PersonName.of("Jan", "Novák");

        // When
        String fullName = name.fullName();

        // Then
        assertThat(fullName).isEqualTo("Jan Novák");
    }

    @Test
    @DisplayName("Should collapse inner whitespace in full name")
    void shouldCollapseInnerWhitespaceInFullName() {
        PersonName name = PersonName.of("Jan  Karel", "de   Novák");

        assertThat(name.fullName()).isEqualTo("Jan Karel de Novák");
    }

    @Test
    @DisplayName("Should have proper toString")
    void shouldHaveProperToString() {
        // Given
        PersonName name = PersonName.of("Jan", "Novák");

        // When
        String str = name.toString();

        // Then
        assertThat(str).isEqualTo("Jan Novák");
    }
}
