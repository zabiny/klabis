package com.klabis.groups.traininggroup.application;

import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.groups.domain.GroupNotFoundException;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.users.UserId;
import com.klabis.groups.traininggroup.*;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@DisplayName("TrainingGroupManagementService")
@ExtendWith(MockitoExtension.class)
class TrainingGroupManagementServiceTest {

    private static final MemberId TRAINER = new MemberId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final MemberId TRAINER_2 = new MemberId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final TrainingGroupId GROUP_ID = new TrainingGroupId(UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc"));

    private final InMemoryTrainingGroupRepository groups = new InMemoryTrainingGroupRepository();

    @Mock
    private TaggingPort taggingPort;

    private TrainingGroupManagementService service;

    @BeforeEach
    void setUp() {
        service = new TrainingGroupManagementService(groups, taggingPort);
    }

    private static TrainingGroup existingGroup(String name, int minAge, int maxAge) {
        return TrainingGroup.reconstruct(
                new TrainingGroupId(UUID.randomUUID()), name, Set.of(TRAINER), Set.of(), new AgeRange(minAge, maxAge), null);
    }

    private TrainingGroup juniors() {
        TrainingGroup group = TrainingGroup.reconstruct(
                GROUP_ID, "Juniors", Set.of(TRAINER), Set.of(), new AgeRange(10, 18), null);
        groups.given(group);
        return group;
    }

    @Test
    @DisplayName("findTrainingGroupOfMember() should look up the group the member belongs to")
    void shouldFindTrainingGroupOfMember() {
        TrainingGroup group = TrainingGroup.reconstruct(GROUP_ID, "Juniors", Set.of(TRAINER),
                Set.of(GroupMembership.of(TRAINER_2)), new AgeRange(10, 18), null);
        groups.given(group);

        assertThat(service.findTrainingGroupOfMember(TRAINER_2)).contains(group);
    }

    @Nested
    @DisplayName("createTrainingGroup()")
    class CreateTrainingGroupMethod {

        private final TrainingGroup.CreateTrainingGroup command =
                new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18));

        @Test
        @DisplayName("should save the group with the specified trainer")
        void shouldSaveGroupWithTrainer() {
            TrainingGroup created = service.createTrainingGroup(command);

            assertThat(groups.savedGroups()).containsExactly(created);
            assertThat(created.getTrainers()).containsExactly(TRAINER);
        }

        @Test
        @DisplayName("should define a tag named after the group for events and calendar items")
        void shouldDefineTagOfGroup() {
            TrainingGroup created = service.createTrainingGroup(command);

            verify(taggingPort).defineTag(TrainingGroupTagSource.of(created.getId()), "Juniors",
                    Set.of(TaggableType.EVENT, TaggableType.CALENDAR_ITEM));
        }

        @Test
        @DisplayName("should save nothing when the age range overlaps an existing group")
        void shouldSaveNothingOnOverlap() {
            groups.given(existingGroup("Seniors", 15, 25));

            assertThatThrownBy(() -> service.createTrainingGroup(command))
                    .isInstanceOf(AgeRange.OverlappingAgeRangeException.class);
            assertThat(groups.savedGroups()).isEmpty();
            verifyNoInteractions(taggingPort);
        }
    }

    @Nested
    @DisplayName("updateTrainingGroup()")
    class UpdateTrainingGroupMethod {

        private TrainingGroup group;

        @BeforeEach
        void setUp() {
            group = juniors();
        }

        private UpdateTrainingGroupCommandBuilder changed() {
            return UpdateTrainingGroupCommandBuilder.builder(UpdateTrainingGroupCommand.from(group));
        }

        @Test
        @DisplayName("should rename the group and its tag")
        void shouldUpdateNameWhenProvided() {
            TrainingGroup result = service.updateTrainingGroup(GROUP_ID, changed().name("Seniors").build());

            assertThat(result.getName()).isEqualTo("Seniors");
            assertThat(groups.savedGroups()).containsExactly(group);
            verify(taggingPort).renameTagOf(TrainingGroupTagSource.of(GROUP_ID), "Seniors");
        }

        @Test
        @DisplayName("should change the age range, ignoring the group's own current range")
        void shouldUpdateAgeRange() {
            TrainingGroup result = service.updateTrainingGroup(GROUP_ID, changed().ageRange(new AgeRange(5, 12)).build());

            assertThat(result.getAgeRange()).isEqualTo(new AgeRange(5, 12));
        }

        @Test
        @DisplayName("should save nothing when the new age range overlaps another group")
        void shouldSaveNothingOnOverlap() {
            groups.given(existingGroup("Seniors", 19, 30));
            UpdateTrainingGroupCommand command = changed().ageRange(new AgeRange(18, 25)).build();

            assertThatThrownBy(() -> service.updateTrainingGroup(GROUP_ID, command))
                    .isInstanceOf(AgeRange.OverlappingAgeRangeException.class);
            assertThat(groups.savedGroups()).isEmpty();
            verifyNoInteractions(taggingPort);
        }

        @Test
        @DisplayName("should replace trainers")
        void shouldReplaceTrainers() {
            TrainingGroup result = service.updateTrainingGroup(GROUP_ID, changed().trainers(Set.of(TRAINER_2)).build());

            assertThat(result.getTrainers()).containsExactly(TRAINER_2);
        }

        @Test
        @DisplayName("should apply all provided fields atomically")
        void shouldApplyAllProvidedFieldsAtomically() {
            TrainingGroup result = service.updateTrainingGroup(GROUP_ID, changed()
                    .name("Updated Juniors")
                    .ageRange(new AgeRange(8, 14))
                    .trainers(Set.of(TRAINER_2))
                    .build());

            assertThat(result.getName()).isEqualTo("Updated Juniors");
            assertThat(result.getAgeRange()).isEqualTo(new AgeRange(8, 14));
            assertThat(result.getTrainers()).containsExactly(TRAINER_2);
        }

        @Test
        @DisplayName("should leave group unchanged when no fields are provided")
        void shouldLeaveGroupUnchangedWhenNoFieldsProvided() {
            TrainingGroup result = service.updateTrainingGroup(GROUP_ID, changed().build());

            assertThat(result.getName()).isEqualTo("Juniors");
            assertThat(result.getAgeRange()).isEqualTo(new AgeRange(10, 18));
            assertThat(result.getTrainers()).containsExactly(TRAINER);
        }

        @Test
        @DisplayName("should throw GroupNotFoundException when training group does not exist")
        void shouldThrowWhenGroupNotFound() {
            UpdateTrainingGroupCommand command = changed().build();
            groups.delete(GROUP_ID);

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
            juniors();

            service.deleteTrainingGroup(GROUP_ID);

            assertThat(groups.findById(GROUP_ID)).isEmpty();
            verify(taggingPort).removeTagOf(TrainingGroupTagSource.of(GROUP_ID));
        }

        @Test
        @DisplayName("should throw GroupNotFoundException when training group does not exist")
        void shouldThrowWhenGroupNotFound() {
            assertThatThrownBy(() -> service.deleteTrainingGroup(GROUP_ID))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("addMemberToTrainingGroup() — manual path")
    class AddMemberToTrainingGroupMethod {

        private static final MemberId MEMBER = new MemberId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));

        private TrainingGroup target;

        @BeforeEach
        void setUp() {
            target = TrainingGroup.reconstruct(
                    GROUP_ID, "Juniors", Set.of(TRAINER), Set.of(), new AgeRange(10, 18), null);
            groups.given(target);
        }

        @Test
        @DisplayName("saves the group the member was placed into, with a MANUAL_ADD event carrying the acting user")
        void shouldSaveTargetGroupWithPlacementEvent() {
            UserId actor = TRAINER.toUserId();

            service.addMemberToTrainingGroup(GROUP_ID, MEMBER, actor);

            assertThat(groups.savedGroups()).containsExactly(target);
            assertThat(target.hasMember(MEMBER)).isTrue();
            assertThat(target.getDomainEvents())
                    .filteredOn(MemberPlacedInTrainingGroupEvent.class::isInstance)
                    .map(MemberPlacedInTrainingGroupEvent.class::cast)
                    .singleElement()
                    .satisfies(event -> {
                        assertThat(event.kind()).isEqualTo(PlacementKind.MANUAL_ADD);
                        assertThat(event.member()).isEqualTo(MEMBER);
                        assertThat(event.actor()).isEqualTo(actor);
                    });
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
            groups.given(from, to);
        }

        @Test
        @DisplayName("saves both the group the member left and the group they joined")
        void shouldSaveBothGroups() {
            service.moveTrainingGroupMember(GROUP_ID, MEMBER, TARGET_ID, TRAINER.toUserId());

            assertThat(groups.savedGroups()).containsExactly(from, to);
            assertThat(from.hasMember(MEMBER)).isFalse();
            assertThat(to.hasMember(MEMBER)).isTrue();
        }
    }
}
