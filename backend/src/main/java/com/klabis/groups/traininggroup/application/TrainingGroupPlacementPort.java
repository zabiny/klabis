package com.klabis.groups.traininggroup.application;

import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.time.LocalDate;

@PrimaryPort
public interface TrainingGroupPlacementPort {

    /**
     * Places the new member into the training group whose age range covers their birth year this year, unless
     * they train it. Does nothing for a member who is already a trainee of any training group, so a repeated or
     * late delivery is harmless.
     */
    void placeNewMember(MemberId memberId, LocalDate dateOfBirth);

    /**
     * Places the active members of the group's age range who are in no training group yet. Does nothing
     * when the group no longer exists.
     */
    void placeInitialTrainees(TrainingGroupId groupId);
}
