package com.klabis.groups.traininggroup.application;

import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.time.LocalDate;

@PrimaryPort
public interface TrainingGroupPlacementPort {

    /**
     * Places the new member into every training group whose age range covers their birth year this year.
     * Repeated delivery is harmless: a member already placed, or training the group, is skipped.
     */
    void placeNewMember(MemberId memberId, LocalDate dateOfBirth);

    /**
     * Places the active members of the group's age range who are in no training group yet. Does nothing
     * when the group no longer exists.
     */
    void placeInitialTrainees(TrainingGroupId groupId);
}
