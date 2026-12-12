package com.klabis.groups.traininggroup.application;

import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * @param fullView              the viewer sees age range and trainees; otherwise only name and trainers
 * @param hasTrainingAuthority  the viewer holds {@code GROUPS:TRAINING}
 * @param trainees              empty unless {@code fullView}
 */
public record TrainingGroupDetail(TrainingGroup group, boolean fullView, boolean hasTrainingAuthority,
                                  List<Trainee> trainees) {

    /**
     * @param ageThisYear     {@code null} when the birth date is unknown
     * @param outsideAgeRange {@code null} when the birth date is unknown
     */
    public record Trainee(MemberId memberId, @Nullable String firstName, @Nullable String lastName,
                          @Nullable Integer ageThisYear, @Nullable Boolean outsideAgeRange, Instant joinedAt) {
    }
}
