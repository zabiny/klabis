package com.klabis.groups.traininggroup.application;

import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class InMemoryTrainingGroupRepository implements TrainingGroupRepository {

    private final Map<TrainingGroupId, TrainingGroup> groups = new LinkedHashMap<>();
    private final List<TrainingGroup> savedGroups = new ArrayList<>();

    /** Stores groups as already existing: they do not appear in {@link #savedGroups()}. */
    public void given(TrainingGroup... existing) {
        for (TrainingGroup group : existing) {
            groups.put(group.getId(), copyOf(group));
        }
    }

    public List<TrainingGroup> savedGroups() {
        return List.copyOf(savedGroups);
    }

    @Override
    public TrainingGroup save(TrainingGroup group) {
        groups.put(group.getId(), copyOf(group));
        savedGroups.add(group);
        return group;
    }

    @Override
    public Optional<TrainingGroup> findById(TrainingGroupId id) {
        return Optional.ofNullable(groups.get(id)).map(InMemoryTrainingGroupRepository::copyOf);
    }

    @Override
    public List<TrainingGroup> findAll(TrainingGroupFilter filter) {
        if (filter.memberIs() != null && filter.trainerIs() != null) {
            throw new UnsupportedOperationException(
                    "Combining memberIs and trainerIs in a single filter is not supported");
        }
        return groups.values().stream()
                .filter(g -> filter.memberIs() == null || g.hasMember(filter.memberIs()))
                .filter(g -> filter.trainerIs() == null || g.hasTrainer(filter.trainerIs()))
                .map(InMemoryTrainingGroupRepository::copyOf)
                .toList();
    }

    @Override
    public Optional<TrainingGroup> findOne(TrainingGroupFilter filter) {
        List<TrainingGroup> found = findAll(filter);
        if (found.size() > 1) {
            throw new IllegalStateException(
                    "findOne expected at most 1 result but filter matched " + found.size() + " rows");
        }
        return found.stream().findFirst();
    }

    @Override
    public boolean exists(TrainingGroupFilter filter) {
        return !findAll(filter).isEmpty();
    }

    @Override
    public void delete(TrainingGroupId id) {
        groups.remove(id);
    }

    private static TrainingGroup copyOf(TrainingGroup group) {
        return TrainingGroup.reconstruct(group.getId(), group.getName(), Set.copyOf(group.getTrainers()),
                Set.copyOf(group.getMembers()), group.getAgeRange(), group.getAuditMetadata());
    }
}
