package com.klabis.groups.traininggroup.application;

import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.Collection;
import java.util.Map;

@PrimaryPort
public interface TrainingGroupOfMembers {

    /**
     * Members who are in no training group are absent from the result.
     */
    Map<MemberId, TrainingGroupSummary> trainingGroupsOf(Collection<MemberId> memberIds);

    record TrainingGroupSummary(TrainingGroupId id, String name) {
    }
}
