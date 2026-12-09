package com.klabis.groups.traininggroup.infrastructure.listeners;

import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.groups.MemberPlacedInTrainingGroupEvent;
import com.klabis.groups.PlacementKind;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupCreatedEvent;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.ActiveMembersByAgeProvider;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("InitialTraineesPlacementListener")
class InitialTraineesPlacementListenerTest {

    private static final MemberId TRAINER = new MemberId(UUID.randomUUID());
    private static final MemberId CANDIDATE = new MemberId(UUID.randomUUID());
    private static final MemberId OTHER_CANDIDATE = new MemberId(UUID.randomUUID());
    private static final MemberId PLACED_ELSEWHERE = new MemberId(UUID.randomUUID());

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-03-03T10:00:00Z"), ZoneOffset.UTC);

    @Mock
    private TrainingGroupRepository trainingGroupRepository;

    @Mock
    private ActiveMembersByAgeProvider activeMembersByAgeProvider;

    private InitialTraineesPlacementListener listener;
    private TrainingGroup group;

    @BeforeEach
    void setUp() {
        listener = new InitialTraineesPlacementListener(trainingGroupRepository, activeMembersByAgeProvider, CLOCK);
        group = TrainingGroup.create(new TrainingGroup.CreateTrainingGroup("Žáci", TRAINER, new AgeRange(10, 12)));
        group.clearDomainEvents();
    }

    private void groupExists(TrainingGroup... allGroups) {
        when(trainingGroupRepository.findById(group.getId())).thenReturn(Optional.of(group));
        when(trainingGroupRepository.findAll(any(TrainingGroupFilter.class)))
                .thenReturn(List.of(allGroups));
    }

    private void providerReturns(MemberId... members) {
        when(activeMembersByAgeProvider.findActiveMemberIdsBornBetween(2015, 2017)).thenReturn(List.of(members));
    }

    private Set<MemberId> trainees(TrainingGroup g) {
        return g.getMembers().stream().map(GroupMembership::memberId).collect(Collectors.toSet());
    }

    @Test
    @DisplayName("places unplaced candidates as GROUP_CREATION and saves the group")
    void placesUnplacedCandidates() {
        groupExists(group);
        providerReturns(CANDIDATE, OTHER_CANDIDATE);

        listener.on(new TrainingGroupCreatedEvent(group.getId()));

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

        listener.on(new TrainingGroupCreatedEvent(group.getId()));

        assertThat(trainees(group)).containsExactly(CANDIDATE);
    }

    @Test
    @DisplayName("skips the trainer of the group")
    void skipsTrainerOfTheGroup() {
        groupExists(group);
        providerReturns(TRAINER, CANDIDATE);

        listener.on(new TrainingGroupCreatedEvent(group.getId()));

        assertThat(trainees(group)).containsExactly(CANDIDATE);
    }

    @Test
    @DisplayName("a retry where a member is already trainee of this group does not fail and places the others")
    void retryWithAlreadyPlacedMemberPlacesTheRest() {
        group.assignEligibleMember(PLACED_ELSEWHERE, PlacementKind.GROUP_CREATION);
        group.clearDomainEvents();
        groupExists(group);
        providerReturns(PLACED_ELSEWHERE, CANDIDATE);

        listener.on(new TrainingGroupCreatedEvent(group.getId()));

        assertThat(trainees(group)).containsExactlyInAnyOrder(PLACED_ELSEWHERE, CANDIDATE);
        verify(trainingGroupRepository).save(group);
    }

    @Test
    @DisplayName("does nothing when the group no longer exists")
    void skipsDeletedGroup() {
        when(trainingGroupRepository.findById(group.getId())).thenReturn(Optional.empty());

        listener.on(new TrainingGroupCreatedEvent(group.getId()));

        verifyNoInteractions(activeMembersByAgeProvider);
        verify(trainingGroupRepository, never()).save(any());
    }

    @Test
    @DisplayName("saves nothing when there is nobody to place")
    void savesNothingWhenNobodyToPlace() {
        groupExists(group);
        providerReturns();

        listener.on(new TrainingGroupCreatedEvent(group.getId()));

        verify(trainingGroupRepository, never()).save(any());
    }
}
