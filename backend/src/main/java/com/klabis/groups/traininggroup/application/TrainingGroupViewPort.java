package com.klabis.groups.traininggroup.application;

import com.klabis.common.users.UserId;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;

import java.util.List;

@PrimaryPort
public interface TrainingGroupViewPort {

    /**
     * Groups the acting user may list: all of them for {@code GROUPS:TRAINING}, otherwise the ones they train.
     *
     * @throws com.klabis.common.exceptions.InsufficientAuthorityException when the user may list none
     */
    List<TrainingGroup> listTrainingGroups();

    /**
     * Whether {@link #listTrainingGroups()} would list at least one group.
     */
    boolean mayListTrainingGroups();

    /**
     * Group detail as seen by the viewer: the full view for {@code GROUPS:TRAINING} and the trainers of the
     * group, the limited view for its trainees and for legal guardians of its trainees.
     *
     * <p>{@code viewer} and {@code viewerMember} must be the acting (authenticated) user: the authority checks read
     * the SecurityContext, while the trainer, trainee and guardian checks trust the identity passed in.
     *
     * @param viewer       the acting user
     * @param viewerMember the acting user's member profile, {@code null} when they have none
     * @throws com.klabis.common.groups.domain.GroupNotFoundException     when the group does not exist
     * @throws com.klabis.common.exceptions.InsufficientAuthorityException when the viewer may not see the group
     */
    TrainingGroupDetail getTrainingGroupDetail(TrainingGroupId id, UserId viewer, @Nullable MemberId viewerMember);

    /**
     * Groups a trainee of {@code from} can be moved to: every other group the trainee does not train.
     */
    List<TrainingGroup> moveTargets(TrainingGroupId from, MemberId trainee);

    /**
     * Members who can be added as a trainee of the group, as select options. Authorization of the caller is left to
     * the caller.
     *
     * @throws com.klabis.common.groups.domain.GroupNotFoundException when the group does not exist
     */
    List<Members.MemberOption> listTraineeCandidates(TrainingGroupId id);

    /**
     * Members who can be added as a trainer of the group, as select options; trainees of the group are included.
     * Authorization of the caller is left to the caller.
     *
     * @throws com.klabis.common.groups.domain.GroupNotFoundException when the group does not exist
     */
    List<Members.MemberOption> listTrainerCandidates(TrainingGroupId id);
}
