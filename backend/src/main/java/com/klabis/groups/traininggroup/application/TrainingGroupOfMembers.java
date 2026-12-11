package com.klabis.groups.traininggroup.application;

import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

@PrimaryPort
public interface TrainingGroupOfMembers {

    /**
     * Members who are in no training group are absent from the result.
     */
    Map<MemberId, TrainingGroupSummary> trainingGroupsOf(Collection<MemberId> memberIds);

    /**
     * Current trainees of the group; empty for an unknown group.
     */
    Set<MemberId> traineesOf(TrainingGroupId trainingGroupId);

    List<TrainingGroupSummary> allTrainingGroups();

    record TrainingGroupSummary(TrainingGroupId id, String name) {
    }
}
