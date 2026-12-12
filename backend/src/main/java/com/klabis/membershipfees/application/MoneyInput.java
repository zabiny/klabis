package com.klabis.membershipfees.application;

import com.klabis.finance.domain.Money;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Currency;

/**
 * An amount as given by the caller; a missing currency means CZK.
 */
public record MoneyInput(BigDecimal amount, @Nullable String currencyCode) {

    Money toMoney() {
        String currency = currencyCode != null ? currencyCode : "CZK";
        return Money.of(amount, Currency.getInstance(currency));
    }
}
