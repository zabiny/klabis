package com.klabis.membershipfees.application;

import com.klabis.members.MemberId;
import com.klabis.membershipfees.MembershipFeeGroupId;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.domain.FeeYearState;
import com.klabis.membershipfees.domain.MembershipFeeGroup;
import com.klabis.membershipfees.domain.MembershipFeeGroupRepository;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
class MemberFeeHistoryService implements MemberFeeHistoryPort {

    private final MembershipFeeGroupRepository groupRepository;
    private final FeeYearStates feeYearStates;

    MemberFeeHistoryService(MembershipFeeGroupRepository groupRepository,
                             FeeYearStates feeYearStates) {
        this.groupRepository = groupRepository;
        this.feeYearStates = feeYearStates;
    }

    @Transactional(readOnly = true)
    @Override
    public FeeSummary getFeeSummary(MemberId memberId) {
        int year = feeYearStates.activeCampaign()
                .orElseThrow(FeeSelectionCampaignNotFoundException::new)
                .getYear();
        return new FeeSummary(year, getCurrentLevelInfo(memberId, year));
    }

    @Transactional(readOnly = true)
    @Override
    public CurrentLevelInfo getCurrentLevelInfo(MemberId memberId, int year) {
        Optional<MembershipFeeGroup> currentGroup = groupRepository.findByMemberAndYear(memberId, year);
        boolean votingOpen = feeYearStates.ofYear(year)
                .map(state -> state == FeeYearState.OPEN)
                .orElse(false);

        if (currentGroup.isPresent()) {
            MembershipFeeGroup group = currentGroup.get();
            return new CurrentLevelInfo(
                    group.getId(), group.getName(), group.getYearlyFeeSnapshot(),
                    votingOpen, Optional.empty());
        }

        Optional<MembershipFeeGroupId> recommended = votingOpen
                ? getRecommendedTypeForYear(memberId, year)
                        .flatMap(typeId -> findPublishedGroup(year, typeId))
                : Optional.empty();

        return new CurrentLevelInfo(null, null, null, votingOpen, recommended);
    }

    private Optional<MembershipFeeGroupId> findPublishedGroup(int year, MembershipFeeTypeId typeId) {
        return groupRepository.findByYear(year).stream()
                .filter(group -> group.getSourceTypeId().equals(typeId))
                .map(MembershipFeeGroup::getId)
                .findFirst();
    }

    private Optional<MembershipFeeTypeId> getRecommendedTypeForYear(MemberId memberId, int year) {
        return groupRepository.findByMemberAndYear(memberId, year - 1)
                .map(MembershipFeeGroup::getSourceTypeId)
                .filter(lastYearTypeId -> groupRepository.existsByYearAndSourceTypeId(year, lastYearTypeId));
    }

    @Transactional(readOnly = true)
    @Override
    public List<LevelAssignment> getLevelHistory(MemberId memberId) {
        return groupRepository.findByMember(memberId).stream()
                .sorted(Comparator.comparingInt(MembershipFeeGroup::getYear).reversed())
                .map(group -> toAssignment(memberId, group))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .toList();
    }

    private Optional<LevelAssignment> toAssignment(MemberId memberId, MembershipFeeGroup group) {
        return group.getMemberships().stream()
                .filter(m -> m.memberId().equals(memberId))
                .findFirst()
                .map(m -> new LevelAssignment(group.getYear(), group.getId(), group.getName(),
                        group.getYearlyFeeSnapshot(), m.joinedAt(), m.source()));
    }

}
