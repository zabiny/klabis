package com.klabis.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The text is an amount of money ({@link com.klabis.common.domain.Money#parse}) that the field admits.
 * {@code null} is valid.
 */
@Documented
@Constraint(validatedBy = MoneyTextValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.METHOD, ElementType.RECORD_COMPONENT, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
public @interface MoneyText {

    String message() default "Zadejte částku s nejvýše dvěma desetinnými místy a případně kódem měny, "
                             + "např. 250, 12,50 EUR nebo 100 Kč";

    boolean czkOnly() default false;

    Sign sign() default Sign.ANY;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    enum Sign {
        ANY, NOT_NEGATIVE, POSITIVE
    }
}
