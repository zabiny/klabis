package com.klabis.membershipfees.domain;

import com.klabis.finance.domain.Money;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import java.util.function.Supplier;

@ValueObject
public record MembershipPaymentRule(
        EventTypeReference eventTypeId,
        String rankingShortName,
        RuleValue value
) {

    public MembershipPaymentRule {
        Assert.notNull(eventTypeId, "EventTypeId is required");
        Assert.hasText(rankingShortName, "RankingShortName is required");
        Assert.notNull(value, "RuleValue is required");
    }

    public static MembershipPaymentRule percentage(EventTypeReference eventTypeId, String rankingShortName, int percent) {
        return new MembershipPaymentRule(eventTypeId, rankingShortName, new RuleValue.Percentage(percent));
    }

    public static MembershipPaymentRule fixedAmount(EventTypeReference eventTypeId, String rankingShortName, Money amount) {
        Assert.notNull(amount, "Amount is required for fixed amount rule");
        return new MembershipPaymentRule(eventTypeId, rankingShortName, new RuleValue.FixedAmount(amount));
    }

    public boolean hasSameKey(MembershipPaymentRule other) {
        return this.eventTypeId.equals(other.eventTypeId)
                && this.rankingShortName.equals(other.rankingShortName);
    }

    public sealed interface RuleValue permits RuleValue.Percentage, RuleValue.FixedAmount {

        /**
         * Builds a rule value from its raw shape: {@code PERCENTAGE} needs {@code percentage},
         * {@code FIXED_AMOUNT} needs {@code fixedAmount}, which is only resolved for that rule type.
         *
         * @throws PaymentRuleValueMissingException when the value the rule type requires is missing
         * @throws IllegalArgumentException         when the rule type is unknown
         */
        static RuleValue of(String ruleType, @Nullable Integer percentage,
                            @Nullable Supplier<Money> fixedAmount) {
            return switch (ruleType) {
                case "PERCENTAGE" -> {
                    if (percentage == null) {
                        throw new PaymentRuleValueMissingException(ruleType);
                    }
                    yield new Percentage(percentage);
                }
                case "FIXED_AMOUNT" -> {
                    if (fixedAmount == null) {
                        throw new PaymentRuleValueMissingException(ruleType);
                    }
                    yield new FixedAmount(fixedAmount.get());
                }
                default -> throw new IllegalArgumentException("Unknown rule type: " + ruleType);
            };
        }

        record Percentage(int percent) implements RuleValue {
            public Percentage {
                if (percent < 0) {
                    throw new NegativePaymentRulePercentageException(percent);
                }
            }
        }

        record FixedAmount(Money amount) implements RuleValue {
            public FixedAmount {
                Assert.notNull(amount, "Amount is required for fixed amount");
            }
        }
    }
}
