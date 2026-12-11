package com.klabis.groups.traininggroup.application;

import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
class TrainingGroupOfMembersService implements TrainingGroupOfMembers {

    private final TrainingGroupRepository trainingGroupRepository;

    TrainingGroupOfMembersService(TrainingGroupRepository trainingGroupRepository) {
        this.trainingGroupRepository = trainingGroupRepository;
    }

    @Transactional(readOnly = true)
    @Override
    public Map<MemberId, TrainingGroupSummary> trainingGroupsOf(Collection<MemberId> memberIds) {
        Set<MemberId> wanted = Set.copyOf(memberIds);
        Map<MemberId, TrainingGroupSummary> result = new HashMap<>();
        for (TrainingGroup group : trainingGroupRepository.findAll(TrainingGroupFilter.all())) {
            TrainingGroupSummary summary = toSummary(group);
            for (GroupMembership<MemberId> membership : group.getMembers()) {
                if (wanted.contains(membership.memberId())) {
                    result.put(membership.memberId(), summary);
                }
            }
        }
        return Map.copyOf(result);
    }

    @Transactional(readOnly = true)
    @Override
    public Set<MemberId> traineesOf(TrainingGroupId trainingGroupId) {
        return trainingGroupRepository.findById(trainingGroupId)
                .map(group -> group.getMembers().stream()
                        .map(GroupMembership::memberId)
                        .collect(Collectors.toUnmodifiableSet()))
                .orElse(Set.of());
    }

    @Transactional(readOnly = true)
    @Override
    public List<TrainingGroupSummary> allTrainingGroups() {
        return trainingGroupRepository.findAll(TrainingGroupFilter.all()).stream()
                .map(TrainingGroupOfMembersService::toSummary)
                .toList();
    }

    private static TrainingGroupSummary toSummary(TrainingGroup group) {
        return new TrainingGroupSummary(group.getId(), group.getName());
    }
}
