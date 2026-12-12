package com.klabis.membershipfees.infrastructure.restapi;

import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.application.FeeSelectionCampaignManagementPort;
import com.klabis.membershipfees.application.MembershipFeeTypeManagementPort;
import com.klabis.membershipfees.application.MoneyInput;
import com.klabis.membershipfees.application.PaymentRuleInput;
import com.klabis.membershipfees.application.PaymentRuleValueInput;

import java.math.BigDecimal;
import java.util.List;

// Request DTOs are generated from the spec (see build.gradle.kts openApiModule("membershipfees")),
// so the request -> command mapping that used to live as instance methods on the
// hand-written DTOs now lives here. Rule shape, currency default and the meaning of absent rules
// are decided by the application.
final class MembershipFeesRequestMapper {

    private MembershipFeesRequestMapper() {
    }

    static MembershipFeeTypeManagementPort.CreateTypeCommand toCommand(CreateMembershipFeeTypeRequest request) {
        return new MembershipFeeTypeManagementPort.CreateTypeCommand(request.name(),
                new MoneyInput(request.yearlyFeeAmount(), request.yearlyFeeCurrency()));
    }

    static MembershipFeeTypeManagementPort.EditTypeCommand toCommand(EditMembershipFeeTypeRequest request) {
        MoneyInput yearlyFee = request.yearlyFeeAmount() != null
                ? new MoneyInput(request.yearlyFeeAmount(), request.yearlyFeeCurrency())
                : null;
        List<PaymentRuleInput> rules = request.rules() == null ? null
                : request.rules().stream().map(MembershipFeesRequestMapper::toRule).toList();
        return new MembershipFeeTypeManagementPort.EditTypeCommand(request.name(), yearlyFee, rules);
    }

    static PaymentRuleInput toRule(AddPaymentRuleRequest request) {
        return new PaymentRuleInput(request.eventTypeId(), request.rankingShortName(),
                toValue(request.ruleType(), request.percentage(), request.fixedAmount(), request.fixedCurrency()));
    }

    static PaymentRuleValueInput toRuleValue(EditPaymentRuleRequest request) {
        return toValue(request.ruleType(), request.percentage(), request.fixedAmount(), request.fixedCurrency());
    }

    static PaymentRuleInput toRule(PaymentRuleRequest request) {
        return new PaymentRuleInput(request.eventTypeId(), request.rankingShortName(),
                toValue(request.ruleType(), request.percent(), request.fixedAmount(), request.fixedCurrency()));
    }

    static FeeSelectionCampaignManagementPort.PublishYearCommand toCommand(PublishYearRequest request) {
        return new FeeSelectionCampaignManagementPort.PublishYearCommand(request.year(), request.votingDeadline(),
                request.typeIds().stream().map(MembershipFeeTypeId::new).toList());
    }

    static FeeSelectionCampaignManagementPort.ChangeDeadlineCommand toCommand(ChangeDeadlineRequest request) {
        return new FeeSelectionCampaignManagementPort.ChangeDeadlineCommand(request.votingDeadline());
    }

    static FeeSelectionCampaignManagementPort.EditGroupSnapshotCommand toCommand(EditGroupSnapshotRequest request) {
        List<PaymentRuleInput> rules = request.rules() == null ? null
                : request.rules().stream().map(MembershipFeesRequestMapper::toRule).toList();
        return new FeeSelectionCampaignManagementPort.EditGroupSnapshotCommand(
                new MoneyInput(request.yearlyFeeAmount(), request.yearlyFeeCurrency()), rules);
    }

    private static PaymentRuleValueInput toValue(String ruleType, Integer percentage, BigDecimal fixedAmount,
                                                 String fixedCurrency) {
        return new PaymentRuleValueInput(ruleType, percentage,
                fixedAmount != null ? new MoneyInput(fixedAmount, fixedCurrency) : null);
    }
}
