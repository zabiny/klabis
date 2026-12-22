package com.klabis.common.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.util.Assert;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An amount with its currency. Its text form is {@code <number> <ISO 4217 code>}: {@link #format()}
 * produces the canonical variant, {@link #parse(String)} accepts what a person types.
 */
@ValueObject
public final class Money {

    static final Currency CZK = Currency.getInstance("CZK");

    /** Spaces (incl. non-breaking ones) may only separate groups of three digits, so two numbers are never glued. */
    private static final String THOUSANDS_SEPARATOR = "[ \\u00A0\\u202F]";

    private static final Pattern TEXT = Pattern.compile(
            "(?<number>-?(?:\\d{1,3}(?:" + THOUSANDS_SEPARATOR + "\\d{3})+|\\d+)(?:[.,]\\d{1,2})?)"
            + "[\\s\\u00A0\\u202F]*"
            + "(?<currency>\\p{L}{2,3})?");

    private final BigDecimal amount;
    private final Currency currency;

    private Money(BigDecimal amount, Currency currency) {
        Assert.notNull(amount, "Amount must not be null");
        Assert.notNull(currency, "Currency must not be null");
        this.amount = amount.stripTrailingZeros();
        this.currency = currency;
    }

    public static Money of(BigDecimal amount, Currency currency) {
        return new Money(amount, currency);
    }

    public static Money ofCzk(BigDecimal amount) {
        return new Money(amount, CZK);
    }

    public static Money zero() {
        return new Money(BigDecimal.ZERO, CZK);
    }

    /**
     * A missing code and {@code Kč} mean CZK; any other unrecognised text is refused, never read as CZK.
     *
     * @throws InvalidMoneyTextException when the text is not an amount with an optional currency
     */
    public static Money parse(String text) {
        Matcher matcher = TEXT.matcher(text.strip());
        if (!matcher.matches()) {
            throw new InvalidMoneyTextException(text);
        }
        String number = matcher.group("number")
                .replaceAll(THOUSANDS_SEPARATOR, "")
                .replace(',', '.');
        return new Money(new BigDecimal(number), currencyOf(matcher.group("currency"), text));
    }

    private static Currency currencyOf(String code, String text) {
        if (code == null || code.equalsIgnoreCase("Kč")) {
            return CZK;
        }
        try {
            return Currency.getInstance(code.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidMoneyTextException(text);
        }
    }

    public String format() {
        return amount.toPlainString() + " " + currency.getCurrencyCode();
    }

    public Money add(Money other) {
        requireSameCurrency(other, "add");
        return new Money(amount.add(other.amount), currency);
    }

    public Money subtract(Money other) {
        requireSameCurrency(other, "subtract");
        return new Money(amount.subtract(other.amount), currency);
    }

    public int compareTo(Money other) {
        requireSameCurrency(other, "compare");
        return amount.compareTo(other.amount);
    }

    private void requireSameCurrency(Money other, String operation) {
        Assert.isTrue(currency.equals(other.currency),
                () -> "Cannot " + operation + " amounts in different currencies: " + currency + " and " + other.currency);
    }

    public Money negate() {
        return new Money(amount.negate(), currency);
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    public BigDecimal amount() {
        return amount;
    }

    public Currency currency() {
        return currency;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Money other)) return false;
        return amount.compareTo(other.amount) == 0 && currency.equals(other.currency);
    }

    @Override
    public int hashCode() {
        return Objects.hash(amount, currency);
    }

    @Override
    public String toString() {
        return format();
    }
}
