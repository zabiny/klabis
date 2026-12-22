package com.klabis.membershipfees.application;

import com.klabis.common.domain.Money;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.domain.EventTypeReference;
import com.klabis.membershipfees.domain.MembershipFeeType;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import java.util.List;

@PrimaryPort
public interface MembershipFeeTypeManagementPort {

    record CreateTypeCommand(String name, Money yearlyFee) {
        public CreateTypeCommand {
            Assert.hasText(name, "Name is required");
            Assert.notNull(yearlyFee, "YearlyFee is required");
        }
    }

    /**
     * @param yearlyFee {@code null} leaves the fee unchanged
     * @param rules     validated like any rule; {@code null} when not given
     */
    record EditTypeCommand(@Nullable String name, @Nullable Money yearlyFee,
                           @Nullable List<PaymentRuleInput> rules) {
    }

    record AddRuleCommand(PaymentRuleInput rule) {
        public AddRuleCommand {
            Assert.notNull(rule, "Rule is required");
        }
    }

    record EditRuleCommand(EventTypeReference eventTypeId, String rankingShortName, PaymentRuleValueInput newValue) {
        public EditRuleCommand {
            Assert.notNull(eventTypeId, "EventTypeId is required");
            Assert.hasText(rankingShortName, "RankingShortName is required");
            Assert.notNull(newValue, "New rule value is required");
        }
    }

    record RemoveRuleCommand(EventTypeReference eventTypeId, String rankingShortName) {
        public RemoveRuleCommand {
            Assert.notNull(eventTypeId, "EventTypeId is required");
            Assert.hasText(rankingShortName, "RankingShortName is required");
        }
    }

    MembershipFeeTypeId createFeeType(CreateTypeCommand command);

    void editFeeType(MembershipFeeTypeId id, EditTypeCommand command);

    void addRule(MembershipFeeTypeId typeId, AddRuleCommand command);

    void editRule(MembershipFeeTypeId typeId, EditRuleCommand command);

    void removeRule(MembershipFeeTypeId typeId, RemoveRuleCommand command);

    MembershipFeeType getFeeType(MembershipFeeTypeId id);

    List<MembershipFeeType> listFeeTypes();

    void deleteFeeType(MembershipFeeTypeId id);
}
