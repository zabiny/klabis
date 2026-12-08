package com.klabis.members.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@DisplayName("ExpiringDocument Value Object Tests")
class ExpiringDocumentTest {

    static Stream<Arguments> validDocuments() {
        LocalDate today = LocalDate.now();
        return Stream.of(
                arguments(named("identity card valid for 5 years", DocumentType.IDENTITY_CARD), "12345678", today.plusYears(5)),
                arguments(named("trainer license valid for 6 months", DocumentType.TRAINER_LICENSE), "TL-2024-001", today.plusMonths(6)),
                arguments(named("expired yesterday (reconstructing from persistence)", DocumentType.IDENTITY_CARD), "12345678", today.minusDays(1)),
                arguments(named("expiring today", DocumentType.IDENTITY_CARD), "12345678", today)
        );
    }

    @ParameterizedTest
    @MethodSource("validDocuments")
    @DisplayName("Should create document with valid data")
    void shouldCreateDocumentWithValidData(DocumentType type, String number, LocalDate validityDate) {
        ExpiringDocument<DocumentType> document = ExpiringDocument.of(type, number, validityDate);

        assertThat(document.documentType()).isEqualTo(type);
        assertThat(document.number()).isEqualTo(number);
        assertThat(document.validityDate()).isEqualTo(validityDate);
    }

    static Stream<Arguments> invalidNumbers() {
        return Stream.of(
                arguments(named("blank", "   "), DocumentType.IDENTITY_CARD, "Identity card number"),
                arguments(named("null", (String) null), DocumentType.TRAINER_LICENSE, "Trainer license number"),
                arguments(named("longer than 50 characters", "A".repeat(51)), DocumentType.IDENTITY_CARD, "Identity card number")
        );
    }

    @ParameterizedTest
    @MethodSource("invalidNumbers")
    @DisplayName("Should reject document with invalid number")
    void shouldRejectDocumentWithInvalidNumber(String number, DocumentType type, String expectedMessage) {
        assertThatThrownBy(() -> ExpiringDocument.of(type, number, LocalDate.now().plusYears(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(expectedMessage);
    }

    @Test
    @DisplayName("Should reject document with null validity date")
    void shouldRejectDocumentWithNullValidityDate() {
        assertThatThrownBy(() -> ExpiringDocument.of(DocumentType.IDENTITY_CARD, "12345678", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Identity card validity date");
    }
}
