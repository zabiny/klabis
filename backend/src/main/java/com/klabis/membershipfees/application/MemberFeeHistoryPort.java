package com.klabis.membershipfees.application;

import com.klabis.finance.domain.Money;
import com.klabis.members.MemberId;
import com.klabis.membershipfees.MembershipFeeGroupId;
import com.klabis.membershipfees.domain.AssignmentSource;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@PrimaryPort
public interface MemberFeeHistoryPort {

    record CurrentLevelInfo(
            @Nullable MembershipFeeGroupId groupId,
            @Nullable String name,
            @Nullable Money yearlyFee,
            boolean votingOpen,
            Optional<MembershipFeeGroupId> recommendedGroupId
    ) {}

    record LevelAssignment(
            int year,
            MembershipFeeGroupId groupId,
            String groupName,
            Money yearlyFee,
            LocalDate joinedAt,
            AssignmentSource source
    ) {}

    record FeeSummary(int year, CurrentLevelInfo level) {}

    CurrentLevelInfo getCurrentLevelInfo(MemberId memberId, int year);

    /**
     * The member's current level in the year of the active campaign.
     *
     * @throws FeeSelectionCampaignNotFoundException when no campaign is active
     */
    FeeSummary getFeeSummary(MemberId memberId);

    List<LevelAssignment> getLevelHistory(MemberId memberId);
}
