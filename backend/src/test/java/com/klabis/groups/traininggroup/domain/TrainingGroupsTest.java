package com.klabis.groups.traininggroup.domain;

import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.groups.domain.GroupNotFoundException;
import com.klabis.common.groups.domain.MemberAlreadyInGroupException;
import com.klabis.common.groups.domain.MemberNotInGroupException;
import com.klabis.common.groups.domain.OwnerCannotBeMemberException;
import com.klabis.common.users.UserId;
import com.klabis.groups.traininggroup.MemberMovedBetweenTrainingGroupsEvent;
import com.klabis.groups.traininggroup.MemberPlacedInTrainingGroupEvent;
import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

@DisplayName("TrainingGroups")
class TrainingGroupsTest {

    private static final MemberId TRAINER = memberId();
    private static final MemberId OTHER_TRAINER = memberId();
    private static final MemberId MEMBER = memberId();
    private static final UserId ACTOR = new UserId(UUID.randomUUID());

    private static MemberId memberId() {
        return new MemberId(UUID.randomUUID());
    }

    private static TrainingGroup group(String name, int minAge, int maxAge, MemberId trainer, MemberId... trainees) {
        return TrainingGroup.reconstruct(new TrainingGroupId(UUID.randomUUID()), name, Set.of(trainer),
                Stream.of(trainees).map(GroupMembership::of).collect(Collectors.toSet()),
                new AgeRange(minAge, maxAge), null);
    }

    private static TrainingGroups groups(TrainingGroup... all) {
        return TrainingGroups.of(List.of(all));
    }

    private static List<MemberPlacedInTrainingGroupEvent> placements(TrainingGroup group) {
        return group.getDomainEvents().stream()
                .filter(MemberPlacedInTrainingGroupEvent.class::isInstance)
                .map(MemberPlacedInTrainingGroupEvent.class::cast)
                .toList();
    }

    @Nested
    @DisplayName("nonTraineeCandidates")
    class NonTraineeCandidates {

        private static final MemberId TRAINEE = memberId();
        private static final MemberId OTHER_GROUP_TRAINEE = memberId();
        private static final MemberId OUTSIDER = memberId();

        private static TrainingGroup target() {
            return group("Žáci", 10, 12, TRAINER, TRAINEE);
        }

        private static TrainingGroup other() {
            return group("Dorost", 13, 15, OTHER_TRAINER, OTHER_GROUP_TRAINEE);
        }

        @Test
        @DisplayName("contains the group's trainees and trainers and the trainees of other groups")
        void containsTraineesTrainersAndOtherTrainees() {
            TrainingGroup target = target();

            assertThat(groups(target, other()).nonTraineeCandidates(target.getId()))
                    .containsExactlyInAnyOrder(TRAINEE, TRAINER, OTHER_GROUP_TRAINEE);
        }

        static Stream<MemberId> fixtures() {
            return Stream.of(TRAINEE, TRAINER, OTHER_GROUP_TRAINEE, OTHER_TRAINER, OUTSIDER);
        }

        @ParameterizedTest
        @MethodSource("fixtures")
        @DisplayName("contains exactly those who cannot be placed by hand")
        void matchesPlaceByHandRule(MemberId candidate) {
            TrainingGroup target = target();
            TrainingGroups groups = groups(target, other());
            boolean listed = groups.nonTraineeCandidates(target.getId()).contains(candidate);

            Throwable rejection = catchThrowable(() -> groups.placeByHand(target.getId(), candidate, ACTOR));

            if (listed) {
                assertThat(rejection).isInstanceOfAny(MemberAlreadyInGroupException.class,
                        OwnerCannotBeMemberException.class, MemberAlreadyInTrainingGroupException.class);
            } else {
                assertThat(rejection).isNull();
            }
        }

        @Test
        @DisplayName("fails for a group that is not a training group")
        void unknownGroup() {
            assertThatThrownBy(() -> groups(other()).nonTraineeCandidates(new TrainingGroupId(UUID.randomUUID())))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("groupOfTrainee")
    class GroupOfTrainee {

        @Test
        @DisplayName("returns the group the member is a trainee of")
        void returnsGroupOfTrainee() {
            TrainingGroup first = group("Žáci", 10, 12, TRAINER);
            TrainingGroup second = group("Dorost", 13, 15, TRAINER, MEMBER);

            assertThat(groups(first, second).groupOfTrainee(MEMBER)).contains(second);
        }

        @Test
        @DisplayName("is empty for a member who only trains a group")
        void emptyForTrainer() {
            TrainingGroup trained = group("Žáci", 10, 12, MEMBER);

            assertThat(groups(trained).groupOfTrainee(MEMBER)).isEmpty();
        }
    }

    @Nested
    @DisplayName("placeByHand")
    class PlaceByHand {

        @Test
        @DisplayName("places a member who is a trainee of no group as MANUAL_ADD carrying the actor")
        void placesUnplacedMember() {
            TrainingGroup target = group("Žáci", 10, 12, TRAINER);

            TrainingGroup placed = groups(target).placeByHand(target.getId(), MEMBER, ACTOR);

            assertThat(placed).isSameAs(target);
            assertThat(target.hasMember(MEMBER)).isTrue();
            assertThat(placements(target)).singleElement().satisfies(event -> {
                assertThat(event.kind()).isEqualTo(PlacementKind.MANUAL_ADD);
                assertThat(event.member()).isEqualTo(MEMBER);
                assertThat(event.actor()).isEqualTo(ACTOR);
            });
        }

        @Test
        @DisplayName("rejects a trainee of another training group")
        void rejectsTraineeOfAnotherGroup() {
            TrainingGroup target = group("Žáci", 10, 12, TRAINER);
            TrainingGroup other = group("Dorost", 13, 15, TRAINER, MEMBER);
            TrainingGroups groups = groups(target, other);

            assertThatThrownBy(() -> groups.placeByHand(target.getId(), MEMBER, ACTOR))
                    .isInstanceOfSatisfying(MemberAlreadyInTrainingGroupException.class, ex -> {
                        assertThat(ex.getConflictingGroupId()).isEqualTo(other.getId());
                        assertThat(ex.messageParameters()).containsEntry("groupName", "Dorost");
                    });
            assertThat(target.hasMember(MEMBER)).isFalse();
        }

        @Test
        @DisplayName("allows a member who trains another group")
        void allowsTrainerOfAnotherGroup() {
            TrainingGroup target = group("Žáci", 10, 12, TRAINER);
            TrainingGroup trained = group("Dorost", 13, 15, MEMBER);

            groups(target, trained).placeByHand(target.getId(), MEMBER, ACTOR);

            assertThat(target.hasMember(MEMBER)).isTrue();
        }

        @Test
        @DisplayName("rejects a trainer of the target group")
        void rejectsTrainerOfTheTarget() {
            TrainingGroup target = group("Žáci", 10, 12, MEMBER);
            TrainingGroups groups = groups(target);

            assertThatThrownBy(() -> groups.placeByHand(target.getId(), MEMBER, ACTOR))
                    .isInstanceOf(OwnerCannotBeMemberException.class);
            assertThat(target.hasMember(MEMBER)).isFalse();
        }

        @Test
        @DisplayName("rejects a trainee of the target group")
        void rejectsTraineeOfTheTarget() {
            TrainingGroup target = group("Žáci", 10, 12, TRAINER, MEMBER);
            TrainingGroups groups = groups(target);

            assertThatThrownBy(() -> groups.placeByHand(target.getId(), MEMBER, ACTOR))
                    .isInstanceOf(MemberAlreadyInGroupException.class);
        }

        @Test
        @DisplayName("rejects a target that is not a training group")
        void rejectsUnknownTarget() {
            TrainingGroups groups = groups(group("Žáci", 10, 12, OTHER_TRAINER));

            assertThatThrownBy(() -> groups.placeByHand(new TrainingGroupId(UUID.randomUUID()), MEMBER, ACTOR))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("placeNewMember")
    class PlaceNewMember {

        private final LocalDate today = LocalDate.of(2027, 3, 3);
        private final LocalDate turnsElevenIn2027 = LocalDate.of(2016, 5, 1);

        @Test
        @DisplayName("places the member into the group of the age reached in today's year as REGISTRATION")
        void placesByAgeReachedInTodaysYear() {
            TrainingGroup pupils = group("Žáci", 10, 12, TRAINER);
            TrainingGroup youth = group("Dorost", 13, 15, TRAINER);

            var placed = groups(youth, pupils).placeNewMember(MEMBER, LocalDate.of(2017, 12, 31), today);

            assertThat(placed).containsSame(pupils);
            assertThat(pupils.hasMember(MEMBER)).isTrue();
            assertThat(youth.hasMember(MEMBER)).isFalse();
            assertThat(placements(pupils)).singleElement().satisfies(event -> {
                assertThat(event.kind()).isEqualTo(PlacementKind.REGISTRATION);
                assertThat(event.actor()).isNull();
            });
        }

        @Test
        @DisplayName("skips a member who is already a trainee of any group (late or repeated delivery)")
        void skipsTraineeOfAnyGroup() {
            TrainingGroup pupils = group("Žáci", 10, 12, TRAINER);
            TrainingGroup youth = group("Dorost", 13, 15, TRAINER, MEMBER);

            var placed = groups(pupils, youth).placeNewMember(MEMBER, turnsElevenIn2027, today);

            assertThat(placed).isEmpty();
            assertThat(pupils.hasMember(MEMBER)).isFalse();
        }

        @Test
        @DisplayName("with overlapping ranges uses only the first matching group")
        void usesOnlyFirstOfOverlappingGroups() {
            TrainingGroup first = group("Žáci", 10, 12, TRAINER);
            TrainingGroup second = group("Žáci B", 11, 13, TRAINER);

            var placed = groups(first, second).placeNewMember(MEMBER, turnsElevenIn2027, today);

            assertThat(placed).containsSame(first);
            assertThat(second.hasMember(MEMBER)).isFalse();
        }

        @Test
        @DisplayName("never places into a group the member trains, falling through to the next matching one")
        void fallsThroughGroupTrainedByMember() {
            TrainingGroup trained = group("Žáci", 10, 12, MEMBER);
            TrainingGroup other = group("Žáci B", 11, 13, TRAINER);

            var placed = groups(trained, other).placeNewMember(MEMBER, turnsElevenIn2027, today);

            assertThat(placed).containsSame(other);
            assertThat(trained.hasMember(MEMBER)).isFalse();
        }

        @Test
        @DisplayName("is empty when no group matches the age")
        void emptyWithoutMatchingGroup() {
            TrainingGroup pupils = group("Žáci", 10, 12, TRAINER);

            assertThat(groups(pupils).placeNewMember(MEMBER, LocalDate.of(1990, 5, 1), today)).isEmpty();
            assertThat(pupils.getMembers()).isEmpty();
        }
    }

    @Nested
    @DisplayName("find")
    class Find {

        @Test
        @DisplayName("returns the training group of the id")
        void returnsGroup() {
            TrainingGroup pupils = group("Žáci", 10, 12, TRAINER);

            assertThat(groups(pupils).find(pupils.getId())).containsSame(pupils);
        }

        @Test
        @DisplayName("is empty for an id of no training group")
        void emptyForUnknownId() {
            assertThat(groups().find(new TrainingGroupId(UUID.randomUUID()))).isEmpty();
        }
    }

    @Nested
    @DisplayName("placeInitialTrainees")
    class PlaceInitialTrainees {

        private final MemberId candidate = memberId();
        private final MemberId otherCandidate = memberId();

        @Test
        @DisplayName("places candidates who are in no group as GROUP_CREATION")
        void placesUnplacedCandidates() {
            TrainingGroup pupils = group("Žáci", 10, 12, TRAINER);

            var placed = groups(pupils).placeInitialTrainees(pupils.getId(), List.of(candidate, otherCandidate));

            assertThat(placed).containsSame(pupils);
            assertThat(placements(pupils))
                    .extracting(MemberPlacedInTrainingGroupEvent::member)
                    .containsExactlyInAnyOrder(candidate, otherCandidate);
            assertThat(placements(pupils))
                    .allSatisfy(event -> assertThat(event.kind()).isEqualTo(PlacementKind.GROUP_CREATION));
        }

        @Test
        @DisplayName("skips members placed elsewhere and the trainer of the group")
        void skipsPlacedElsewhereAndOwnTrainer() {
            TrainingGroup pupils = group("Žáci", 10, 12, TRAINER);
            TrainingGroup youth = group("Dorost", 13, 15, OTHER_TRAINER, MEMBER);

            groups(pupils, youth)
                    .placeInitialTrainees(pupils.getId(), List.of(MEMBER, TRAINER, OTHER_TRAINER));

            assertThat(pupils.getMembers()).extracting(GroupMembership::memberId).containsExactly(OTHER_TRAINER);
        }

        @Test
        @DisplayName("on a retry skips members already in this group and places the rest")
        void retrySkipsAlreadyPlaced() {
            TrainingGroup pupils = group("Žáci", 10, 12, TRAINER, candidate);

            var placed = groups(pupils).placeInitialTrainees(pupils.getId(), List.of(candidate, otherCandidate));

            assertThat(placed).containsSame(pupils);
            assertThat(placements(pupils))
                    .extracting(MemberPlacedInTrainingGroupEvent::member)
                    .containsExactly(otherCandidate);
        }

        @Test
        @DisplayName("is empty when nobody is placed")
        void emptyWhenNobodyPlaced() {
            TrainingGroup pupils = group("Žáci", 10, 12, TRAINER, candidate);

            assertThat(groups(pupils).placeInitialTrainees(pupils.getId(), List.of(candidate, TRAINER))).isEmpty();
        }

        @Test
        @DisplayName("is empty when the group no longer exists")
        void emptyWhenGroupGone() {
            assertThat(groups().placeInitialTrainees(new TrainingGroupId(UUID.randomUUID()), List.of(candidate)))
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("move")
    class Move {

        private final TrainingGroup youth = group("Dorost", 13, 15, TRAINER, MEMBER);
        private final TrainingGroup pupils = group("Žáci", 10, 12, OTHER_TRAINER);
        private final TrainingGroups groups = groups(youth, pupils);

        @Test
        @DisplayName("returns both groups with the member moved and records the move on the target")
        void movesMember() {
            TrainingGroups.Moved moved = groups.move(youth.getId(), MEMBER, pupils.getId(), ACTOR);

            assertThat(moved.from()).isSameAs(youth);
            assertThat(moved.to()).isSameAs(pupils);
            assertThat(youth.hasMember(MEMBER)).isFalse();
            assertThat(pupils.hasMember(MEMBER)).isTrue();
            assertThat(pupils.getDomainEvents())
                    .singleElement()
                    .isInstanceOfSatisfying(MemberMovedBetweenTrainingGroupsEvent.class, event -> {
                        assertThat(event.actor()).isEqualTo(ACTOR);
                        assertThat(event.member()).isEqualTo(MEMBER);
                        assertThat(event.group()).isEqualTo(pupils.getId());
                        assertThat(event.previousGroup()).isEqualTo(youth.getId());
                    });
        }

        @Test
        @DisplayName("rejects moving to the same group")
        void rejectsSameGroup() {
            assertThatThrownBy(() -> groups.move(youth.getId(), MEMBER, youth.getId(), ACTOR))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(youth.hasMember(MEMBER)).isTrue();
        }

        @Test
        @DisplayName("rejects a target that is not a training group")
        void rejectsUnknownTarget() {
            TrainingGroupId notTraining = new TrainingGroupId(UUID.randomUUID());

            assertThatThrownBy(() -> groups.move(youth.getId(), MEMBER, notTraining, ACTOR))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(youth.hasMember(MEMBER)).isTrue();
        }

        @Test
        @DisplayName("rejects an unknown source group")
        void rejectsUnknownSource() {
            TrainingGroupId unknown = new TrainingGroupId(UUID.randomUUID());

            assertThatThrownBy(() -> groups.move(unknown, MEMBER, pupils.getId(), ACTOR))
                    .isInstanceOf(GroupNotFoundException.class);
        }

        @Test
        @DisplayName("rejects a member who is not a trainee of the source group")
        void rejectsMemberNotInSource() {
            assertThatThrownBy(() -> groups.move(youth.getId(), memberId(), pupils.getId(), ACTOR))
                    .isInstanceOf(MemberNotInGroupException.class);
        }

        @Test
        @DisplayName("rejects a trainer of the target group")
        void rejectsTrainerOfTarget() {
            TrainingGroup trained = group("Žáci B", 16, 18, MEMBER);

            assertThatThrownBy(() -> groups(youth, trained).move(youth.getId(), MEMBER, trained.getId(), ACTOR))
                    .isInstanceOf(OwnerCannotBeMemberException.class);
            assertThat(trained.hasMember(MEMBER)).isFalse();
        }
    }

    @Nested
    @DisplayName("requireFreeAgeRange")
    class RequireFreeAgeRange {

        private final TrainingGroup pupils = group("Žáci", 10, 12, TRAINER);
        private final TrainingGroup youth = group("Dorost", 13, 15, TRAINER);
        private final TrainingGroups groups = groups(pupils, youth);

        @Test
        @DisplayName("passes for a free range")
        void passesForFreeRange() {
            assertThatCode(() -> groups.requireFreeAgeRange(new AgeRange(16, 18), null)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("names the first conflicting group of an overlapping range")
        void namesFirstConflictingGroup() {
            assertThatThrownBy(() -> groups.requireFreeAgeRange(new AgeRange(11, 14), null))
                    .isInstanceOfSatisfying(AgeRange.OverlappingAgeRangeException.class, ex ->
                            assertThat(ex.messageParameters()).containsEntry("conflictingGroup", "Žáci"));
        }

        @Test
        @DisplayName("counts both bounds as part of the range")
        void boundsAreInclusive() {
            assertThatThrownBy(() -> groups.requireFreeAgeRange(new AgeRange(15, 18), null))
                    .isInstanceOf(AgeRange.OverlappingAgeRangeException.class);
            assertThatThrownBy(() -> groups.requireFreeAgeRange(new AgeRange(8, 10), null))
                    .isInstanceOf(AgeRange.OverlappingAgeRangeException.class);
            assertThatCode(() -> groups.requireFreeAgeRange(new AgeRange(8, 9), null)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("ignores the edited group but not the others")
        void ignoresEditedGroup() {
            assertThatCode(() -> groups.requireFreeAgeRange(new AgeRange(9, 12), pupils.getId()))
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> groups.requireFreeAgeRange(new AgeRange(9, 13), pupils.getId()))
                    .isInstanceOfSatisfying(AgeRange.OverlappingAgeRangeException.class, ex ->
                            assertThat(ex.messageParameters()).containsEntry("conflictingGroup", "Dorost"));
        }
    }
}
