package com.klabis.membershipfees.infrastructure.restapi;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.ElementType.TYPE;

/**
 * Asserts that the {@code fixedAmount} of a {@code FIXED_AMOUNT} payment rule request is in CZK and
 * positive. The rules depend on {@code ruleType} (a percentage rule ignores the value), so they cannot
 * sit on the property, where {@code @MoneyText} checks only the text itself.
 *
 * <p>Applied by the spec via {@code x-klabis-class-constraint}.
 */
@Documented
@Constraint(validatedBy = FixedAmountAdmittedValidator.class)
@Target({TYPE, ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface FixedAmountAdmitted {

    String message() default "Částka není pro pravidlo přípustná";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
