package com.klabis.common.validation;

import com.klabis.common.domain.InvalidMoneyTextException;
import com.klabis.common.domain.Money;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Optional;

public class MoneyTextValidator implements ConstraintValidator<MoneyText, String> {

    /** The narrowest amount column of the database is {@code DECIMAL(10,2)}. */
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999.99");

    private static final Currency CZK = Currency.getInstance("CZK");

    private boolean czkOnly;
    private MoneyText.Sign sign;

    @Override
    public void initialize(MoneyText constraint) {
        this.czkOnly = constraint.czkOnly();
        this.sign = constraint.sign();
    }

    @Override
    public boolean isValid(String text, ConstraintValidatorContext context) {
        if (text == null) {
            return true;
        }
        Money money;
        try {
            money = Money.parse(text);
        } catch (InvalidMoneyTextException e) {
            return false;
        }
        Optional<String> refusal = refusal(money, czkOnly, sign);
        if (refusal.isPresent()) {
            return refuse(context, refusal.get());
        }
        if (money.amount().abs().compareTo(MAX_AMOUNT) > 0) {
            return refuse(context, "Částka je příliš velká, nejvýše 99 999 999,99");
        }
        return true;
    }

    /** The message why a field with these rules does not admit the amount, empty when it does. */
    public static Optional<String> refusal(Money money, boolean czkOnly, MoneyText.Sign sign) {
        if (czkOnly && !money.currency().equals(CZK)) {
            return Optional.of("Částku lze zadat jen v Kč");
        }
        if (sign == MoneyText.Sign.NOT_NEGATIVE && money.isNegative()) {
            return Optional.of("Částka nesmí být záporná");
        }
        if (sign == MoneyText.Sign.POSITIVE && !money.isPositive()) {
            return Optional.of("Částka musí být větší než 0");
        }
        return Optional.empty();
    }

    private static boolean refuse(ConstraintValidatorContext context, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
        return false;
    }
}
