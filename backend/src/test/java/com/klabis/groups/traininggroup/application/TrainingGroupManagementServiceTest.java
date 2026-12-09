package com.klabis.groups.traininggroup.application;

import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.groups.domain.GroupNotFoundException;
import com.klabis.common.groups.domain.OwnerCannotBeMemberException;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.users.UserId;
import com.klabis.groups.MemberMovedBetweenTrainingGroupsEvent;
import com.klabis.groups.MemberPlacedInTrainingGroupEvent;
import com.klabis.groups.PlacementKind;
import com.klabis.groups.TrainingGroupId;
import com.klabis.groups.traininggroup.TrainingGroupTagSource;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("TrainingGroupManagementService")
@ExtendWith(MockitoExtension.class)
class TrainingGroupManagementServiceTest {

    private static final MemberId TRAINER = new MemberId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final MemberId TRAINER_2 = new MemberId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final TrainingGroupId GROUP_ID = new TrainingGroupId(UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc"));

    @Mock
    private TrainingGroupRepository trainingGroupRepository;

    @Mock
    private TaggingPort taggingPort;

    private TrainingGroupManagementService service;

    @BeforeEach
    void setUp() {
        service = new TrainingGroupManagementService(trainingGroupRepository, taggingPort);
    }

    @Test
    @DisplayName("findTrainingGroupOfMember() should look up the group the member belongs to")
    void shouldFindTrainingGroupOfMember() {
        TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));
        when(trainingGroupRepository.findOne(TrainingGroupFilter.all().withMemberIs(TRAINER_2)))
                .thenReturn(Optional.of(group));

        assertThat(service.findTrainingGroupOfMember(TRAINER_2)).contains(group);
    }

    @Nested
    @DisplayName("createTrainingGroup()")
    class CreateTrainingGroupMethod {

        @Test
        @DisplayName("should save group when no overlapping age range exists")
        void shouldSaveGroupWhenNoOverlappingRangeExists() {
            AgeRange newRange = new AgeRange(10, 18);
            TrainingGroup.CreateTrainingGroup command =
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, newRange);
            TrainingGroup expected = TrainingGroup.create(command);
            when(trainingGroupRepository.exists(any(TrainingGroupFilter.class))).thenReturn(false);
            when(trainingGroupRepository.save(any())).thenReturn(expected);

            TrainingGroup result = service.createTrainingGroup(command);

            assertThat(result).isNotNull();
            verify(trainingGroupRepository).save(any(TrainingGroup.class));
        }

        @Test
        @DisplayName("should define a tag named after the group for events and calendar items")
        void shouldDefineTagOfGroup() {
            TrainingGroup.CreateTrainingGroup command =
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18));
            when(trainingGroupRepository.exists(any(TrainingGroupFilter.class))).thenReturn(false);
            when(trainingGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            TrainingGroup created = service.createTrainingGroup(command);

            verify(taggingPort).defineTag(TrainingGroupTagSource.of(created.getId()), "Juniors",
                    Set.of(TaggableType.EVENT, TaggableType.CALENDAR_ITEM));
        }

        @Test
        @DisplayName("should create group with specified trainer")
        void shouldCreateGroupWithTrainer() {
            AgeRange newRange = new AgeRange(10, 18);
            TrainingGroup.CreateTrainingGroup command =
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, newRange);

            when(trainingGroupRepository.exists(any(TrainingGroupFilter.class))).thenReturn(false);
            when(trainingGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.createTrainingGroup(command);

            ArgumentCaptor<TrainingGroup> captor = ArgumentCaptor.forClass(TrainingGroup.class);
            verify(trainingGroupRepository).save(captor.capture());
            assertThat(captor.getValue().getTrainers()).containsExactly(TRAINER);
        }

        @Test
        @DisplayName("should throw OverlappingAgeRangeException when existing group has overlapping range")
        void shouldThrowWhenAgeRangeOverlapsExistingGroup() {
            when(trainingGroupRepository.exists(any(TrainingGroupFilter.class))).thenReturn(true);

            AgeRange overlappingRange = new AgeRange(15, 25);
            TrainingGroup.CreateTrainingGroup command =
                    new TrainingGroup.CreateTrainingGroup("New Group", TRAINER, overlappingRange);

            assertThatThrownBy(() -> service.createTrainingGroup(command))
                    .isInstanceOf(AgeRange.OverlappingAgeRangeException.class);
        }
    }

    @Nested
    @DisplayName("updateTrainingGroup()")
    class UpdateTrainingGroupMethod {

        @Test
        @DisplayName("should update name when name patch field is provided")
        void shouldUpdateNameWhenProvided() {
            TrainingGroup group = TrainingGroup.reconstruct(
                    GROUP_ID, "Juniors", Set.of(TRAINER), Set.of(), new AgeRange(10, 18), null);
            when(trainingGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(trainingGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            UpdateTrainingGroupCommand command = UpdateTrainingGroupCommandBuilder
                    .builder(UpdateTrainingGroupCommand.from(group))
                    .name("Seniors")
                    .build();

            TrainingGroup result = service.updateTrainingGroup(GROUP_ID, command);

            assertThat(result.getName()).isEqualTo("Seniors");
            verify(trainingGroupRepository).save(group);
            verify(taggingPort).renameTagOf(TrainingGroupTagSource.of(GROUP_ID), "Seniors");
        }

        @Test
        @DisplayName("should update age range when both minAge and maxAge are provided")
        void shouldUpdateAgeRangeWhenBothProvided() {
            TrainingGroup group = TrainingGroup.reconstruct(
                    GROUP_ID, "Juniors", Set.of(TRAINER), Set.of(), new AgeRange(10, 18), null);
            when(trainingGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(trainingGroupRepository.exists(any(TrainingGroupFilter.class))).thenReturn(false);
            when(trainingGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            UpdateTrainingGroupCommand command = UpdateTrainingGroupCommandBuilder
                    .builder(UpdateTrainingGroupCommand.from(group))
                    .ageRange(new AgeRange(5, 12))
                    .build();

            TrainingGroup result = service.updateTrainingGroup(GROUP_ID, command);

            assertThat(result.getAgeRange()).isEqualTo(new AgeRange(5, 12));
        }

        @Test
        @DisplayName("should throw OverlappingAgeRangeException when new age range overlaps another group")
        void shouldThrowWhenNewAgeRangeOverlapsAnotherGroup() {
            TrainingGroup groupToUpdate = TrainingGroup.reconstruct(
                    GROUP_ID, "Juniors", Set.of(TRAINER), Set.of(), new AgeRange(10, 18), null);

            when(trainingGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(groupToUpdate));
            when(trainingGroupRepository.exists(any(TrainingGroupFilter.class))).thenReturn(true);

            UpdateTrainingGroupCommand command = UpdateTrainingGroupCommandBuilder
                    .builder(UpdateTrainingGroupCommand.from(groupToUpdate))
                    .ageRange(new AgeRange(18, 25))
                    .build();

            assertThatThrownBy(() -> service.updateTrainingGroup(GROUP_ID, command))
                    .isInstanceOf(AgeRange.OverlappingAgeRangeException.class);
        }

        @Test
        @DisplayName("should replace trainers when trainers patch field is provided")
        void shouldReplaceTrainersWhenProvided() {
            TrainingGroup group = TrainingGroup.reconstruct(
                    GROUP_ID, "Juniors", Set.of(TRAINER), Set.of(), new AgeRange(10, 18), null);
            when(trainingGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(trainingGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            UpdateTrainingGroupCommand command = UpdateTrainingGroupCommandBuilder
                    .builder(UpdateTrainingGroupCommand.from(group))
                    .trainers(Set.of(TRAINER_2))
                    .build();

            TrainingGroup result = service.updateTrainingGroup(GROUP_ID, command);

            assertThat(result.getTrainers()).containsExactly(TRAINER_2);
        }

        @Test
        @DisplayName("should apply all provided fields atomically")
        void shouldApplyAllProvidedFieldsAtomically() {
            TrainingGroup group = TrainingGroup.reconstruct(
                    GROUP_ID, "Juniors", Set.of(TRAINER), Set.of(), new AgeRange(10, 18), null);
            when(trainingGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(trainingGroupRepository.exists(any(TrainingGroupFilter.class))).thenReturn(false);
            when(trainingGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            UpdateTrainingGroupCommand command = UpdateTrainingGroupCommandBuilder
                    .builder(UpdateTrainingGroupCommand.from(group))
                    .name("Updated Juniors")
                    .ageRange(new AgeRange(8, 14))
                    .trainers(Set.of(TRAINER_2))
                    .build();

            TrainingGroup result = service.updateTrainingGroup(GROUP_ID, command);

            assertThat(result.getName()).isEqualTo("Updated Juniors");
            assertThat(result.getAgeRange()).isEqualTo(new AgeRange(8, 14));
            assertThat(result.getTrainers()).containsExactly(TRAINER_2);
        }

        @Test
        @DisplayName("should leave group unchanged when no fields are provided")
        void shouldLeaveGroupUnchangedWhenNoFieldsProvided() {
            TrainingGroup group = TrainingGroup.reconstruct(
                    GROUP_ID, "Juniors", Set.of(TRAINER), Set.of(), new AgeRange(10, 18), null);
            when(trainingGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));
            when(trainingGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            UpdateTrainingGroupCommand command = UpdateTrainingGroupCommand.from(group);

            TrainingGroup result = service.updateTrainingGroup(GROUP_ID, command);

            assertThat(result.getName()).isEqualTo("Juniors");
            assertThat(result.getAgeRange()).isEqualTo(new AgeRange(10, 18));
            assertThat(result.getTrainers()).containsExactly(TRAINER);
        }

        @Test
        @DisplayName("should throw GroupNotFoundException when training group does not exist")
        void shouldThrowWhenGroupNotFound() {
            when(trainingGroupRepository.findById(GROUP_ID)).thenReturn(Optional.empty());

            UpdateTrainingGroupCommand command = new UpdateTrainingGroupCommand(
                    "New Name", new AgeRange(10, 18), Set.of(TRAINER));

            assertThatThrownBy(() -> service.updateTrainingGroup(GROUP_ID, command))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("deleteTrainingGroup()")
    class DeleteTrainingGroupMethod {

        @Test
        @DisplayName("should delete group when it exists")
        void shouldDeleteGroupWhenExists() {
            TrainingGroup group = TrainingGroup.reconstruct(
                    GROUP_ID, "Juniors", Set.of(TRAINER), Set.of(), new AgeRange(10, 18), null);
            when(trainingGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(group));

            service.deleteTrainingGroup(GROUP_ID);

            verify(trainingGroupRepository).delete(GROUP_ID);
            verify(taggingPort).removeTagOf(TrainingGroupTagSource.of(GROUP_ID));
        }

        @Test
        @DisplayName("should throw GroupNotFoundException when training group does not exist")
        void shouldThrowWhenGroupNotFound() {
            when(trainingGroupRepository.findById(GROUP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.deleteTrainingGroup(GROUP_ID))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("addMemberToTrainingGroup() — manual path")
    class AddMemberToTrainingGroupMethod {

        private static final MemberId MEMBER = new MemberId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
        private static final TrainingGroupId OTHER_GROUP_ID = new TrainingGroupId(UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd"));

        @Test
        @DisplayName("7.1 should throw MemberAlreadyInTrainingGroupException when member is already a trainee of another training group")
        void shouldThrowWhenMemberIsAlreadyTraineeOfAnotherGroup() {
            TrainingGroup conflictingGroup = TrainingGroup.reconstruct(
                    OTHER_GROUP_ID, "Seniors", Set.of(TRAINER),
                    Set.of(GroupMembership.of(MEMBER)),
                    new AgeRange(19, 30), null);

            when(trainingGroupRepository.findOne(any(TrainingGroupFilter.class))).thenReturn(Optional.of(conflictingGroup));

            assertThatThrownBy(() -> service.addMemberToTrainingGroup(GROUP_ID, MEMBER, TRAINER.toUserId()))
                    .isInstanceOf(MemberAlreadyInTrainingGroupException.class);
        }

        @Test
        @DisplayName("7.2 should succeed when member is not a trainee of any training group")
        void shouldSucceedWhenMemberIsNotTraineeAnywhere() {
            TrainingGroup targetGroup = TrainingGroup.reconstruct(
                    GROUP_ID, "Juniors", Set.of(TRAINER), Set.of(), new AgeRange(10, 18), null);

            when(trainingGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(targetGroup));
            when(trainingGroupRepository.findOne(any(TrainingGroupFilter.class))).thenReturn(Optional.empty());
            when(trainingGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.addMemberToTrainingGroup(GROUP_ID, MEMBER, TRAINER.toUserId());

            verify(trainingGroupRepository).save(any(TrainingGroup.class));
        }

        @Test
        @DisplayName("should register a MANUAL_ADD placement event carrying the acting user")
        void shouldRegisterPlacementEventWithActor() {
            TrainingGroup targetGroup = TrainingGroup.reconstruct(
                    GROUP_ID, "Juniors", Set.of(TRAINER), Set.of(), new AgeRange(10, 18), null);
            UserId actor = TRAINER.toUserId();

            when(trainingGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(targetGroup));
            when(trainingGroupRepository.findOne(any(TrainingGroupFilter.class))).thenReturn(Optional.empty());
            when(trainingGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.addMemberToTrainingGroup(GROUP_ID, MEMBER, actor);

            ArgumentCaptor<TrainingGroup> saved = ArgumentCaptor.forClass(TrainingGroup.class);
            verify(trainingGroupRepository).save(saved.capture());
            assertThat(saved.getValue().getDomainEvents())
                    .filteredOn(MemberPlacedInTrainingGroupEvent.class::isInstance)
                    .map(MemberPlacedInTrainingGroupEvent.class::cast)
                    .singleElement()
                    .satisfies(event -> {
                        assertThat(event.kind()).isEqualTo(PlacementKind.MANUAL_ADD);
                        assertThat(event.member()).isEqualTo(MEMBER);
                        assertThat(event.actor()).isEqualTo(actor);
                    });
        }

        @Test
        @DisplayName("7.3 should succeed when member is a trainer of another training group but not a trainee anywhere")
        void shouldSucceedWhenMemberIsOnlyTrainerElsewhere() {
            // MEMBER is a trainer (owner) of OTHER_GROUP — findGroupForMember queries the members table (trainees only)
            // so it returns empty, meaning the trainer exemption works automatically via the existing query semantics
            TrainingGroup targetGroup = TrainingGroup.reconstruct(
                    GROUP_ID, "Juniors", Set.of(TRAINER), Set.of(), new AgeRange(10, 18), null);

            when(trainingGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(targetGroup));
            when(trainingGroupRepository.findOne(any(TrainingGroupFilter.class))).thenReturn(Optional.empty());
            when(trainingGroupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.addMemberToTrainingGroup(GROUP_ID, MEMBER, TRAINER.toUserId());

            verify(trainingGroupRepository).save(any(TrainingGroup.class));
        }

        @Test
        @DisplayName("7.4 should reject adding a trainer of this very group as its trainee")
        void shouldRejectTrainerOfThisGroup() {
            TrainingGroup targetGroup = TrainingGroup.reconstruct(
                    GROUP_ID, "Juniors", Set.of(TRAINER, MEMBER), Set.of(), new AgeRange(10, 18), null);

            when(trainingGroupRepository.findOne(any(TrainingGroupFilter.class))).thenReturn(Optional.empty());
            when(trainingGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(targetGroup));

            assertThatThrownBy(() -> service.addMemberToTrainingGroup(GROUP_ID, MEMBER, TRAINER.toUserId()))
                    .isInstanceOf(OwnerCannotBeMemberException.class);
            verify(trainingGroupRepository, never()).save(any(TrainingGroup.class));
        }
    }

    @Nested
    @DisplayName("moveTrainingGroupMember()")
    class MoveTrainingGroupMemberMethod {

        private static final MemberId MEMBER = new MemberId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
        private static final TrainingGroupId TARGET_ID = new TrainingGroupId(UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd"));

        private TrainingGroup from;
        private TrainingGroup to;

        @BeforeEach
        void setUp() {
            from = TrainingGroup.reconstruct(GROUP_ID, "Dorost", Set.of(TRAINER),
                    Set.of(GroupMembership.of(MEMBER)), new AgeRange(13, 15), null);
            to = TrainingGroup.reconstruct(TARGET_ID, "Žáci", Set.of(TRAINER_2), Set.of(), new AgeRange(10, 12), null);
            lenient().when(trainingGroupRepository.findById(GROUP_ID)).thenReturn(Optional.of(from));
            lenient().when(trainingGroupRepository.findById(TARGET_ID)).thenReturn(Optional.of(to));
        }

        @Test
        @DisplayName("should take the member out of the old group and place them in the target group")
        void shouldMoveMember() {
            service.moveTrainingGroupMember(GROUP_ID, MEMBER, TARGET_ID, TRAINER.toUserId());

            assertThat(from.hasMember(MEMBER)).isFalse();
            assertThat(to.hasMember(MEMBER)).isTrue();
            verify(trainingGroupRepository).save(from);
            verify(trainingGroupRepository).save(to);
            assertThat(to.getDomainEvents())
                    .singleElement()
                    .isInstanceOfSatisfying(MemberMovedBetweenTrainingGroupsEvent.class, event -> {
                        assertThat(event.actor()).isEqualTo(TRAINER.toUserId());
                        assertThat(event.member()).isEqualTo(MEMBER);
                        assertThat(event.group()).isEqualTo(TARGET_ID);
                        assertThat(event.previousGroup()).isEqualTo(GROUP_ID);
                    });
        }

        @Test
        @DisplayName("should reject moving to the same group")
        void shouldRejectSameGroup() {
            assertThatThrownBy(() -> service.moveTrainingGroupMember(GROUP_ID, MEMBER, GROUP_ID, TRAINER.toUserId()))
                    .isInstanceOf(IllegalArgumentException.class);
            verify(trainingGroupRepository, never()).save(any(TrainingGroup.class));
        }

        @Test
        @DisplayName("should reject a target that is not a training group")
        void shouldRejectUnknownTarget() {
            TrainingGroupId notTraining = new TrainingGroupId(UUID.randomUUID());
            when(trainingGroupRepository.findById(notTraining)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.moveTrainingGroupMember(GROUP_ID, MEMBER, notTraining, TRAINER.toUserId()))
                    .isInstanceOf(IllegalArgumentException.class);
            verify(trainingGroupRepository, never()).save(any(TrainingGroup.class));
        }
    }
}
