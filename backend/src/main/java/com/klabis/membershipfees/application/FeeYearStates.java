package com.klabis.membershipfees.application;

import com.klabis.membershipfees.domain.FeeSelectionCampaign;
import com.klabis.membershipfees.domain.FeeSelectionCampaignRepository;
import com.klabis.membershipfees.domain.FeeYearState;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;

@Component
public class FeeYearStates {

    private final FeeSelectionCampaignRepository campaignRepository;
    private final Clock clock;

    FeeYearStates(FeeSelectionCampaignRepository campaignRepository, Clock clock) {
        this.campaignRepository = campaignRepository;
        this.clock = clock;
    }

    public FeeYearState of(FeeSelectionCampaign campaign) {
        Assert.notNull(campaign, "Campaign is required");
        return campaign.stateOn(LocalDate.now(clock));
    }

    public Optional<FeeYearState> ofYear(int year) {
        return campaignRepository.findByYear(year).map(this::of);
    }

    public Optional<FeeSelectionCampaign> activeCampaign() {
        return campaignRepository.findAll().stream()
                .filter(campaign -> of(campaign) == FeeYearState.OPEN)
                .findFirst();
    }
}
