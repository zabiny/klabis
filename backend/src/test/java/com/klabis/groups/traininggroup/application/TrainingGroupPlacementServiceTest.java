package com.klabis.groups.traininggroup.application;

import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.groups.traininggroup.MemberPlacedInTrainingGroupEvent;
import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.ActiveMembersByAgeProvider;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@FixedApplicationClock("2027-03-03T10:00:00Z")
@DisplayName("TrainingGroupPlacementService")
class TrainingGroupPlacementServiceTest {

    private static final MemberId TRAINER = new MemberId(UUID.randomUUID());
    private static final MemberId CANDIDATE = new MemberId(UUID.randomUUID());
    private static final MemberId OTHER_CANDIDATE = new MemberId(UUID.randomUUID());
    private static final MemberId PLACED_ELSEWHERE = new MemberId(UUID.randomUUID());
    private static final MemberId NEW_MEMBER = new MemberId(UUID.randomUUID());

    @Mock
    private TrainingGroupRepository trainingGroupRepository;

    @Mock
    private ActiveMembersByAgeProvider activeMembersByAgeProvider;

    private TrainingGroupPlacementService service;

    @BeforeEach
    void setUp() {
        service = new TrainingGroupPlacementService(trainingGroupRepository, activeMembersByAgeProvider,
                ApplicationClock.asClock());
    }

    private static TrainingGroup group(String name, int minAge, int maxAge) {
        TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup(name, TRAINER, new AgeRange(minAge, maxAge)));
        group.clearDomainEvents();
        return group;
    }

    private static Set<MemberId> trainees(TrainingGroup g) {
        return g.getMembers().stream().map(GroupMembership::memberId).collect(Collectors.toSet());
    }

    @Nested
    @DisplayName("placeNewMember")
    @FixedApplicationClock("2027-03-03T10:00:00Z")
    class PlaceNewMember {

        @Test
        @DisplayName("places the new member into the matching group as REGISTRATION and saves it")
        void placesMemberIntoMatchingGroup() {
            TrainingGroup group = group("Žáci", 10, 12);
            when(trainingGroupRepository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(group));

            service.placeNewMember(NEW_MEMBER, LocalDate.of(2016, 5, 1));

            assertThat(group.hasMember(NEW_MEMBER)).isTrue();
            assertThat(group.getDomainEvents())
                    .filteredOn(MemberPlacedInTrainingGroupEvent.class::isInstance)
                    .singleElement()
                    .satisfies(event -> assertThat(((MemberPlacedInTrainingGroupEvent) event).kind())
                            .isEqualTo(PlacementKind.REGISTRATION));
            verify(trainingGroupRepository).save(group);
        }

        @Test
        @DisplayName("saves nothing when no group matches the member's age")
        void savesNothingWithoutMatchingGroup() {
            TrainingGroup group = group("Žáci", 10, 12);
            when(trainingGroupRepository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(group));

            service.placeNewMember(NEW_MEMBER, LocalDate.of(1990, 5, 1));

            assertThat(group.hasMember(NEW_MEMBER)).isFalse();
            verify(trainingGroupRepository, never()).save(any());
        }

        @Test
        @DisplayName("takes the year from the application clock, not from the system date")
        void yearComesFromApplicationClock() {
            TrainingGroup group = group("Žáci", 10, 12);
            when(trainingGroupRepository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(group));
            LocalDate bornAtYearEnd2017 = LocalDate.of(2017, 12, 31);

            ApplicationClock.useSource(java.time.Clock.fixed(java.time.Instant.parse("2030-03-03T10:00:00Z"),
                    java.time.ZoneOffset.UTC));
            service.placeNewMember(NEW_MEMBER, bornAtYearEnd2017);
            verify(trainingGroupRepository, never()).save(any());

            ApplicationClock.useSource(java.time.Clock.fixed(java.time.Instant.parse("2027-03-03T10:00:00Z"),
                    java.time.ZoneOffset.UTC));
            service.placeNewMember(NEW_MEMBER, bornAtYearEnd2017);
            verify(trainingGroupRepository).save(group);
            assertThat(group.hasMember(NEW_MEMBER)).isTrue();
        }

        @Test
        @DisplayName("saves only the matching groups")
        void savesOnlyMatchingGroups() {
            TrainingGroup matching = group("Žáci", 10, 12);
            TrainingGroup other = group("Dorost", 13, 15);
            when(trainingGroupRepository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(matching, other));

            service.placeNewMember(NEW_MEMBER, LocalDate.of(2016, 5, 1));

            verify(trainingGroupRepository).save(matching);
            verify(trainingGroupRepository, never()).save(other);
            assertThat(other.hasMember(NEW_MEMBER)).isFalse();
        }

        @Test
        @DisplayName("leaves a member who was meanwhile placed by hand into another group only there")
        void skipsMemberAlreadyTraineeOfAnotherGroup() {
            TrainingGroup matching = group("Žáci", 10, 12);
            TrainingGroup other = group("Dorost", 13, 15);
            other.addTrainee(NEW_MEMBER, PlacementKind.MANUAL_ADD, null);
            when(trainingGroupRepository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(matching, other));

            service.placeNewMember(NEW_MEMBER, LocalDate.of(2016, 5, 1));

            assertThat(trainees(matching)).isEmpty();
            assertThat(trainees(other)).containsExactly(NEW_MEMBER);
            verify(trainingGroupRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("placeNewMember with overlapping groups")
    @FixedApplicationClock("2027-03-03T10:00:00Z")
    class PlaceNewMemberWithOverlappingGroups {

        @Test
        @DisplayName("places the new member into only one of the matching groups")
        void placesMemberIntoOneGroupOnly() {
            TrainingGroup first = group("Žáci", 10, 12);
            TrainingGroup second = group("Žáci B", 11, 13);
            when(trainingGroupRepository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(first, second));

            service.placeNewMember(NEW_MEMBER, LocalDate.of(2016, 5, 1));

            assertThat(Stream.of(first, second).filter(g -> g.hasMember(NEW_MEMBER))).hasSize(1);
            verify(trainingGroupRepository).save(any());
        }

        @Test
        @DisplayName("never places the member into a group they train")
        void skipsGroupTrainedByTheMember() {
            TrainingGroup trained = group("Žáci", 10, 12);
            trained.addTrainer(NEW_MEMBER);
            when(trainingGroupRepository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(trained));

            service.placeNewMember(NEW_MEMBER, LocalDate.of(2016, 5, 1));

            assertThat(trained.hasMember(NEW_MEMBER)).isFalse();
            verify(trainingGroupRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("placeInitialTrainees")
    @FixedApplicationClock("2027-03-03T10:00:00Z")
    class PlaceInitialTrainees {

        private TrainingGroup group;

        @BeforeEach
        void setUp() {
            group = group("Žáci", 10, 12);
        }

        private void groupExists(TrainingGroup... allGroups) {
            when(trainingGroupRepository.findById(group.getId())).thenReturn(Optional.of(group));
            when(trainingGroupRepository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(allGroups));
        }

        private void providerReturns(MemberId... members) {
            when(activeMembersByAgeProvider.findActiveMemberIdsBornBetween(2015, 2017)).thenReturn(List.of(members));
        }

        @Test
        @DisplayName("places unplaced candidates as GROUP_CREATION and saves the group")
        void placesUnplacedCandidates() {
            groupExists(group);
            providerReturns(CANDIDATE, OTHER_CANDIDATE);

            service.placeInitialTrainees(group.getId());

            assertThat(trainees(group)).containsExactlyInAnyOrder(CANDIDATE, OTHER_CANDIDATE);
            assertThat(group.getDomainEvents())
                    .filteredOn(MemberPlacedInTrainingGroupEvent.class::isInstance)
                    .map(MemberPlacedInTrainingGroupEvent.class::cast)
                    .hasSize(2)
                    .allSatisfy(event -> assertThat(event.kind()).isEqualTo(PlacementKind.GROUP_CREATION));
            verify(trainingGroupRepository).save(group);
        }

        @Test
        @DisplayName("skips members who are already trainees of any training group")
        void skipsMembersPlacedInAnyGroup() {
            TrainingGroup other = TrainingGroup.create(
                    new TrainingGroup.CreateTrainingGroup("Pulci", new MemberId(UUID.randomUUID()), new AgeRange(6, 9)));
            other.assignEligibleMember(PLACED_ELSEWHERE, PlacementKind.MANUAL_ADD);
            groupExists(group, other);
            providerReturns(CANDIDATE, PLACED_ELSEWHERE);

            service.placeInitialTrainees(group.getId());

            assertThat(trainees(group)).containsExactly(CANDIDATE);
        }

        @Test
        @DisplayName("skips the trainer of the group")
        void skipsTrainerOfTheGroup() {
            groupExists(group);
            providerReturns(TRAINER, CANDIDATE);

            service.placeInitialTrainees(group.getId());

            assertThat(trainees(group)).containsExactly(CANDIDATE);
        }

        @Test
        @DisplayName("a retry where a member is already trainee of this group does not fail and places the others")
        void retryWithAlreadyPlacedMemberPlacesTheRest() {
            group.assignEligibleMember(PLACED_ELSEWHERE, PlacementKind.GROUP_CREATION);
            group.clearDomainEvents();
            groupExists(group);
            providerReturns(PLACED_ELSEWHERE, CANDIDATE);

            service.placeInitialTrainees(group.getId());

            assertThat(trainees(group)).containsExactlyInAnyOrder(PLACED_ELSEWHERE, CANDIDATE);
            verify(trainingGroupRepository).save(group);
        }

        @Test
        @DisplayName("does nothing when the group no longer exists")
        void skipsDeletedGroup() {
            when(trainingGroupRepository.findById(group.getId())).thenReturn(Optional.empty());

            service.placeInitialTrainees(group.getId());

            verifyNoInteractions(activeMembersByAgeProvider);
            verify(trainingGroupRepository, never()).save(any());
        }

        @Test
        @DisplayName("saves nothing when there is nobody to place")
        void savesNothingWhenNobodyToPlace() {
            groupExists(group);
            providerReturns();

            service.placeInitialTrainees(group.getId());

            verify(trainingGroupRepository, never()).save(any());
        }
    }
}
