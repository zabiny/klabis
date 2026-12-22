package com.klabis.membershipfees.application;

import com.klabis.common.domain.Money;
import com.klabis.membershipfees.FeeSelectionCampaignId;
import com.klabis.membershipfees.MembershipFeeGroupId;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.domain.FeeSelectionCampaign;
import com.klabis.membershipfees.domain.MembershipFeeGroup;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import java.time.LocalDate;
import java.util.List;

@PrimaryPort
public interface FeeSelectionCampaignManagementPort {

    record PublishYearCommand(int year, LocalDate votingDeadline, List<MembershipFeeTypeId> typeIds) {
        public PublishYearCommand {
            Assert.notNull(votingDeadline, "VotingDeadline is required");
            Assert.notEmpty(typeIds, "At least one type ID is required");
        }
    }

    record ChangeDeadlineCommand(LocalDate votingDeadline) {
        public ChangeDeadlineCommand {
            Assert.notNull(votingDeadline, "VotingDeadline is required");
        }
    }

    /**
     * @param rules {@code null} means no rules
     */
    record EditGroupSnapshotCommand(Money yearlyFee, @Nullable List<PaymentRuleInput> rules) {
        public EditGroupSnapshotCommand {
            Assert.notNull(yearlyFee, "YearlyFee is required");
            if (rules == null) {
                rules = List.of();
            }
        }
    }

    FeeSelectionCampaignId publishYear(PublishYearCommand command);

    FeeSelectionCampaign getPublication(FeeSelectionCampaignId id);

    /**
     * @param filter {@code null} lists all publications, like {@link CampaignStatusFilter#ALL}
     */
    List<FeeSelectionCampaign> listPublications(@Nullable CampaignStatusFilter filter);

    List<MembershipFeeGroup> listGroupsForYear(int year);

    MembershipFeeGroup getGroup(MembershipFeeGroupId id);

    void editGroupSnapshot(MembershipFeeGroupId id, EditGroupSnapshotCommand command);

    FeeSelectionCampaign changeDeadline(FeeSelectionCampaignId id, ChangeDeadlineCommand command);
}
