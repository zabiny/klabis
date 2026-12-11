package com.klabis.groups.traininggroup.infrastructure;

import com.klabis.common.authorization.TargetRef;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.tagging.domain.TagFilter;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("TrainingGroupRelationshipSource")
class TrainingGroupRelationshipSourceTest {

    private final GroupsStub groups = new GroupsStub();
    private final TaggingPort tagging = mock(TaggingPort.class);
    private final Map<UUID, TagId> tagOfGroup = new HashMap<>();
    private final TrainingGroupRelationshipSource source = new TrainingGroupRelationshipSource(groups, tagging);

    TrainingGroupRelationshipSourceTest() {
        when(tagging.tagIds(argThat(filter -> filter != null && "TRAINING_GROUP".equals(filter.sourceKind())))).thenAnswer(invocation -> {
            Set<UUID> groupIds = invocation.<TagFilter>getArgument(0).sourceIdIn();
            return groupIds.stream().map(tagOfGroup::get).collect(Collectors.toSet());
        });
    }

    private static final MemberId TRAINER = memberId();
    private static final MemberId OTHER_TRAINER = memberId();

    private static MemberId memberId() {
        return new MemberId(UUID.randomUUID());
    }

    private TrainingGroup groupOf(MemberId trainer) {
        TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup("Žáci", trainer, new AgeRange(10, 12)));
        groups.save(group);
        tagOfGroup.put(group.getId().uuid(), TagId.generate());
        return group;
    }

    @Test
    @DisplayName("grants a trainer group ownership over the groups they train and over no other")
    void shouldGrantTrainerOverTrainedGroupsOnly() {
        TrainingGroup trained = groupOf(TRAINER);
        TrainingGroup coTrained = groupOf(OTHER_TRAINER);
        coTrained.addTrainer(TRAINER);
        groupOf(OTHER_TRAINER);

        var grants = source.grantsOf(TRAINER.toUserId());

        assertThat(grants).containsOnlyKeys(Authority.GROUPS_OWNER, Authority.TAGS_ASSIGN);
        assertThat(grants.get(Authority.GROUPS_OWNER)).containsExactlyInAnyOrder(
                TargetRef.group(trained.getId().uuid()), TargetRef.group(coTrained.getId().uuid()));
    }

    @Test
    @DisplayName("grants a trainer TAGS:ASSIGN over the tags of the groups they train and over no other tag")
    void shouldGrantTagAssignmentOverTagsOfTrainedGroupsOnly() {
        TrainingGroup trained = groupOf(TRAINER);
        TrainingGroup coTrained = groupOf(OTHER_TRAINER);
        coTrained.addTrainer(TRAINER);
        groupOf(OTHER_TRAINER);

        var grants = source.grantsOf(TRAINER.toUserId());

        assertThat(grants.get(Authority.TAGS_ASSIGN)).containsExactlyInAnyOrder(
                TargetRef.tag(tagOfGroup.get(trained.getId().uuid()).uuid()),
                TargetRef.tag(tagOfGroup.get(coTrained.getId().uuid()).uuid()));
    }

    @Test
    @DisplayName("grants a trainer EVENTS:REGISTER_MEMBER over the trainees of the groups they train and over no other member")
    void shouldGrantRegistrationOverTraineesOfTrainedGroupsOnly() {
        MemberId trainee = memberId();
        MemberId coTrainee = memberId();
        MemberId foreignTrainee = memberId();
        groupOf(TRAINER).addTrainee(trainee, PlacementKind.MANUAL_ADD, null);
        TrainingGroup coTrained = groupOf(OTHER_TRAINER);
        coTrained.addTrainer(TRAINER);
        coTrained.addTrainee(coTrainee, PlacementKind.MANUAL_ADD, null);
        groupOf(OTHER_TRAINER).addTrainee(foreignTrainee, PlacementKind.MANUAL_ADD, null);

        var grants = source.grantsOf(TRAINER.toUserId());

        assertThat(grants.get(Authority.EVENTS_REGISTER_MEMBER)).containsExactlyInAnyOrder(
                TargetRef.member(trainee.uuid()), TargetRef.member(coTrainee.uuid()));
        assertThat(grants).doesNotContainKey(Authority.EVENTS_MANAGE_REGISTRATIONS);
    }

    @Test
    @DisplayName("stops granting registration over a trainee moved out of the trained group")
    void shouldStopGrantingRegistrationOverMovedTrainee() {
        MemberId trainee = memberId();
        TrainingGroup trained = groupOf(TRAINER);
        trained.addTrainee(trainee, PlacementKind.MANUAL_ADD, null);
        TrainingGroup foreign = groupOf(OTHER_TRAINER);

        trained.removeMember(trainee);
        foreign.addTrainee(trainee, PlacementKind.MANUAL_ADD, null);

        assertThat(source.grantsOf(TRAINER.toUserId())).doesNotContainKey(Authority.EVENTS_REGISTER_MEMBER);
        assertThat(source.grantsOf(OTHER_TRAINER.toUserId()).get(Authority.EVENTS_REGISTER_MEMBER))
                .containsExactly(TargetRef.member(trainee.uuid()));
    }

    @Test
    @DisplayName("grants a trainee nothing")
    void shouldNotGrantTrainee() {
        MemberId trainee = memberId();
        TrainingGroup group = groupOf(TRAINER);
        group.addTrainee(trainee, PlacementKind.MANUAL_ADD, null);

        assertThat(source.grantsOf(trainee.toUserId())).isEmpty();
    }

    @Test
    @DisplayName("grants a removed trainer nothing")
    void shouldGrantNothingToRemovedTrainer() {
        TrainingGroup group = groupOf(TRAINER);
        group.addTrainer(OTHER_TRAINER);
        group.removeTrainer(TRAINER);

        assertThat(source.grantsOf(TRAINER.toUserId())).isEmpty();
        assertThat(source.grantsOf(OTHER_TRAINER.toUserId())).isNotEmpty();
    }

    @Test
    @DisplayName("grants nothing to a user who trains nothing")
    void shouldGrantNothingToNonTrainer() {
        groupOf(TRAINER);

        assertThat(source.grantsOf(new UserId(UUID.randomUUID()))).isEmpty();
    }

    private static class GroupsStub implements TrainingGroupRepository {

        private final List<TrainingGroup> stored = new ArrayList<>();

        @Override
        public TrainingGroup save(TrainingGroup group) {
            stored.add(group);
            return group;
        }

        @Override
        public Optional<TrainingGroup> findById(TrainingGroupId id) {
            return stored.stream().filter(group -> group.getId().equals(id)).findFirst();
        }

        @Override
        public List<TrainingGroup> findAll(TrainingGroupFilter filter) {
            return stored.stream()
                    .filter(group -> filter.trainerIs() == null || group.hasTrainer(filter.trainerIs()))
                    .toList();
        }

        @Override
        public Optional<TrainingGroup> findOne(TrainingGroupFilter filter) {
            return findAll(filter).stream().findFirst();
        }

        @Override
        public boolean exists(TrainingGroupFilter filter) {
            return !findAll(filter).isEmpty();
        }

        @Override
        public void delete(TrainingGroupId id) {
            stored.removeIf(group -> group.getId().equals(id));
        }
    }
}
