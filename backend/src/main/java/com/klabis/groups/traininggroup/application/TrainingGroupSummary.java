package com.klabis.groups.traininggroup.application;

import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * @param trainers every trainer of the group, ordered by name
 */
public record TrainingGroupSummary(TrainingGroup group, List<Trainer> trainers) {

    /**
     * @param firstName {@code null} when the name cannot be resolved
     * @param lastName  {@code null} when the name cannot be resolved
     */
    public record Trainer(MemberId memberId, @Nullable String firstName, @Nullable String lastName) {
    }
}
