package com.klabis.groups.traininggroup.infrastructure;

import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.common.tagging.domain.TagFilter;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.users.UserId;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("TrainingGroupTagFollowerSource")
class TrainingGroupTagFollowerSourceTest {

    private static final MemberId TRAINER = new MemberId(UUID.randomUUID());
    private static final MemberId OTHER_TRAINER = new MemberId(UUID.randomUUID());

    private final GroupsStub groups = new GroupsStub();
    private final TaggingPort tagging = mock(TaggingPort.class);
    private final LegalGuardians legalGuardians = mock(LegalGuardians.class);
    private final Map<UUID, TagId> tagOfGroup = new HashMap<>();
    private final TrainingGroupTagFollowerSource source =
            new TrainingGroupTagFollowerSource(groups, tagging, legalGuardians);

    TrainingGroupTagFollowerSourceTest() {
        when(tagging.tagIds(argThat(filter -> filter != null && "TRAINING_GROUP".equals(filter.sourceKind())))).thenAnswer(invocation -> {
            Set<UUID> groupIds = invocation.<TagFilter>getArgument(0).sourceIdIn();
            return groupIds.stream().map(tagOfGroup::get).collect(Collectors.toSet());
        });
        when(legalGuardians.wardsOf(any())).thenReturn(Set.of());
    }

    private TrainingGroup group(MemberId trainer, MemberId... trainees) {
        TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup("Žáci", trainer, new AgeRange(10, 12)));
        for (MemberId trainee : trainees) {
            group.addTrainee(trainee, PlacementKind.MANUAL_ADD, null);
        }
        groups.save(group);
        tagOfGroup.put(group.getId().uuid(), TagId.generate());
        return group;
    }

    private TagId tagOf(TrainingGroup group) {
        return tagOfGroup.get(group.getId().uuid());
    }

    @Test
    @DisplayName("a trainee follows the tag of their group and of no other")
    void traineeFollowsOwnGroup() {
        MemberId trainee = new MemberId(UUID.randomUUID());
        TrainingGroup own = group(TRAINER, trainee);
        group(OTHER_TRAINER);

        assertThat(source.tagsFollowedBy(trainee.toUserId())).containsExactly(tagOf(own));
    }

    @Test
    @DisplayName("a trainer follows the tags of the groups they train")
    void trainerFollowsTrainedGroups() {
        TrainingGroup trained = group(TRAINER);
        TrainingGroup coTrained = group(OTHER_TRAINER);
        coTrained.addTrainer(TRAINER);
        group(OTHER_TRAINER);

        assertThat(source.tagsFollowedBy(TRAINER.toUserId()))
                .containsExactlyInAnyOrder(tagOf(trained), tagOf(coTrained));
    }

    @Test
    @DisplayName("a guardian without a member profile follows the tags of the groups of their wards")
    void guardianFollowsWardsGroups() {
        UserId guardian = new UserId(UUID.randomUUID());
        MemberId ward = new MemberId(UUID.randomUUID());
        MemberId otherWard = new MemberId(UUID.randomUUID());
        TrainingGroup wardsGroup = group(TRAINER, ward);
        TrainingGroup otherWardsGroup = group(TRAINER, otherWard);
        group(TRAINER);
        when(legalGuardians.wardsOf(guardian)).thenReturn(Set.of(ward, otherWard));

        assertThat(source.tagsFollowedBy(guardian))
                .containsExactlyInAnyOrder(tagOf(wardsGroup), tagOf(otherWardsGroup));
    }

    @Test
    @DisplayName("a member who is also a guardian follows own and wards' groups")
    void guardianMemberFollowsBoth() {
        MemberId member = new MemberId(UUID.randomUUID());
        MemberId ward = new MemberId(UUID.randomUUID());
        TrainingGroup own = group(TRAINER, member);
        TrainingGroup wardsGroup = group(TRAINER, ward);
        when(legalGuardians.wardsOf(member.toUserId())).thenReturn(Set.of(ward));

        assertThat(source.tagsFollowedBy(member.toUserId())).containsExactlyInAnyOrder(tagOf(own), tagOf(wardsGroup));
    }

    @Test
    @DisplayName("a user in no group follows nothing")
    void userInNoGroupFollowsNothing() {
        group(TRAINER, new MemberId(UUID.randomUUID()));

        assertThat(source.tagsFollowedBy(new UserId(UUID.randomUUID()))).isEmpty();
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
                    .filter(group -> filter.memberIs() == null || group.hasMember(filter.memberIs()))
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
