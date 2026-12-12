package com.klabis.membershipfees.domain;

import org.jmolecules.architecture.hexagonal.SecondaryPort;
import com.klabis.membershipfees.FeeSelectionCampaignId;
import org.jmolecules.ddd.annotation.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@SecondaryPort
public interface FeeSelectionCampaignRepository {

    FeeSelectionCampaign save(FeeSelectionCampaign publication);

    Optional<FeeSelectionCampaign> findById(FeeSelectionCampaignId id);

    Optional<FeeSelectionCampaign> findByYear(int year);

    List<FeeSelectionCampaign> findAll();
}
