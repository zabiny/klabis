package com.klabis.membershipfees.infrastructure.restapi;

import com.klabis.common.domain.InvalidMoneyTextException;
import com.klabis.common.domain.Money;
import com.klabis.common.validation.MoneyText;
import com.klabis.common.validation.MoneyTextValidator;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;

/**
 * Public because Hibernate Validator instantiates validators reflectively (HV000064). Reads the
 * components by name: the add, edit and nested rule requests are unrelated generated records.
 */
public class FixedAmountAdmittedValidator implements ConstraintValidator<FixedAmountAdmitted, Record> {

    @Override
    public boolean isValid(Record request, ConstraintValidatorContext context) {
        if (request == null || !"FIXED_AMOUNT".equals(read(request, "ruleType"))) {
            return true;
        }
        String text = read(request, "fixedAmount");
        if (text == null) {
            return true;
        }
        Money amount;
        try {
            amount = Money.parse(text);
        } catch (InvalidMoneyTextException e) {
            return true;
        }
        return MoneyTextValidator.refusal(amount, true, MoneyText.Sign.POSITIVE)
                .map(message -> {
                    context.disableDefaultConstraintViolation();
                    context.buildConstraintViolationWithTemplate(message)
                            .addPropertyNode("fixedAmount")
                            .addConstraintViolation();
                    return false;
                })
                .orElse(true);
    }

    private static String read(Record request, String name) {
        for (RecordComponent component : request.getClass().getRecordComponents()) {
            if (component.getName().equals(name)) {
                try {
                    return (String) component.getAccessor().invoke(request);
                } catch (IllegalAccessException | InvocationTargetException e) {
                    throw new IllegalStateException("Cannot read " + name + " of " + request.getClass().getName(), e);
                }
            }
        }
        throw new IllegalStateException(
                "@FixedAmountAdmitted requires a " + name + " record component, but "
                + request.getClass().getName() + " has none");
    }
}
