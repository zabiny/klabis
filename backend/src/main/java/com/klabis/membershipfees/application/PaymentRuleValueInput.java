package com.klabis.membershipfees.application;

import com.klabis.membershipfees.domain.MembershipPaymentRule.RuleValue;
import org.jspecify.annotations.Nullable;

/**
 * The value of a payment rule as given by the caller: {@code ruleType} is {@code PERCENTAGE} or
 * {@code FIXED_AMOUNT}, the matching value must be present.
 */
public record PaymentRuleValueInput(String ruleType, @Nullable Integer percentage, @Nullable MoneyInput fixedAmount) {

    RuleValue toRuleValue() {
        return RuleValue.of(ruleType, percentage, fixedAmount != null ? fixedAmount::toMoney : null);
    }
}
