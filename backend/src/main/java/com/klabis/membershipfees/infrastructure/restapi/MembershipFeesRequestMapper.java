package com.klabis.membershipfees.infrastructure.restapi;

import com.klabis.common.domain.Money;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.application.FeeSelectionCampaignManagementPort;
import com.klabis.membershipfees.application.MembershipFeeTypeManagementPort;
import com.klabis.membershipfees.application.PaymentRuleInput;
import com.klabis.membershipfees.application.PaymentRuleValueInput;

import java.util.List;

// Request DTOs are generated from the spec (see build.gradle.kts openApiModule("membershipfees")),
// so the request -> command mapping that used to live as instance methods on the
// hand-written DTOs now lives here. Rule shape and the meaning of absent rules are decided by the
// application; amount texts are already validated by @MoneyText.
final class MembershipFeesRequestMapper {

    private MembershipFeesRequestMapper() {
    }

    static MembershipFeeTypeManagementPort.CreateTypeCommand toCommand(CreateMembershipFeeTypeRequest request) {
        return new MembershipFeeTypeManagementPort.CreateTypeCommand(request.name(),
                toMoney(request.yearlyFee()));
    }

    static MembershipFeeTypeManagementPort.EditTypeCommand toCommand(EditMembershipFeeTypeRequest request) {
        List<PaymentRuleInput> rules = request.rules() == null ? null
                : request.rules().stream().map(MembershipFeesRequestMapper::toRule).toList();
        return new MembershipFeeTypeManagementPort.EditTypeCommand(request.name(), toMoney(request.yearlyFee()), rules);
    }

    static PaymentRuleInput toRule(AddPaymentRuleRequest request) {
        return new PaymentRuleInput(request.eventTypeId(), request.rankingShortName(),
                toValue(request.ruleType(), request.percentage(), request.fixedAmount()));
    }

    static PaymentRuleValueInput toRuleValue(EditPaymentRuleRequest request) {
        return toValue(request.ruleType(), request.percentage(), request.fixedAmount());
    }

    static PaymentRuleInput toRule(PaymentRuleRequest request) {
        return new PaymentRuleInput(request.eventTypeId(), request.rankingShortName(),
                toValue(request.ruleType(), request.percent(), request.fixedAmount()));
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
                toMoney(request.yearlyFee()), rules);
    }

    private static PaymentRuleValueInput toValue(String ruleType, Integer percentage, String fixedAmount) {
        return new PaymentRuleValueInput(ruleType, percentage, toMoney(fixedAmount));
    }

    private static Money toMoney(String text) {
        return text == null ? null : Money.parse(text);
    }
}
