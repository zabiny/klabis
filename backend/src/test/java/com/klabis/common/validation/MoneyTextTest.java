package com.klabis.common.validation;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openapitools.jackson.nullable.JsonNullable;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("@MoneyText field rules")
class MoneyTextTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    record AnyAmount(@MoneyText String value) {
    }

    record NotNegative(@MoneyText(sign = MoneyText.Sign.NOT_NEGATIVE) String value) {
    }

    record PositiveCzk(@MoneyText(czkOnly = true, sign = MoneyText.Sign.POSITIVE) String value) {
    }

    record Patched(@MoneyText JsonNullable<String> value) {
    }

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeFactory() {
        factory.close();
    }

    private static List<String> errorsOf(Object bean) {
        return validator.validate(bean).stream().map(ConstraintViolation::getMessage).toList();
    }

    @Test
    void absentValueIsValid() {
        assertThat(errorsOf(new PositiveCzk(null))).isEmpty();
        assertThat(errorsOf(new Patched(JsonNullable.undefined()))).isEmpty();
        assertThat(errorsOf(new Patched(JsonNullable.of(null)))).isEmpty();
    }

    @Test
    void validatesTheContentOfJsonNullable() {
        assertThat(errorsOf(new Patched(JsonNullable.of("abc")))).singleElement().asString().startsWith("Zadejte částku");
    }

    @Test
    void refusesAnotherCurrencyOnCzkOnlyField() {
        assertThat(errorsOf(new PositiveCzk("2 EUR"))).containsExactly("Částku lze zadat jen v Kč");
        assertThat(errorsOf(new AnyAmount("2 EUR"))).isEmpty();
    }

    @Test
    void appliesTheSignRule() {
        assertThat(errorsOf(new PositiveCzk("0"))).containsExactly("Částka musí být větší než 0");
        assertThat(errorsOf(new PositiveCzk("-1"))).containsExactly("Částka musí být větší než 0");
        assertThat(errorsOf(new NotNegative("-1"))).containsExactly("Částka nesmí být záporná");
        assertThat(errorsOf(new NotNegative("0"))).isEmpty();
        assertThat(errorsOf(new AnyAmount("-1"))).isEmpty();
    }

    @Test
    void refusesAnAmountTheDatabaseCannotHold() {
        assertThat(errorsOf(new AnyAmount("99 999 999,99"))).isEmpty();
        assertThat(errorsOf(new AnyAmount("100000000"))).containsExactly("Částka je příliš velká, nejvýše 99 999 999,99");
    }
}
