package com.klabis.membershipfees.application;

import com.klabis.membershipfees.FeeSelectionCampaignId;
import com.klabis.membershipfees.MembershipFeeGroupId;
import com.klabis.membershipfees.domain.*;
import com.klabis.finance.domain.Money;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
class FeeSelectionCampaignManagementService implements FeeSelectionCampaignManagementPort {

    private final FeeSelectionCampaignRepository publicationRepository;
    private final MembershipFeeGroupRepository groupRepository;
    private final MembershipFeeTypeRepository typeRepository;
    private final FeeYearStates feeYearStates;
    private final Clock clock;

    FeeSelectionCampaignManagementService(FeeSelectionCampaignRepository publicationRepository,
                                          MembershipFeeGroupRepository groupRepository,
                                          MembershipFeeTypeRepository typeRepository,
                                          FeeYearStates feeYearStates,
                                          Clock clock) {
        this.publicationRepository = publicationRepository;
        this.groupRepository = groupRepository;
        this.typeRepository = typeRepository;
        this.feeYearStates = feeYearStates;
        this.clock = clock;
    }

    @Transactional
    @Override
    public FeeSelectionCampaignId publishYear(PublishYearCommand command) {
        LocalDate today = LocalDate.now(clock);
        if (!command.votingDeadline().isAfter(today)) {
            throw DeadlineNotInFutureException.onStart(command.votingDeadline());
        }
        feeYearStates.activeCampaign().ifPresent(existing -> {
            throw new ActiveCampaignExistsException();
        });

        List<MembershipFeeType> types = command.typeIds().stream()
                .map(id -> typeRepository.findById(id)
                        .orElseThrow(() -> new MembershipFeeTypeNotFoundException(id)))
                .toList();

        FeeSelectionCampaign.FeeSelectionCampaignWithGroups result = FeeSelectionCampaign.publish(
                command.year(), command.votingDeadline(), types);

        for (MembershipFeeGroup group : result.groups()) {
            groupRepository.save(group);
        }

        return publicationRepository.save(result.publication()).getId();
    }

    @Transactional(readOnly = true)
    @Override
    public FeeSelectionCampaign getPublication(FeeSelectionCampaignId id) {
        return publicationRepository.findById(id)
                .orElseThrow(() -> new FeeSelectionCampaignNotFoundException(id));
    }

    @Transactional(readOnly = true)
    @Override
    public List<FeeSelectionCampaign> listPublications(@Nullable CampaignStatusFilter filter) {
        if (filter == CampaignStatusFilter.CLOSED) {
            return publicationRepository.findAll().stream()
                    .filter(c -> feeYearStates.of(c) != FeeYearState.OPEN)
                    .toList();
        }
        return publicationRepository.findAll();
    }

    @Transactional(readOnly = true)
    @Override
    public List<MembershipFeeGroup> listGroupsForYear(int year) {
        return groupRepository.findByYear(year);
    }

    @Transactional(readOnly = true)
    @Override
    public MembershipFeeGroup getGroup(MembershipFeeGroupId id) {
        return groupRepository.findById(id)
                .orElseThrow(() -> new MembershipFeeGroupNotFoundException(id));
    }

    @Transactional
    @Override
    public FeeSelectionCampaign changeDeadline(FeeSelectionCampaignId id, ChangeDeadlineCommand command) {
        FeeSelectionCampaign campaign = publicationRepository.findById(id)
                .orElseThrow(() -> new FeeSelectionCampaignNotFoundException(id));
        LocalDate today = LocalDate.now(clock);
        campaign.changeDeadline(command.votingDeadline(), today);
        return publicationRepository.save(campaign);
    }

    @Transactional
    @Override
    public void editGroupSnapshot(MembershipFeeGroupId id, EditGroupSnapshotCommand command) {
        Money yearlyFee = command.yearlyFee().toMoney();
        List<MembershipPaymentRule> rules = command.rules().stream().map(PaymentRuleInput::toRule).toList();
        MembershipFeeGroup group = groupRepository.findById(id)
                .orElseThrow(() -> new MembershipFeeGroupNotFoundException(id));
        group.editSnapshot(yearlyFee, rules);
        groupRepository.save(group);
    }
}
