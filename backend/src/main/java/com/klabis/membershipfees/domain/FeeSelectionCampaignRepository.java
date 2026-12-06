package com.klabis.membershipfees.domain;

import com.klabis.membershipfees.FeeSelectionCampaignId;
import org.jmolecules.ddd.annotation.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FeeSelectionCampaignRepository {

    FeeSelectionCampaign save(FeeSelectionCampaign publication);

    Optional<FeeSelectionCampaign> findById(FeeSelectionCampaignId id);

    Optional<FeeSelectionCampaign> findByYear(int year);

    List<FeeSelectionCampaign> findAll();

    /**
     * Returns the active campaign (one whose voting deadline has not passed yet),
     * i.e. votingDeadline >= today.
     */
    java.util.Optional<FeeSelectionCampaign> findActive(java.time.LocalDate today);
}
