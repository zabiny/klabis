package com.klabis.membershipfees.application;

import com.klabis.membershipfees.domain.EventTypeReference;
import com.klabis.membershipfees.domain.MembershipPaymentRule;

import java.util.UUID;

/**
 * A payment rule as given by the caller, validated when the application turns it into a domain rule.
 */
public record PaymentRuleInput(UUID eventTypeId, String rankingShortName, PaymentRuleValueInput value) {

    MembershipPaymentRule toRule() {
        EventTypeReference eventType = EventTypeReference.of(eventTypeId);
        return new MembershipPaymentRule(eventType, rankingShortName, value.toRuleValue());
    }
}
