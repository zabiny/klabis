package com.klabis.groups.traininggroup.domain;

import com.klabis.common.groups.domain.CannotRemoveLastOwnerException;
import com.klabis.common.groups.domain.OwnerCannotBeMemberException;
import com.klabis.groups.traininggroup.MemberMovedBetweenTrainingGroupsEvent;
import com.klabis.groups.traininggroup.MemberPlacedInTrainingGroupEvent;
import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("TrainingGroup domain unit tests")
class TrainingGroupTest {

    private static final MemberId TRAINER = new MemberId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final MemberId TRAINER_2 = new MemberId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final MemberId TRAINER_3 = new MemberId(UUID.fromString("33333333-3333-3333-3333-333333333333"));
    private static final MemberId REGULAR_MEMBER = new MemberId(UUID.fromString("44444444-4444-4444-4444-444444444444"));

    @Nested
    @DisplayName("TrainingGroup.delegatedAuthorities()")
    class DelegatedAuthorities {

        @Test
        @DisplayName("should delegate registration management to trainers")
        void shouldDelegateRegistrationManagement() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Junior Sprint", TRAINER, new AgeRange(10, 18)));

            assertThat(group.delegatedAuthorities()).containsExactly(com.klabis.common.users.Authority.EVENTS_REGISTER_MEMBER);
        }
    }

    @Nested
    @DisplayName("TrainingGroup.create()")
    class CreateMethod {

        @Test
        @DisplayName("should create group with correct name, trainer, and age range")
        void shouldCreateGroupWithCorrectProperties() {
            AgeRange ageRange = new AgeRange(10, 18);
            TrainingGroup.CreateTrainingGroup command =
                    new TrainingGroup.CreateTrainingGroup("Junior Sprint", TRAINER, ageRange);

            TrainingGroup group = TrainingGroup.create(command);

            assertThat(group.getId()).isNotNull();
            assertThat(group.getName()).isEqualTo("Junior Sprint");
            assertThat(group.getTrainers()).containsExactly(TRAINER);
            assertThat(group.getAgeRange()).isEqualTo(ageRange);
            assertThat(group.getMembers()).isEmpty();
        }

        @Test
        @DisplayName("should generate unique IDs for different groups")
        void shouldGenerateUniqueIds() {
            AgeRange ageRange = new AgeRange(10, 18);
            TrainingGroup.CreateTrainingGroup command =
                    new TrainingGroup.CreateTrainingGroup("Junior Sprint", TRAINER, ageRange);

            TrainingGroup group1 = TrainingGroup.create(command);
            TrainingGroup group2 = TrainingGroup.create(command);

            assertThat(group1.getId()).isNotEqualTo(group2.getId());
        }

        @Test
        @DisplayName("should reject blank group name")
        void shouldRejectBlankName() {
            AgeRange ageRange = new AgeRange(10, 18);
            assertThatThrownBy(() -> new TrainingGroup.CreateTrainingGroup("", TRAINER, ageRange))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("should reject null trainer")
        void shouldRejectNullTrainer() {
            AgeRange ageRange = new AgeRange(10, 18);
            assertThatThrownBy(() -> new TrainingGroup.CreateTrainingGroup("Junior Sprint", null, ageRange))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("should reject null age range")
        void shouldRejectNullAgeRange() {
            assertThatThrownBy(() -> new TrainingGroup.CreateTrainingGroup("Junior Sprint", TRAINER, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("matchesByBirthYear()")
    class MatchesByBirthYearMethod {

        private final TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup("Junior Sprint", TRAINER, new AgeRange(10, 12)));
        private final LocalDate today = LocalDate.of(2027, 3, 3);

        @Test
        @DisplayName("should match at the minimum age boundary")
        void shouldMatchAtMinAgeBoundary() {
            assertThat(group.matchesByBirthYear(LocalDate.of(2017, 12, 31), today)).isTrue();
        }

        @Test
        @DisplayName("should reject null date of birth")
        void shouldRejectNullDateOfBirth() {
            assertThatThrownBy(() -> group.matchesByBirthYear(null, today))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("domain events")
    class DomainEvents {

        @Test
        @DisplayName("create() registers TrainingGroupCreatedEvent")
        void createRegistersCreatedEvent() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));

            assertThat(group.getDomainEvents())
                    .singleElement()
                    .isInstanceOfSatisfying(TrainingGroupCreatedEvent.class,
                            event -> assertThat(event.groupId()).isEqualTo(group.getId()));
        }

        @Test
        @DisplayName("addTrainee() registers MemberPlacedInTrainingGroupEvent with group snapshot, kind and actor")
        void addTraineeRegistersPlacedEvent() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));
            group.clearDomainEvents();

            group.addTrainee(REGULAR_MEMBER, PlacementKind.MANUAL_ADD, TRAINER_2.toUserId());

            assertThat(group.getDomainEvents())
                    .singleElement()
                    .isInstanceOfSatisfying(MemberPlacedInTrainingGroupEvent.class, event -> {
                        assertThat(event.member()).isEqualTo(REGULAR_MEMBER);
                        assertThat(event.group()).isEqualTo(group.getId());
                        assertThat(event.groupName()).isEqualTo("Juniors");
                        assertThat(event.trainers()).containsExactly(TRAINER);
                        assertThat(event.actor()).isEqualTo(TRAINER_2.toUserId());
                        assertThat(event.kind()).isEqualTo(PlacementKind.MANUAL_ADD);
                    });
        }

        @Test
        @DisplayName("addMovedTrainee() registers MemberMovedBetweenTrainingGroupsEvent with snapshots of both groups")
        void addMovedTraineeRegistersMovedEvent() {
            TrainingGroup from = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Dorost", TRAINER_2, new AgeRange(13, 15)));
            TrainingGroup to = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Žáci", TRAINER, new AgeRange(10, 12)));
            to.clearDomainEvents();

            to.addMovedTrainee(REGULAR_MEMBER, TRAINER_2.toUserId(), from);

            assertThat(to.hasMember(REGULAR_MEMBER)).isTrue();
            assertThat(to.getDomainEvents())
                    .singleElement()
                    .isInstanceOfSatisfying(MemberMovedBetweenTrainingGroupsEvent.class, event -> {
                        assertThat(event.member()).isEqualTo(REGULAR_MEMBER);
                        assertThat(event.actor()).isEqualTo(TRAINER_2.toUserId());
                        assertThat(event.group()).isEqualTo(to.getId());
                        assertThat(event.groupName()).isEqualTo("Žáci");
                        assertThat(event.trainers()).containsExactly(TRAINER);
                        assertThat(event.previousGroup()).isEqualTo(from.getId());
                        assertThat(event.previousGroupName()).isEqualTo("Dorost");
                        assertThat(event.previousTrainers()).containsExactly(TRAINER_2);
                    });
        }

        @Test
        @DisplayName("addMovedTrainee() rejects a trainer of the group and registers no event")
        void addMovedTraineeRejectsTrainerOfTarget() {
            TrainingGroup from = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Dorost", TRAINER_2, new AgeRange(13, 15)));
            TrainingGroup to = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Žáci", TRAINER, new AgeRange(10, 12)));
            to.clearDomainEvents();

            assertThatThrownBy(() -> to.addMovedTrainee(TRAINER, TRAINER_2.toUserId(), from))
                    .isInstanceOf(OwnerCannotBeMemberException.class);
            assertThat(to.getDomainEvents()).isEmpty();
        }

        @Test
        @DisplayName("assignEligibleMember() registers the event with the given kind and no actor, and nothing when skipped")
        void assignEligibleMemberRegistersEventOnlyWhenPlaced() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));
            group.clearDomainEvents();

            group.assignEligibleMember(REGULAR_MEMBER, PlacementKind.REGISTRATION);
            group.assignEligibleMember(REGULAR_MEMBER, PlacementKind.REGISTRATION);
            group.assignEligibleMember(TRAINER, PlacementKind.REGISTRATION);

            assertThat(group.getDomainEvents())
                    .singleElement()
                    .isInstanceOfSatisfying(MemberPlacedInTrainingGroupEvent.class, event -> {
                        assertThat(event.kind()).isEqualTo(PlacementKind.REGISTRATION);
                        assertThat(event.actor()).isNull();
                    });
        }
    }

    @Nested
    @DisplayName("Trainer methods (alias for owner operations)")
    class TrainerMethods {

        private TrainingGroup group;

        @BeforeEach
        void setUp() {
            group = TrainingGroup.reconstruct(
                    new TrainingGroupId(UUID.randomUUID()), "Juniors", Set.of(TRAINER), Set.of(),
                    new AgeRange(10, 18), null);
        }

        @Test
        @DisplayName("getTrainers() should return current trainers")
        void shouldReturnTrainers() {
            assertThat(group.getTrainers()).containsExactly(TRAINER);
        }

        @Test
        @DisplayName("addTrainer() should add trainer to group")
        void shouldAddTrainer() {
            group.addTrainer(TRAINER_2);

            assertThat(group.getTrainers()).containsExactlyInAnyOrder(TRAINER, TRAINER_2);
        }

        @Test
        @DisplayName("removeTrainer() should remove trainer from group")
        void shouldRemoveTrainer() {
            group.addTrainer(TRAINER_2);
            group.removeTrainer(TRAINER);

            assertThat(group.getTrainers()).containsExactly(TRAINER_2);
        }

        @Test
        @DisplayName("removeTrainer() should throw when removing last trainer")
        void shouldThrowWhenRemovingLastTrainer() {
            assertThatThrownBy(() -> group.removeTrainer(TRAINER))
                    .isInstanceOf(CannotRemoveLastOwnerException.class);
        }

        @Test
        @DisplayName("replaceTrainers() should replace all trainers with new set")
        void shouldReplaceAllTrainers() {
            group.replaceTrainers(Set.of(TRAINER_2, TRAINER_3));

            assertThat(group.getTrainers()).containsExactlyInAnyOrder(TRAINER_2, TRAINER_3);
        }

        @Test
        @DisplayName("replaceTrainers() should throw TrainerRequiredException when given empty set")
        void shouldThrowWhenReplacingWithEmptySet() {
            assertThatThrownBy(() -> group.replaceTrainers(Set.of()))
                    .isInstanceOf(TrainerRequiredException.class);
        }

        @Test
        @DisplayName("addTrainer() should throw on null trainer")
        void shouldThrowOnNullAddTrainer() {
            assertThatThrownBy(() -> group.addTrainer(null))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("removeTrainer() should throw on null trainer")
        void shouldThrowOnNullRemoveTrainer() {
            assertThatThrownBy(() -> group.removeTrainer(null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("updateAgeRange()")
    class UpdateAgeRangeMethod {

        private TrainingGroup group;

        @BeforeEach
        void setUp() {
            group = TrainingGroup.reconstruct(
                    new TrainingGroupId(UUID.randomUUID()), "Juniors", Set.of(TRAINER), Set.of(),
                    new AgeRange(10, 18), null);
        }

        @Test
        @DisplayName("should update age range")
        void shouldUpdateAgeRange() {
            AgeRange newRange = new AgeRange(12, 20);

            group.updateAgeRange(newRange);

            assertThat(group.getAgeRange()).isEqualTo(newRange);
        }

        @Test
        @DisplayName("should throw on null age range")
        void shouldThrowOnNullAgeRange() {
            assertThatThrownBy(() -> group.updateAgeRange(null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("removeMember()")
    class RemoveMemberMethod {

        private TrainingGroup group;

        @BeforeEach
        void setUp() {
            group = TrainingGroup.reconstruct(
                    new TrainingGroupId(UUID.randomUUID()), "Juniors", Set.of(TRAINER), Set.of(),
                    new AgeRange(10, 18), null);
            group.assignEligibleMember(REGULAR_MEMBER, PlacementKind.REGISTRATION);
            group.clearDomainEvents();
        }

        @Test
        @DisplayName("should remove member from group")
        void shouldRemoveMember() {
            group.removeMember(REGULAR_MEMBER);

            assertThat(group.hasMember(REGULAR_MEMBER)).isFalse();
        }

        @Test
        @DisplayName("removeMember() should throw on null memberId")
        void shouldThrowOnNullRemoveMember() {
            assertThatThrownBy(() -> group.removeMember(null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("canRemoveTrainer()")
    class CanRemoveTrainerMethod {

        @Test
        @DisplayName("should be false for the only trainer")
        void falseForSoleTrainer() {
            TrainingGroup group = TrainingGroup.reconstruct(
                    new TrainingGroupId(UUID.randomUUID()), "Juniors", Set.of(TRAINER), Set.of(),
                    new AgeRange(10, 18), null);

            assertThat(group.canRemoveTrainer()).isFalse();
        }

        @Test
        @DisplayName("should be true when there are several trainers")
        void trueForMultipleTrainers() {
            TrainingGroup group = TrainingGroup.reconstruct(
                    new TrainingGroupId(UUID.randomUUID()), "Juniors", Set.of(TRAINER, TRAINER_2), Set.of(),
                    new AgeRange(10, 18), null);

            assertThat(group.canRemoveTrainer()).isTrue();
        }
    }

    @Nested
    @DisplayName("isLastTrainer()")
    class IsLastTrainerMethod {

        @Test
        @DisplayName("should return true when member is the sole trainer")
        void shouldReturnTrueWhenSoleTrainer() {
            TrainingGroup group = TrainingGroup.reconstruct(
                    new TrainingGroupId(UUID.randomUUID()), "Juniors", Set.of(TRAINER), Set.of(),
                    new AgeRange(10, 18), null);

            assertThat(group.isLastTrainer(TRAINER)).isTrue();
        }

        @Test
        @DisplayName("should return false when there are multiple trainers")
        void shouldReturnFalseWhenMultipleTrainers() {
            TrainingGroup group = TrainingGroup.reconstruct(
                    new TrainingGroupId(UUID.randomUUID()), "Juniors", Set.of(TRAINER, TRAINER_2), Set.of(),
                    new AgeRange(10, 18), null);

            assertThat(group.isLastTrainer(TRAINER)).isFalse();
        }

        @Test
        @DisplayName("should return false when member is not a trainer at all")
        void shouldReturnFalseWhenNotATrainer() {
            TrainingGroup group = TrainingGroup.reconstruct(
                    new TrainingGroupId(UUID.randomUUID()), "Juniors", Set.of(TRAINER), Set.of(),
                    new AgeRange(10, 18), null);

            assertThat(group.isLastTrainer(TRAINER_2)).isFalse();
        }
    }

    @Nested
    @DisplayName("Trainer membership isolation invariant")
    class TrainerMembershipIsolation {

        @Test
        @DisplayName("create() produces trainer as owner-only with empty members set")
        void shouldCreateWithTrainerAsOwnerOnlyAndEmptyMembers() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));

            assertThat(group.getTrainers()).containsExactly(TRAINER);
            assertThat(group.getMembers()).isEmpty();
        }

        @Test
        @DisplayName("addTrainer() adds new trainer as owner-only and does not add them to members")
        void shouldAddTrainerAsOwnerOnlyNotAsMember() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));

            group.addTrainer(TRAINER_2);

            assertThat(group.getTrainers()).containsExactlyInAnyOrder(TRAINER, TRAINER_2);
            assertThat(group.getMembers()).isEmpty();
        }

        @Test
        @DisplayName("addTrainer() on an existing trainee moves them out of the trainees")
        void shouldMoveExistingTraineeOutOfMembersAfterPromotion() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));
            group.assignEligibleMember(REGULAR_MEMBER, PlacementKind.REGISTRATION);
            group.clearDomainEvents();

            group.addTrainer(REGULAR_MEMBER);

            assertThat(group.getTrainers()).containsExactlyInAnyOrder(TRAINER, REGULAR_MEMBER);
            assertThat(group.hasMember(REGULAR_MEMBER)).isFalse();
        }

        @Test
        @DisplayName("replaceTrainers() leaves members set unchanged when new trainers are not existing members")
        void shouldNotAddNewTrainersToMembersOnReplace() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));
            group.assignEligibleMember(REGULAR_MEMBER, PlacementKind.REGISTRATION);
            group.clearDomainEvents();
            int memberCountBefore = group.getMembers().size();

            group.replaceTrainers(Set.of(TRAINER_2, TRAINER_3));

            assertThat(group.getTrainers()).containsExactlyInAnyOrder(TRAINER_2, TRAINER_3);
            assertThat(group.getMembers()).hasSize(memberCountBefore);
            assertThat(group.hasMember(REGULAR_MEMBER)).isTrue();
        }

        @Test
        @DisplayName("replaceTrainers() promotes an existing trainee out of the trainees")
        void shouldMovePromotedTraineeOutOfMembersOnReplace() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));
            group.assignEligibleMember(REGULAR_MEMBER, PlacementKind.REGISTRATION);
            group.clearDomainEvents();

            group.replaceTrainers(Set.of(TRAINER, REGULAR_MEMBER));

            assertThat(group.getTrainers()).containsExactlyInAnyOrder(TRAINER, REGULAR_MEMBER);
            assertThat(group.hasMember(REGULAR_MEMBER)).isFalse();
        }

        @Test
        @DisplayName("assignEligibleMember() adds trainee as member without granting trainer role")
        void shouldAddTraineeAsMemberOnly() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));

            group.assignEligibleMember(REGULAR_MEMBER, PlacementKind.REGISTRATION);

            assertThat(group.hasMember(REGULAR_MEMBER)).isTrue();
            assertThat(group.getTrainers()).doesNotContain(REGULAR_MEMBER);
        }

        @Test
        @DisplayName("addTrainee() rejects a trainer of this group, unlike the silent assignEligibleMember skip")
        void shouldRejectTrainerAsTrainee() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));

            assertThatThrownBy(() -> group.addTrainee(TRAINER, PlacementKind.MANUAL_ADD, null))
                    .isInstanceOf(OwnerCannotBeMemberException.class);
            assertThat(group.hasMember(TRAINER)).isFalse();
        }

        @Test
        @DisplayName("addTrainee() adds the trainee")
        void shouldAddTrainee() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));

            group.addTrainee(REGULAR_MEMBER, PlacementKind.MANUAL_ADD, null);

            assertThat(group.hasMember(REGULAR_MEMBER)).isTrue();
        }

        @Test
        @DisplayName("assignEligibleMember() skips the group's own trainer")
        void shouldSkipGroupsOwnTrainer() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));

            group.assignEligibleMember(TRAINER, PlacementKind.REGISTRATION);

            assertThat(group.hasMember(TRAINER)).isFalse();
            assertThat(group.getMembers()).isEmpty();
        }

        @Test
        @DisplayName("assignEligibleMember() is idempotent, so a redelivered MemberCreatedEvent changes nothing")
        void shouldNotFailWhenMemberIsAlreadyAssigned() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));
            group.assignEligibleMember(REGULAR_MEMBER, PlacementKind.REGISTRATION);

            group.assignEligibleMember(REGULAR_MEMBER, PlacementKind.REGISTRATION);

            assertThat(group.getMembers()).hasSize(1);
        }

        @Test
        @DisplayName("assignEligibleMember() still assigns a co-trainer added later and skips the trainer list")
        void shouldSkipAllTrainersAndAssignOthers() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));
            group.addTrainer(TRAINER_2);

            group.assignEligibleMember(TRAINER_2, PlacementKind.REGISTRATION);
            group.assignEligibleMember(REGULAR_MEMBER, PlacementKind.REGISTRATION);

            assertThat(group.hasMember(TRAINER_2)).isFalse();
            assertThat(group.hasMember(REGULAR_MEMBER)).isTrue();
        }

        @Test
        @DisplayName("removeTrainer() leaves the former trainer out of the trainees")
        void shouldNotAddRemovedTrainerAsTrainee() {
            TrainingGroup group = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Juniors", TRAINER, new AgeRange(10, 18)));
            group.assignEligibleMember(REGULAR_MEMBER, PlacementKind.REGISTRATION);
            group.addTrainer(REGULAR_MEMBER);

            group.removeTrainer(REGULAR_MEMBER);

            assertThat(group.getTrainers()).containsExactly(TRAINER);
            assertThat(group.hasMember(REGULAR_MEMBER)).isFalse();
        }
    }

}
