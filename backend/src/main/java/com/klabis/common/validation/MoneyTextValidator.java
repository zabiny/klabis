package com.klabis.common.validation;

import com.klabis.common.domain.InvalidMoneyTextException;
import com.klabis.common.domain.Money;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.math.BigDecimal;
import java.util.Currency;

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
        if (czkOnly && !money.currency().equals(CZK)) {
            return refuse(context, "Částku lze zadat jen v Kč");
        }
        if (sign == MoneyText.Sign.NOT_NEGATIVE && money.isNegative()) {
            return refuse(context, "Částka nesmí být záporná");
        }
        if (sign == MoneyText.Sign.POSITIVE && !money.isPositive()) {
            return refuse(context, "Částka musí být větší než 0");
        }
        if (money.amount().abs().compareTo(MAX_AMOUNT) > 0) {
            return refuse(context, "Částka je příliš velká, nejvýše 99 999 999,99");
        }
        return true;
    }

    private static boolean refuse(ConstraintValidatorContext context, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
        return false;
    }
}
