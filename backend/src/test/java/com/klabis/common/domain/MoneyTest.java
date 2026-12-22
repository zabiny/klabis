package com.klabis.common.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.Currency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Money value object tests")
class MoneyTest {

    private static final Currency EUR = Currency.getInstance("EUR");

    private static Money czk(String amount) {
        return Money.ofCzk(new BigDecimal(amount));
    }

    @Test
    @DisplayName("equality and hash code ignore trailing zeros")
    void equalityIgnoresTrailingZeros() {
        assertThat(czk("100.00")).isEqualTo(czk("100")).hasSameHashCodeAs(czk("100"));
        assertThat(czk("0.00")).isEqualTo(Money.zero()).hasSameHashCodeAs(Money.zero());
    }

    @Test
    @DisplayName("the currency is part of equality")
    void currencyIsPartOfEquality() {
        assertThat(czk("100")).isNotEqualTo(Money.of(new BigDecimal("100"), EUR));
    }

    @Nested
    @DisplayName("parse()")
    class Parse {

        @ParameterizedTest(name = "\"{0}\"")
        @CsvSource(delimiter = '|', value = {
                "100 CZK              | 100      | CZK",
                "12,50 EUR            | 12.5     | EUR",
                "12.5 EUR             | 12.5     | EUR",
                "100                  | 100      | CZK",
                "100 Kč               | 100      | CZK",
                "100kč                | 100      | CZK",
                "100 KČ               | 100      | CZK",
                "20 eur               | 20       | EUR",
                "20Eur                | 20       | EUR",
                "1 200                | 1200     | CZK",
                "1\u00A0200 Kč        | 1200     | CZK",
                "1\u202F234\u202F567,89 CZK | 1234567.89 | CZK",
                "'  100 CZK  '        | 100      | CZK",
                "-5 CZK               | -5       | CZK",
                "-1 200,5             | -1200.5  | CZK",
                "0                    | 0        | CZK"
        })
        void parsesAmountWithOptionalCurrency(String text, String amount, String currency) {
            assertThat(Money.parse(text))
                    .isEqualTo(Money.of(new BigDecimal(amount), Currency.getInstance(currency)));
        }

        @ParameterizedTest(name = "\"{0}\"")
        @ValueSource(strings = {
                "", "   ", "abc", "CZK", "100 XYZ", "100 Kc", "100 CZK EUR", "100 20", "100 CZK 200", "1 00",
                "12.345 EUR", "12,500", "1.200,50", "1,200.50", "1e3", "1E+2", "+5", "--5", "- 5", "5-",
                "100 €", "CZK 100", ",5", "5,", "100  abc"
        })
        void refusesInvalidText(String text) {
            assertThatThrownBy(() -> Money.parse(text)).isInstanceOf(InvalidMoneyTextException.class);
        }
    }

    @Nested
    @DisplayName("format()")
    class Format {

        @ParameterizedTest(name = "{0} {1} -> {2}")
        @CsvSource(delimiter = '|', value = {
                "100      | CZK | 100 CZK",
                "100.00   | CZK | 100 CZK",
                "1E+9     | CZK | 1000000000 CZK",
                "12.50    | EUR | 12.5 EUR",
                "-0.00    | CZK | 0 CZK",
                "-1200.50 | CZK | -1200.5 CZK"
        })
        void formatsCanonically(String amount, String currency, String expected) {
            Money money = Money.of(new BigDecimal(amount), Currency.getInstance(currency));

            assertThat(money.format()).isEqualTo(expected);
        }
    }

    @Nested
    @DisplayName("arithmetic and comparison")
    class Arithmetic {

        @Test
        void zeroReturnsCzkZero() {
            assertThat(Money.zero().isZero()).isTrue();
            assertThat(Money.zero().currency()).isEqualTo(Currency.getInstance("CZK"));
        }

        @Test
        void addsAmounts() {
            assertThat(czk("100").add(czk("50"))).isEqualTo(czk("150"));
        }

        @Test
        void subtractsToNegativeAmount() {
            Money result = czk("50").subtract(czk("100"));

            assertThat(result.isNegative()).isTrue();
            assertThat(result).isEqualTo(czk("-50"));
        }

        @Test
        void negates() {
            assertThat(czk("50").negate()).isEqualTo(czk("-50"));
        }

        @Test
        void comparesAmounts() {
            assertThat(czk("50").compareTo(czk("100"))).isNegative();
            assertThat(czk("100").compareTo(czk("100.00"))).isZero();
        }

        @Test
        void refusesDifferentCurrencies() {
            Money eur = Money.of(new BigDecimal("100"), EUR);

            assertThatThrownBy(() -> czk("100").add(eur)).hasMessageContaining("different currencies");
            assertThatThrownBy(() -> czk("100").subtract(eur)).hasMessageContaining("different currencies");
            assertThatThrownBy(() -> czk("100").compareTo(eur)).hasMessageContaining("different currencies");
        }

        @Test
        void checksSign() {
            assertThat(czk("1").isPositive()).isTrue();
            assertThat(czk("-1").isNegative()).isTrue();
            assertThat(czk("0").isPositive()).isFalse();
            assertThat(czk("0").isNegative()).isFalse();
        }
    }
}
