package com.klabis.groups.traininggroup;

import com.klabis.common.users.UserId;
import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.groups.MemberPlacedInTrainingGroupEvent;
import com.klabis.groups.PlacementKind;
import com.klabis.groups.TrainingGroupId;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupCreatedEvent;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.ActiveMembersByAgeProvider;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberCreatedEvent;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.modulith.events.CompletedEventPublications;
import org.springframework.modulith.test.PublishedEvents;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@KlabisModuleTest
@CleanupTestData
@DisplayName("Placement of members into training groups — module scenarios")
class TrainingGroupPlacementIntegrationTest {

    private static final MemberId TRAINER = newMemberId();
    private static final MemberId UNPLACED = newMemberId();
    private static final MemberId PLACED_ELSEWHERE = newMemberId();

    @TestBean(methodName = "fixedClock", enforceOverride = true)
    private Clock clock;

    @MockitoBean
    @SuppressWarnings("unused")
    private Members members;

    @MockitoBean
    private ActiveMembersByAgeProvider activeMembersByAgeProvider;

    @MockitoBean
    @SuppressWarnings("unused")
    private LegalGuardians legalGuardians;

    @Autowired
    private TrainingGroupRepository trainingGroupRepository;

    @Autowired
    private TrainingGroupManagementPort trainingGroupManagement;

    @Autowired
    private CompletedEventPublications completedEventPublications;

    @BeforeEach
    void removeGroupsOfPreviousTests() {
        trainingGroupRepository.findAll(TrainingGroupFilter.all())
                .forEach(group -> trainingGroupRepository.delete(group.getId()));
    }

    static Clock fixedClock() {
        return Clock.fixed(Instant.parse("2027-03-03T10:00:00Z"), ZoneOffset.UTC);
    }

    private static MemberId newMemberId() {
        return new MemberId(UUID.randomUUID());
    }

    @Test
    @DisplayName("New member is placed by age")
    void newMemberIsPlacedByAge(Scenario scenario, PublishedEvents events) {
        TrainingGroup group = saveGroup("Žáci", 10, 12);

        scenario.publish(new MemberCreatedEvent(UNPLACED, LocalDate.of(2016, 5, 1)))
                .andWaitForStateChange(() -> reload(group).hasMember(UNPLACED))
                .andVerify(placed -> assertThat(placed).isTrue());

        assertThat(events.ofType(MemberPlacedInTrainingGroupEvent.class))
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.kind()).isEqualTo(PlacementKind.REGISTRATION);
                    assertThat(event.member()).isEqualTo(UNPLACED);
                    assertThat(event.groupName()).isEqualTo("Žáci");
                    assertThat(event.trainers()).containsExactly(TRAINER);
                    assertThat(event.actor()).isNull();
                });
    }

    @Test
    @DisplayName("Manual addition publishes the placement with the acting user")
    void manualAdditionPublishesActor(Scenario scenario, PublishedEvents events) {
        TrainingGroup group = saveGroup("Žáci", 10, 12);
        UserId actor = newMemberId().toUserId();

        scenario.stimulate((tx, publisher) -> {
                    trainingGroupManagement.addMemberToTrainingGroup(group.getId(), UNPLACED, actor);
                })
                .andWaitForEventOfType(MemberPlacedInTrainingGroupEvent.class)
                .toArrive();

        assertThat(events.ofType(MemberPlacedInTrainingGroupEvent.class))
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.kind()).isEqualTo(PlacementKind.MANUAL_ADD);
                    assertThat(event.member()).isEqualTo(UNPLACED);
                    assertThat(event.group()).isEqualTo(group.getId());
                    assertThat(event.groupName()).isEqualTo("Žáci");
                    assertThat(event.trainers()).containsExactly(TRAINER);
                    assertThat(event.actor()).isEqualTo(actor);
                });
    }

    @Test
    @DisplayName("Age counts by birth year")
    void ageCountsByBirthYear(Scenario scenario) {
        TrainingGroup group = saveGroup("Žáci", 10, 12);
        MemberId bornLateInYear = newMemberId();
        MemberId tooYoung = newMemberId();

        MemberCreatedEvent tooYoungEvent = new MemberCreatedEvent(tooYoung, LocalDate.of(2018, 1, 1));
        scenario.publish(tooYoungEvent)
                .andWaitForStateChange(() -> completed(tooYoungEvent))
                .andVerify(done -> assertThat(reload(group).hasMember(tooYoung)).isFalse());

        scenario.publish(new MemberCreatedEvent(bornLateInYear, LocalDate.of(2017, 12, 31)))
                .andWaitForStateChange(() -> reload(group).hasMember(bornLateInYear))
                .andVerify(placed -> assertThat(placed).isTrue());
    }

    @Test
    @DisplayName("New member without a matching group stays unplaced")
    void newMemberWithoutMatchingGroupStaysUnplaced(Scenario scenario) {
        TrainingGroup group = saveGroup("Žáci", 10, 12);

        MemberCreatedEvent adultEvent = new MemberCreatedEvent(UNPLACED, LocalDate.of(1990, 5, 1));
        scenario.publish(adultEvent)
                .andWaitForStateChange(() -> completed(adultEvent))
                .andVerify(done -> assertThat(reload(group).getMembers()).isEmpty());
    }

    @Test
    @DisplayName("Creating a group places only unplaced members")
    void creatingGroupPlacesOnlyUnplacedMembers(Scenario scenario, PublishedEvents events) {
        TrainingGroup other = saveGroup("Pulci", 6, 9);
        placeIn(other, PLACED_ELSEWHERE);
        when(activeMembersByAgeProvider.findActiveMemberIdsBornBetween(2015, 2017))
                .thenReturn(List.of(UNPLACED, PLACED_ELSEWHERE));

        scenario.stimulate((tx) -> trainingGroupManagement.createTrainingGroup(
                        new TrainingGroup.CreateTrainingGroup("Žáci", TRAINER, new AgeRange(10, 12))))
                .andWaitForStateChange(() -> findByName("Žáci").filter(g -> !g.getMembers().isEmpty()).orElse(null))
                .andVerify(created -> assertThat(traineesOf(created)).containsExactly(UNPLACED));

        assertThat(events.ofType(MemberPlacedInTrainingGroupEvent.class))
                .as("one GROUP_CREATION event per initial trainee")
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.kind()).isEqualTo(PlacementKind.GROUP_CREATION);
                    assertThat(event.member()).isEqualTo(UNPLACED);
                    assertThat(event.groupName()).isEqualTo("Žáci");
                    assertThat(event.trainers()).containsExactly(TRAINER);
                });
    }

    @Test
    @DisplayName("Trainer of the new group is not placed as its trainee")
    void trainerOfNewGroupIsNotPlaced(Scenario scenario) {
        when(activeMembersByAgeProvider.findActiveMemberIdsBornBetween(2015, 2017))
                .thenReturn(List.of(TRAINER, UNPLACED));

        scenario.stimulate((tx) -> trainingGroupManagement.createTrainingGroup(
                        new TrainingGroup.CreateTrainingGroup("Žáci", TRAINER, new AgeRange(10, 12))))
                .andWaitForStateChange(() -> findByName("Žáci").filter(g -> !g.getMembers().isEmpty()).orElse(null))
                .andVerify(created -> assertThat(traineesOf(created)).containsExactly(UNPLACED));
    }

    @Test
    @DisplayName("A member already trainee of the new group does not make the placement fail")
    void memberAlreadyTraineeOfNewGroup(Scenario scenario) {
        TrainingGroup group = saveGroup("Žáci", 10, 12);
        placeIn(group, PLACED_ELSEWHERE);
        when(activeMembersByAgeProvider.findActiveMemberIdsBornBetween(2015, 2017))
                .thenReturn(List.of(PLACED_ELSEWHERE, UNPLACED));

        scenario.publish(new TrainingGroupCreatedEvent(group.getId()))
                .andWaitForStateChange(() -> reload(group).hasMember(UNPLACED))
                .andVerify(placed -> assertThat(traineesOf(reload(group)))
                        .containsExactlyInAnyOrder(PLACED_ELSEWHERE, UNPLACED));
    }

    @Test
    @DisplayName("A deleted group is skipped without failure")
    void deletedGroupIsSkipped(Scenario scenario) {
        TrainingGroupCreatedEvent event = new TrainingGroupCreatedEvent(new TrainingGroupId(UUID.randomUUID()));

        scenario.publish(event)
                .andWaitForStateChange(() -> completed(event))
                .andVerify(done -> verify(activeMembersByAgeProvider, never())
                        .findActiveMemberIdsBornBetween(2015, 2017));
    }

    private Boolean completed(Object event) {
        return completedEventPublications.findAll().stream()
                .anyMatch(publication -> publication.getEvent().equals(event)) ? Boolean.TRUE : null;
    }

    private TrainingGroup saveGroup(String name, int minAge, int maxAge) {
        TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup(name, TRAINER, new AgeRange(minAge, maxAge)));
        group.clearDomainEvents();
        return trainingGroupRepository.save(group);
    }

    private void placeIn(TrainingGroup group, MemberId member) {
        TrainingGroup loaded = reload(group);
        loaded.assignEligibleMember(member, PlacementKind.MANUAL_ADD);
        loaded.clearDomainEvents();
        trainingGroupRepository.save(loaded);
    }

    private TrainingGroup reload(TrainingGroup group) {
        return trainingGroupRepository.findById(group.getId()).orElseThrow();
    }

    private java.util.Optional<TrainingGroup> findByName(String name) {
        return trainingGroupRepository.findAll(TrainingGroupFilter.all()).stream()
                .filter(g -> g.getName().equals(name))
                .findFirst();
    }

    private Set<MemberId> traineesOf(TrainingGroup group) {
        return group.getMembers().stream().map(GroupMembership::memberId).collect(java.util.stream.Collectors.toSet());
    }
}
