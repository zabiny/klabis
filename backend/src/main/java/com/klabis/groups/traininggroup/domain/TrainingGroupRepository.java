package com.klabis.groups.traininggroup.domain;

import org.jmolecules.architecture.hexagonal.SecondaryPort;
import com.klabis.groups.traininggroup.TrainingGroupId;

import java.util.List;
import java.util.Optional;

@SecondaryPort
public interface TrainingGroupRepository {

    TrainingGroup save(TrainingGroup group);

    Optional<TrainingGroup> findById(TrainingGroupId id);

    List<TrainingGroup> findAll(TrainingGroupFilter filter);

    Optional<TrainingGroup> findOne(TrainingGroupFilter filter);

    boolean exists(TrainingGroupFilter filter);

    void delete(TrainingGroupId id);

    default TrainingGroups loadAll() {
        return TrainingGroups.of(findAll(TrainingGroupFilter.all()));
    }
}
