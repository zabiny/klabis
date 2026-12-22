package com.klabis.membershipfees.domain;

import com.klabis.finance.domain.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("MembershipPaymentRule value object tests")
class MembershipPaymentRuleTest {

    private static final EventTypeReference EVENT_TYPE_A = EventTypeReference.of(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
    private static final EventTypeReference EVENT_TYPE_B = EventTypeReference.of(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));

    @Nested
    @DisplayName("Percentage rule")
    class PercentageRule {

        @ParameterizedTest(name = "{0} %")
        @ValueSource(ints = {0, 100, 150})
        @DisplayName("should create percentage rule, also above 100 percent (surcharge above base price)")
        void shouldCreatePercentageRule(int percent) {
            MembershipPaymentRule rule = MembershipPaymentRule.percentage(EVENT_TYPE_A, "A", percent);

            assertThat(rule.eventTypeId()).isEqualTo(EVENT_TYPE_A);
            assertThat(rule.rankingShortName()).isEqualTo("A");
            assertThat(rule.value()).isEqualTo(new MembershipPaymentRule.RuleValue.Percentage(percent));
        }

        @Test
        @DisplayName("should reject negative percentage")
        void shouldRejectNegativePercentage() {
            assertThatThrownBy(() -> MembershipPaymentRule.percentage(EVENT_TYPE_A, "A", -1))
                    .isInstanceOf(NegativePaymentRulePercentageException.class);
        }

        @Test
        @DisplayName("should reject null eventTypeId")
        void shouldRejectNullEventTypeReference() {
            assertThatThrownBy(() -> MembershipPaymentRule.percentage(null, "A", 50))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @DisplayName("should reject blank or null rankingShortName")
        void shouldRejectBlankOrNullRankingShortName(String rankingShortName) {
            assertThatThrownBy(() -> MembershipPaymentRule.percentage(EVENT_TYPE_A, rankingShortName, 50))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("Fixed amount rule")
    class FixedAmountRule {

        @Test
        @DisplayName("should create fixed amount rule with CZK amount")
        void shouldCreateFixedAmountRule() {
            Money amount = Money.ofCzk(new BigDecimal("200.00"));
            MembershipPaymentRule rule = MembershipPaymentRule.fixedAmount(EVENT_TYPE_B, "LOB", amount);

            assertThat(rule.eventTypeId()).isEqualTo(EVENT_TYPE_B);
            assertThat(rule.rankingShortName()).isEqualTo("LOB");
            assertThat(rule.value()).isInstanceOf(MembershipPaymentRule.RuleValue.FixedAmount.class);
            assertThat(((MembershipPaymentRule.RuleValue.FixedAmount) rule.value()).amount()).isEqualTo(amount);
        }

        @Test
        @DisplayName("should reject null amount")
        void shouldRejectNullAmount() {
            assertThatThrownBy(() -> MembershipPaymentRule.fixedAmount(EVENT_TYPE_B, "LOB", null))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("should reject null eventTypeId")
        void shouldRejectNullEventTypeReference() {
            Money amount = Money.ofCzk(new BigDecimal("200.00"));
            assertThatThrownBy(() -> MembershipPaymentRule.fixedAmount(null, "LOB", amount))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("Rule key equality — (eventTypeId, rankingShortName)")
    class RuleKeyEquality {

        @Test
        @DisplayName("two rules with same eventTypeId and ranking are key-equal regardless of value type")
        void sameKeyDifferentValueTypes() {
            MembershipPaymentRule percentageRule = MembershipPaymentRule.percentage(EVENT_TYPE_A, "A", 50);
            MembershipPaymentRule fixedRule = MembershipPaymentRule.fixedAmount(EVENT_TYPE_A, "A",
                    Money.ofCzk(new BigDecimal("200")));

            assertThat(percentageRule.hasSameKey(fixedRule)).isTrue();
        }

        @Test
        @DisplayName("rules with different eventTypeId are not key-equal")
        void differentEventType() {
            MembershipPaymentRule rule1 = MembershipPaymentRule.percentage(EVENT_TYPE_A, "A", 50);
            MembershipPaymentRule rule2 = MembershipPaymentRule.percentage(EVENT_TYPE_B, "A", 50);

            assertThat(rule1.hasSameKey(rule2)).isFalse();
        }

        @Test
        @DisplayName("rules with different rankingShortName are not key-equal")
        void differentRanking() {
            MembershipPaymentRule rule1 = MembershipPaymentRule.percentage(EVENT_TYPE_A, "A", 50);
            MembershipPaymentRule rule2 = MembershipPaymentRule.percentage(EVENT_TYPE_A, "B", 50);

            assertThat(rule1.hasSameKey(rule2)).isFalse();
        }
    }

    @Nested
    @DisplayName("RuleValue.of(raw shape)")
    class RuleValueOf {

        private final Money amount = Money.ofCzk(new BigDecimal("200"));

        @Test
        @DisplayName("PERCENTAGE with a percentage yields a Percentage")
        void percentage() {
            assertThat(MembershipPaymentRule.RuleValue.of("PERCENTAGE", 40, null))
                    .isEqualTo(new MembershipPaymentRule.RuleValue.Percentage(40));
        }

        @Test
        @DisplayName("FIXED_AMOUNT with an amount yields a FixedAmount")
        void fixedAmount() {
            assertThat(MembershipPaymentRule.RuleValue.of("FIXED_AMOUNT", null, () -> amount))
                    .isEqualTo(new MembershipPaymentRule.RuleValue.FixedAmount(amount));
        }

        @Test
        @DisplayName("PERCENTAGE without a percentage throws PaymentRuleValueMissingException")
        void percentageMissing() {
            assertThatThrownBy(() -> MembershipPaymentRule.RuleValue.of("PERCENTAGE", null, () -> amount))
                    .isInstanceOf(PaymentRuleValueMissingException.class)
                    .satisfies(e -> assertThat(((PaymentRuleValueMissingException) e).messageParameters())
                            .containsEntry("ruleType", "PERCENTAGE"));
        }

        @Test
        @DisplayName("FIXED_AMOUNT without an amount throws PaymentRuleValueMissingException")
        void fixedAmountMissing() {
            assertThatThrownBy(() -> MembershipPaymentRule.RuleValue.of("FIXED_AMOUNT", 40, null))
                    .isInstanceOf(PaymentRuleValueMissingException.class)
                    .satisfies(e -> assertThat(((PaymentRuleValueMissingException) e).messageParameters())
                            .containsEntry("ruleType", "FIXED_AMOUNT"));
        }

        @Test
        @DisplayName("a negative percentage throws NegativePaymentRulePercentageException")
        void negativePercentage() {
            assertThatThrownBy(() -> MembershipPaymentRule.RuleValue.of("PERCENTAGE", -5, null))
                    .isInstanceOf(NegativePaymentRulePercentageException.class);
        }

        @Test
        @DisplayName("an unknown rule type throws IllegalArgumentException")
        void unknownRuleType() {
            assertThatThrownBy(() -> MembershipPaymentRule.RuleValue.of("BONUS", 10, () -> amount))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Unknown rule type: BONUS");
        }
    }
}
